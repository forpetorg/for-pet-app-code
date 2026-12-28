package com.forpet.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.forpet.app.core.format.Formatters
import com.forpet.app.ui.components.CountryCodes
import com.forpet.app.ui.components.ForpetLogo
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTextField
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.PhoneFieldWithCountryCode
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

@Composable
fun AuthScreen(
    isBusy: Boolean,
    serverError: String? = null,
    serverInfo: String? = null,
    onClearError: () -> Unit = {},
    onCancelPending: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onBack: () -> Unit,
    onSignInEmail: (email: String, password: String) -> Unit,
    onSignUpEmail: (email: String, password: String) -> Unit,
    onForgotPassword: (email: String) -> Unit = {},
    onSignInGoogle: (activityContext: android.content.Context) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val semantic = LocalForpetColors.current
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Sign in, 1 = Sign up
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var signingInWithGoogle by remember { mutableStateOf(false) }
    LaunchedEffect(isBusy) {
        if (!isBusy) signingInWithGoogle = false
    }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }

    val submitForm = {
        keyboard?.hide()
        val cleanEmail = email.trim()
        val validEmail = Formatters.isValidEmail(cleanEmail)
        val validPw = password.length >= 6
        val validTerms = modeIndex == 0 || acceptedTerms
        emailError = if (!validEmail) "Please enter a valid email address." else null
        passwordError = if (!validPw) "Password must be at least 6 characters." else null
        termsError = if (!validTerms) "Please accept the Terms & Privacy Policy." else null
        if (validEmail && validPw && validTerms) {
            if (modeIndex == 0) onSignInEmail(cleanEmail, password)
            else onSignUpEmail(cleanEmail, password)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(
            title = if (modeIndex == 0) "Sign in" else "Create account",
            onBack = {
                if (isBusy) onCancelPending()
                onBack()
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = ForpetSpacing.md),
                contentAlignment = Alignment.Center,
            ) {
                ForpetLogo(markSize = ForpetSpacing.xl + ForpetSpacing.lg)
            }

            SegmentedPillToggle(
                items = listOf("Sign in", "Sign up"),
                selectedIndex = modeIndex,
                onSelect = {
                    if (!isBusy) {
                        modeIndex = it
                        emailError = null
                        passwordError = null
                        termsError = null
                        onClearError()
                    }
                },
            )

            // #25 Clear button + #26 Email keyboard (no autocorrect/autocaps) + Next action + #27 Field error
            ForpetTextField(
                value = email,
                onValueChange = { email = it; emailError = null; onClearError() },
                label = "Email",
                placeholder = "you@example.com",
                enabled = !isBusy,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                ),
                errorText = emailError,
            )

            // #25 Show/hide password toggle + Done action submits form + #27 Inline error
            ForpetTextField(
                value = password,
                onValueChange = { password = it; passwordError = null; onClearError() },
                label = "Password",
                enabled = !isBusy,
                isPassword = true,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = { if (!isBusy) submitForm() },
                ),
                errorText = passwordError,
            )

            if (modeIndex == 0) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            keyboard?.hide()
                            val cleanEmail = email.trim()
                            if (!Formatters.isValidEmail(cleanEmail)) {
                                emailError = "Enter your email first to reset your password."
                            } else {
                                emailError = null
                                onForgotPassword(cleanEmail)
                            }
                        },
                    ) {
                        Text(
                            text = "Forgot password?",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = acceptedTerms,
                            enabled = !isBusy,
                            onCheckedChange = { acceptedTerms = it; termsError = null },
                        )
                        Text(
                            text = "I agree to forpet's Terms & Privacy Policy (phone shared only after booking confirmation).",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (termsError != null) semantic.danger
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable(enabled = !isBusy, onClick = onOpenPrivacy),
                        )
                    }
                    termsError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.danger,
                            modifier = Modifier.padding(start = ForpetSpacing.md),
                        )
                    }
                }
            }

            serverInfo?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.soft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(ForpetSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            serverError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.declinedBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = ForpetSpacing.md, top = ForpetSpacing.sm, bottom = ForpetSpacing.sm, end = ForpetSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = semantic.danger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.danger,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClearError) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss error",
                                tint = semantic.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (isBusy) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = semantic.input,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(ForpetSpacing.sm))
                        Text(
                            text = if (signingInWithGoogle) {
                                "Opening Google sign-in… You'll return automatically."
                            } else {
                                "Signing in..."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                TextButton(
                    onClick = onCancelPending,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.danger,
                    )
                }
            } else {
                ForpetPrimaryButton(
                    text = if (modeIndex == 0) "Sign in" else "Sign up",
                    enabled = true,
                    onClick = submitForm,
                )
            }

            ForpetSecondaryButton(
                text = "Continue with Google",
                enabled = !isBusy,
                onClick = {
                    keyboard?.hide()
                    onClearError()
                    signingInWithGoogle = true
                    onSignInGoogle(context)
                },
            )
        }
    }
}

private fun splitPhone(raw: String): Pair<String, String> {
    val trimmed = raw.trim()
    val matched = CountryCodes.map { it.first }.firstOrNull { trimmed.startsWith(it) }
    return if (matched != null) {
        matched to trimmed.removePrefix(matched).trim()
    } else {
        "+91" to trimmed
    }
}

@Composable
fun ProfileSetupScreen(
    title: String,
    initialName: String,
    initialPhone: String,
    isOnboarding: Boolean,
    isBusy: Boolean,
    serverError: String? = null,
    onClearError: () -> Unit = {},
    onBack: (() -> Unit)?,
    onSkip: (() -> Unit)? = null,
    onSave: (name: String, phone: String) -> Unit,
) {
    val semantic = LocalForpetColors.current
    val initialSplit = remember(initialPhone) { splitPhone(initialPhone) }
    var name by remember { mutableStateOf(initialName) }
    var countryCode by remember { mutableStateOf(initialSplit.first) }
    var phoneBody by remember { mutableStateOf(initialSplit.second) }
    var nameDirty by remember { mutableStateOf(false) }
    var phoneDirty by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialName, initialPhone) {
        if (!nameDirty && name.isBlank() && initialName.isNotBlank()) {
            name = initialName
        }
        if (!phoneDirty && phoneBody.isBlank() && initialPhone.isNotBlank()) {
            val (cc, body) = splitPhone(initialPhone)
            countryCode = cc
            phoneBody = body
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = title, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            if (isOnboarding) {
                Text(
                    text = "Add your contact details so you're ready to book or receive requests.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ForpetTextField(
                value = name,
                onValueChange = { name = it; nameDirty = true; nameError = null },
                label = "Full name",
                errorText = nameError,
            )

            // #26 Country code picker + phone keyboard + #27 Inline error
            PhoneFieldWithCountryCode(
                countryCode = countryCode,
                onCountryCodeChange = { countryCode = it; phoneDirty = true; phoneError = null },
                number = phoneBody,
                onNumberChange = { phoneBody = it; phoneDirty = true; phoneError = null },
                errorText = phoneError,
            )

            Text(
                text = "Your phone number stays private and is only shared with a provider after they confirm your booking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            serverError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.declinedBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = ForpetSpacing.md, top = ForpetSpacing.sm, bottom = ForpetSpacing.sm, end = ForpetSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = semantic.danger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.danger,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClearError) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss error",
                                tint = semantic.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ForpetSpacing.xs))
            ForpetPrimaryButton(
                text = if (isOnboarding) "Continue" else "Save changes",
                enabled = !isBusy,
                onClick = {
                    val trimmedBody = phoneBody.trim()
                    // #106: Don't duplicate the country code if the user pasted a full international number.
                    val fullPhone = if (trimmedBody.startsWith("+")) {
                        trimmedBody
                    } else {
                        "$countryCode $trimmedBody".trim()
                    }
                    val validName = name.trim().isNotEmpty()
                    val validPhone = Formatters.isValidPhone(fullPhone)
                    nameError = if (!validName) "Please enter your name." else null
                    phoneError = if (!validPhone) "Please enter a valid phone number." else null
                    if (validName && validPhone) {
                        onSave(name, fullPhone)
                    }
                },
            )

            if (isOnboarding && onSkip != null) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = "Skip for now",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
