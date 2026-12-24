plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  val localDebugKeystore = file("${rootDir}/debug.keystore")
  val buildTimeStamp = providers.gradleProperty("acropinBuildTime")
    .orElse(providers.environmentVariable("ACROPIN_BUILD_TIME"))
    .orElse("2026-12-06 10:45:00 UTC")
    .get()

  namespace = "com.acropin.owner"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  androidResources { localeFilters += listOf("en", "hi") }

  // Single source of truth for semantic versioning (major.minor.patch -> versionCode).
  val versionMajor = 1
  val versionMinor = 0
  val versionPatch = 0

  defaultConfig {
    applicationId = "com.acropin.owner"
    minSdk = 24
    targetSdk = 36
    versionCode = versionMajor * 10000 + versionMinor * 100 + versionPatch
    versionName = "$versionMajor.$versionMinor.$versionPatch"
    val googleWebClientId = providers.gradleProperty("googleWebClientId")
      .orElse(providers.environmentVariable("GOOGLE_WEB_CLIENT_ID"))
      .orElse("")
      .get()
    val acropinBaseUrl = providers.gradleProperty("acropinBaseUrl")
      .orElse(providers.environmentVariable("ACROPIN_BASE_URL"))
      .orElse("https://menu.acropin.com")
      .get()
    require(acropinBaseUrl.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?/?"))) { "Use an HTTPS Restro origin" }
    buildConfigField("String", "BUILD_TIME", "\"$buildTimeStamp\"")
    buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    buildConfigField("String", "ACROPIN_BASE_URL", "\"$acropinBaseUrl\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Keep the debug signing key stable so local sideloaded builds can update in place.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    if (localDebugKeystore.exists()) {
      create("debugConfig") {
        storeFile = localDebugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      buildConfigField("boolean", "USE_FAKE_THEME_API", "false")
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      buildConfigField("boolean", "USE_FAKE_THEME_API", "true")
      // Reuse the local key for in-place device updates; use Gradle's normal debug key on clean clones.
      signingConfig = if (localDebugKeystore.exists()) {
        signingConfigs.getByName("debugConfig")
      } else {
        signingConfigs.getByName("debug")
      }
    }
    create("stagingDebug") {
      initWith(getByName("debug"))
      matchingFallbacks += "debug"
      applicationIdSuffix = ".staging"
      val stagingClientId = providers.gradleProperty("stagingGoogleWebClientId")
        .orElse(providers.environmentVariable("STAGING_GOOGLE_WEB_CLIENT_ID"))
        .orElse("760723807404-mj5ajoeg57hk9abat5d1r0nig6e2836d.apps.googleusercontent.com")
        .get().trim()
      buildConfigField("String", "ACROPIN_BASE_URL", "\"https://restro-pwa-staging.acropin-qrmenu.workers.dev\"")
      buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$stagingClientId\"")
      buildConfigField("boolean", "USE_FAKE_THEME_API", "false")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.animation)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // Unused dependency kept commented out for APK size optimization:
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.androidx.browser)
  implementation(libs.converter.moshi)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.retrofit)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services.auth)
  implementation(libs.googleid)
  implementation(libs.play.services.location)
  implementation(libs.lottie.compose)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
