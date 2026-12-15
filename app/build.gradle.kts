plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.spesabudget.vbnmzx"
    minSdk = 26
    targetSdk = 36
    buildConfigField("boolean", "USE_DEBUG_APP_CHECK", "false")
    // Debug token read at build time from the FIREBASE_APPCHECK_DEBUG_TOKEN
    // environment variable (CI secret) or from .env (see .env.example).
    // Empty if not set. Only debug / releaseDebugAppCheck builds use it.
    // Never hard-code a real token here.
    val debugAppCheckToken = System.getenv("FIREBASE_APPCHECK_DEBUG_TOKEN")
      ?: run {
        val envFile = rootProject.file(".env")
        if (envFile.exists()) {
          envFile.readLines().firstOrNull { it.startsWith("FIREBASE_APPCHECK_DEBUG_TOKEN=") }
            ?.substringAfter("=")?.trim()?.trim('"', '\'')
        } else null
      } ?: ""
    buildConfigField(
      "String",
      "DEBUG_APP_CHECK_TOKEN",
      "\"" + debugAppCheckToken.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    )
    versionCode = 2
    versionName = "1.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      buildConfigField("boolean", "USE_DEBUG_APP_CHECK", "false")
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      buildConfigField("boolean", "USE_DEBUG_APP_CHECK", "true")
      signingConfig = signingConfigs.getByName("debugConfig")
    }
    create("releaseDebugAppCheck") {
      initWith(getByName("release"))
      matchingFallbacks += listOf("release")
      buildConfigField("boolean", "USE_DEBUG_APP_CHECK", "true")
      signingConfig = signingConfigs.getByName("release")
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
}

// --- Fresh-clone build helpers -------------------------------------------------
// google-services.json: the Google Services plugin only reads it from app/
// (its canonical location). The file contains API keys, so it stays out of git
// (.gitignore). To make a fresh clone build without manual copies, this task
// fills app/google-services.json from, in order: the GOOGLE_SERVICES_JSON env
// var (a path, or the file content itself in CI), or a copy placed in the
// project root. If none exists it fails with instructions instead of the
// plugin's cryptic "searched locations" error.
// debug.keystore: the debug signing config below points at
// <root>/debug.keystore, which a fresh clone does not have. This task creates
// it once with the standard Android debug credentials; it is git-ignored.
val googleServicesJson = file("google-services.json")
val rootGoogleServicesJson = rootProject.file("google-services.json")
val debugKeystoreFile = rootProject.file("debug.keystore")
// Captured at configuration time as plain, config-cache-serializable values
// (File / ProviderFactory / Logger). Referencing project members (file(),
// providers, logger) directly inside doLast breaks the configuration cache.
val scriptProviders = providers
val scriptLogger = logger

val syncGoogleServicesJson = tasks.register("syncGoogleServicesJson") {
  description = "Put google-services.json in app/ (copy from project root or GOOGLE_SERVICES_JSON if needed)."
  // Shadow script-level properties with locals so the action captures only
  // serializable values, not the build script object (config cache requirement).
  val googleServicesJson = googleServicesJson
  val rootGoogleServicesJson = rootGoogleServicesJson
  val providers = scriptProviders
  val logger = scriptLogger
  outputs.file(googleServicesJson)
  onlyIf("app/google-services.json already present") { !googleServicesJson.exists() }
  doLast {
    val fromEnv = providers.environmentVariable("GOOGLE_SERVICES_JSON").orNull?.trim()
    when {
      fromEnv != null && File(fromEnv).exists() -> File(fromEnv).copyTo(googleServicesJson)
      fromEnv?.startsWith("{") == true -> googleServicesJson.writeText(fromEnv)
      rootGoogleServicesJson.exists() -> rootGoogleServicesJson.copyTo(googleServicesJson)
      else -> throw GradleException(
        "Missing google-services.json. Download it from the Firebase console " +
          "(Project settings > Your apps > com.aistudio.spesabudget.vbnmzx) and save it as " +
          "app/google-services.json (or put it in the project root; the build copies it automatically). " +
          "In CI set the GOOGLE_SERVICES_JSON secret instead. Never commit this file."
      )
    }
    logger.lifecycle("google-services.json ready at ${googleServicesJson.absolutePath}")
  }
}

val ensureDebugKeystore = tasks.register("ensureDebugKeystore") {
  description = "Create the local debug.keystore if it is missing (never commit it)."
  // Shadow script-level properties with locals (config cache requirement).
  val debugKeystoreFile = debugKeystoreFile
  val providers = scriptProviders
  val logger = scriptLogger
  // Runs at execution time (not a declared output), so Gradle does not skip it
  // on a fresh clone and does not cache the result across clones.
  outputs.cacheIf { false }
  onlyIf("debug.keystore already present") { !debugKeystoreFile.exists() }
  doLast {
    val isWindows = System.getProperty("os.name").lowercase().contains("windows")
    val keytoolFile = File("${System.getProperty("java.home")}/bin/keytool${if (isWindows) ".exe" else ""}")
    val keytool = if (keytoolFile.exists()) keytoolFile.absolutePath else "keytool"
    val result = providers.exec {
      commandLine(
        keytool, "-genkeypair", "-v", "-keystore", debugKeystoreFile.absolutePath,
        "-storepass", "android", "-keypass", "android", "-alias", "androiddebugkey",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
        "-dname", "CN=Android Debug,O=Android,C=US"
      )
    }.result.get()
    if (result.exitValue != 0 || !debugKeystoreFile.exists()) {
      throw GradleException("Failed to create debug.keystore (exit ${result.exitValue}). Run keytool manually; see README.")
    }
    logger.lifecycle("debug.keystore created at ${debugKeystoreFile.absolutePath}")
  }
}

tasks.configureEach {
  if (name != "syncGoogleServicesJson" && name.contains("GoogleServices")) dependsOn(syncGoogleServicesJson)
  if (name == "validateSigningDebug") { dependsOn(ensureDebugKeystore) }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.exifinterface)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.firebase.appcheck.playintegrity)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.googleid)
  implementation(libs.haze)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.mlkit.barcode.scanning)
  implementation(libs.moshi)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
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

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}
