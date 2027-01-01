import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.services)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
  if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { load(it) }
  }
}

val configuredBackendUrl: String = (
  providers.gradleProperty("BACKEND_BASE_URL").orNull
    ?: System.getenv("BACKEND_BASE_URL")
    ?: "https://forpet-api-gnxb.onrender.com"
).trim()

android {
  namespace = "com.forpet.app"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.forpetcare.app"
    minSdk = 26
    targetSdk = 36
    versionCode = 4
    versionName = "1.0.3"

    buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"10.0.2.2\"")
    buildConfigField("int", "AUTH_EMULATOR_PORT", "9099")
    buildConfigField("int", "FIRESTORE_EMULATOR_PORT", "8080")
    buildConfigField("int", "FUNCTIONS_EMULATOR_PORT", "5001")
    // Paste your deployed Render URL here (e.g. "https://forpet-api.onrender.com") to use the
    // free standalone server instead of Firebase Cloud Functions. Leave empty for Cloud Functions / Emulator.
    buildConfigField("String", "BACKEND_BASE_URL", "\"$configuredBackendUrl\"")
  }

  signingConfigs {
    val localDebugKeystore = file("forpet-debug.keystore")
    if (localDebugKeystore.exists()) {
      getByName("debug") {
        storeFile = localDebugKeystore
        storePassword = keystoreProps.getProperty("debugStorePassword")
          ?: System.getenv("DEBUG_STORE_PASSWORD")
          ?: "forpet123"
        keyAlias = keystoreProps.getProperty("debugKeyAlias")
          ?: System.getenv("DEBUG_KEY_ALIAS")
          ?: "forpetdebug"
        keyPassword = keystoreProps.getProperty("debugKeyPassword")
          ?: System.getenv("DEBUG_KEY_PASSWORD")
          ?: "forpet123"
      }
    }
    if (keystoreProps.getProperty("storeFile") != null) {
      create("release") {
        storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
        storePassword = keystoreProps.getProperty("storePassword")
        keyAlias = keystoreProps.getProperty("keyAlias")
        keyPassword = keystoreProps.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    debug {
      signingConfig = signingConfigs.getByName("debug")
      buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      val releaseSigning = signingConfigs.findByName("release")
      if (releaseSigning != null) {
        signingConfig = releaseSigning
      } else {
        val requireReleaseSigning = providers.gradleProperty("requireReleaseSigning").orNull?.toBoolean() == true
        val isReleaseTask = gradle.startParameter.taskNames.any {
          it.contains("Release", ignoreCase = true)
        }
        if (requireReleaseSigning && isReleaseTask) {
          throw GradleException("Release signing is not configured. Copy keystore.properties.example to keystore.properties.")
        } else if (isReleaseTask) {
          logger.warn("forpet: keystore.properties missing — release artifact will be unsigned. Pass -PrequireReleaseSigning=true to fail fast.")
        }
      }
      buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    buildConfig = true
    aidl = false
    shaders = false
  }

  val isBundleTask = gradle.startParameter.taskNames.any {
    it.contains("bundle", ignoreCase = true)
  }
  val isReleaseTask = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
  }
  splits {
    abi {
      isEnable = isReleaseTask && !isBundleTask
      reset()
      include("arm64-v8a", "armeabi-v7a")
      isUniversalApk = false
    }
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android & Lifecycle
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  // Align compile-time Fragment version with runtime (1.5.7 via play-services-auth) to satisfy ActivityResult lint check.
  implementation(libs.androidx.fragment)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose & Material 3
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Preferences DataStore
  implementation(libs.androidx.datastore.preferences)

  // 60fps GPU-accelerated vector maps (MapLibre Native Open Source - zero API key/watermark)
  implementation(libs.maplibre.android)

  // On-device QR code generator for Pet QR ID tags (zero network/API keys)
  implementation(libs.zxing.core)
  implementation(libs.androidx.exifinterface)

  // Firebase (Auth, Firestore, Cloud Functions)
  val firebaseBom = platform(libs.firebase.bom)
  implementation(firebaseBom)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.functions)
  implementation(libs.firebase.config)
  implementation(libs.firebase.messaging)
  implementation(libs.play.app.update.ktx)
  implementation(libs.kotlinx.coroutines.play.services)

  // Google Sign-In via Android Credential Manager
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.google.identity.googleid)

  // Unit tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
