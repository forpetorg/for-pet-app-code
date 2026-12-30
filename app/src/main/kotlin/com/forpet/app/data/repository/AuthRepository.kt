package com.forpet.app.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.forpet.app.core.format.Formatters
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.data.model.SyncState
import com.forpet.app.data.model.UserProfile
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseClient.auth,
    private val db: FirebaseFirestore = FirebaseClient.firestore,
    private val functions: FirebaseFunctions = FirebaseClient.functions,
) {
    val authUserFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun observeProfile(uid: String): Flow<SyncState<UserProfile?>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("users").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Profile listener error: ${error.code}")
                    trySend(error.toSyncError("your profile"))
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(
                        SyncState.Ready(
                            UserProfile(
                                uid = uid,
                                email = auth.currentUser?.email.orEmpty(),
                                name = auth.currentUser?.displayName.orEmpty(),
                                profileComplete = false,
                            ),
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(
                    SyncState.Ready(
                        UserProfile(
                            uid = uid,
                            name = snap.getString("name").orEmpty(),
                            email = snap.getString("email").orEmpty().ifBlank { auth.currentUser?.email.orEmpty() },
                            phone = snap.getString("phone").orEmpty(),
                            profileComplete = snap.getBoolean("profileComplete") ?: false,
                            loyaltyPoints = (snap.getLong("loyaltyPoints") ?: 0L).toInt(),
                        ),
                    ),
                )
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchProfile(uid: String): UserProfile? = runCatching {
        val snap = kotlinx.coroutines.withTimeout(8_000L) {
            db.collection("users").document(uid).get().await()
        }
        if (!snap.exists()) {
            UserProfile(
                uid = uid,
                email = auth.currentUser?.email.orEmpty(),
                name = auth.currentUser?.displayName.orEmpty(),
                profileComplete = false,
            )
        } else {
            UserProfile(
                uid = uid,
                name = snap.getString("name").orEmpty(),
                email = snap.getString("email").orEmpty().ifBlank { auth.currentUser?.email.orEmpty() },
                phone = snap.getString("phone").orEmpty(),
                profileComplete = snap.getBoolean("profileComplete") ?: false,
                loyaltyPoints = (snap.getLong("loyaltyPoints") ?: 0L).toInt(),
            )
        }
    }.getOrNull()

    suspend fun signUpWithEmail(email: String, password: String): Result<FirebaseUser> = runCatching {
        val cleanEmail = email.trim()
        Log.d(TAG, "Starting email sign-up")
        val result = withTimeout(25_000L) {
            auth.createUserWithEmailAndPassword(cleanEmail, password).await()
        }
        val user = result.user ?: error("Account creation returned no user.")
        Log.d(TAG, "Email sign-up succeeded")
        runCatching {
            withTimeout(10_000L) {
                user.sendEmailVerification().await()
            }
            Log.d(TAG, "Verification email sent")
        }.onFailure { err ->
            Log.w(TAG, "Verification email deferred: ${err.javaClass.simpleName}")
        }
        runCatching {
            withTimeout(10_000L) {
                ensureUserDocument(user, fallbackName = "")
            }
        }.onFailure { err ->
            Log.w(TAG, "Post-signup user doc sync deferred: ${err.javaClass.simpleName}")
        }
        user
    }.onFailure { err ->
        Log.e(TAG, "Email sign-up failed: ${err.javaClass.simpleName}")
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> = runCatching {
        val cleanEmail = email.trim()
        Log.d(TAG, "Starting email sign-in")
        val result = withTimeout(25_000L) {
            auth.signInWithEmailAndPassword(cleanEmail, password).await()
        }
        val user = result.user ?: error("Sign in returned no user.")
        Log.d(TAG, "Email sign-in succeeded")
        user
    }.onFailure { err ->
        Log.e(TAG, "Email sign-in failed: ${err.javaClass.simpleName}")
    }

    suspend fun resendEmailVerification(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("Please sign in first.")
        withTimeout(15_000L) {
            user.sendEmailVerification().await()
        }
    }

    suspend fun refreshEmailVerification(): Result<Boolean> = runCatching {
        val user = auth.currentUser ?: return@runCatching false
        withTimeout(15_000L) {
            user.reload().await()
        }
        user.isEmailVerified
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        val cleanEmail = email.trim()
        require(Formatters.isValidEmail(cleanEmail)) { "Please enter a valid email address." }
        withTimeout(20_000L) {
            auth.sendPasswordResetEmail(cleanEmail).await()
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    /**
     * Google Sign-In using Credential Manager's lightweight GetSignInWithGoogleOption first,
     * with a bounded timeout and automatic fallback to Firebase's browser-based Google OAuth
     * provider (works reliably even on HyperOS/OEM devices where CredentialChooserActivity hits
     * TransactionTooLargeException when many Google accounts are present).
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> = runCatching {
        // Look up dynamically so builds work with both emulator placeholder (no OAuth client)
        // and real google-services.json (auto-generated default_web_client_id without duplicate resource errors).
        val resId = activityContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activityContext.packageName,
        )
        val webClientId = if (resId != 0) activityContext.getString(resId).trim() else ""
        val activity = activityContext.findActivity()

        val user = if (webClientId.isNotEmpty()) {
            try {
                Log.d(TAG, "Starting CredentialManager GetSignInWithGoogleOption")
                val credentialManager = CredentialManager.create(activityContext)
                val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInOption)
                    .build()
                val response = withTimeout(25_000L) {
                    credentialManager.getCredential(activityContext, request)
                }
                Log.d(TAG, "CredentialManager returned credential type=${response.credential.type}")
                val cred = response.credential
                if (cred is CustomCredential &&
                    cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                    Log.d(TAG, "Exchanging Google ID token with FirebaseAuth")
                    val authResult = withTimeout(25_000L) {
                        auth.signInWithCredential(firebaseCred).await()
                    }
                    Log.d(TAG, "FirebaseAuth signInWithCredential succeeded")
                    authResult.user ?: error("Google sign-in returned no user.")
                } else {
                    error("Unexpected credential type returned by Google.")
                }
            } catch (cancel: GetCredentialCancellationException) {
                Log.w(TAG, "Google sign-in cancelled by user")
                throw cancel
            } catch (e: Exception) {
                Log.e(TAG, "CredentialManager Google sign-in failed: ${e.javaClass.simpleName}")
                // Fall back to Firebase browser OAuth when Credential Manager fails or hangs
                // (e.g. HyperOS TransactionTooLargeException in CredentialChooserActivity).
                if (activity != null && (e is TimeoutCancellationException || e is NoCredentialException ||
                        e.javaClass.simpleName.contains("Credential", ignoreCase = true))
                ) {
                    Log.d(TAG, "Falling back to Firebase OAuthProvider google.com")
                    val provider = OAuthProvider.newBuilder("google.com")
                        .addCustomParameter("prompt", "select_account")
                        .build()
                    withTimeout(90_000L) {
                        auth.startActivityForSignInWithProvider(activity, provider).await().user
                    } ?: error("Google sign-in returned no user.")
                } else {
                    throw e
                }
            }
        } else if (activity != null) {
            Log.d(TAG, "No webClientId; using Firebase OAuthProvider google.com")
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            withTimeout(90_000L) {
                auth.startActivityForSignInWithProvider(activity, provider).await().user
            } ?: error("Google sign-in returned no user.")
        } else {
            error("Google Sign-In needs a live Firebase Web OAuth client in google-services.json.")
        }

        // Don't trap a newly signed-in user on "Please wait..." if Firestore is slow or unreachable.
        runCatching {
            val docRef = db.collection("users").document(user.uid)
            val existing = withTimeout(10_000L) { docRef.get().await() }
            if (!existing.exists()) {
                withTimeout(10_000L) {
                    ensureUserDocument(user, fallbackName = user.displayName ?: "Pet Lover")
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Post-auth user doc sync deferred: ${err.javaClass.simpleName}")
        }
        user
    }

    private companion object {
        const val TAG = "ForpetAuth"
    }

    private suspend fun ensureUserDocument(user: FirebaseUser, fallbackName: String) {
        val data = hashMapOf<String, Any>(
            "name" to fallbackName.trim().ifBlank { "Pet Lover" }.take(80),
            "phone" to "",
            "profileComplete" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val email = user.email?.trim().orEmpty()
        if (email.isNotEmpty()) {
            data["email"] = email
        }
        db.collection("users").document(user.uid).set(data, SetOptions.merge()).await()
    }

    suspend fun updateProfile(uid: String, name: String, phone: String): Result<Unit> = runCatching {
        val cleanName = name.trim()
        val cleanPhone = Formatters.normalizePhone(phone)
        require(cleanName.isNotEmpty() && cleanName.length <= 80) { "Please enter a valid name." }
        require(Formatters.isValidPhone(cleanPhone)) { "Please enter a valid phone number." }

        val ref = db.collection("users").document(uid)
        val snap = ref.get().await()
        val email = auth.currentUser?.email.orEmpty()
        if (!snap.exists()) {
            ref.set(
                hashMapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "email" to email,
                    "profileComplete" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            val payload = hashMapOf<String, Any>(
                "name" to cleanName,
                "phone" to cleanPhone,
                "email" to (snap.getString("email").orEmpty().ifBlank { email }),
                "profileComplete" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (snap.getTimestamp("createdAt") == null) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            ref.set(payload, SetOptions.merge()).await()
        }
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun deleteAccount(): Result<Unit> = runCatching {
        BackendClient.call("deleteAccount", auth = auth, functions = functions)
        auth.signOut()
    }
}

internal fun FirebaseFirestoreException.toSyncError(contextLabel: String): SyncState.Error {
    val isPermOrAuth = code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
        code == FirebaseFirestoreException.Code.UNAUTHENTICATED
    val msg = when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Permission denied loading $contextLabel. Please sign in and retry."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Network issue loading $contextLabel. Check your connection and retry."
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "Could not load $contextLabel right now. Please try again shortly."
        else -> "Could not sync $contextLabel. Please retry."
    }
    return SyncState.Error(message = msg, isPermissionOrAuth = isPermOrAuth)
}
