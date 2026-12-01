import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

android {
  namespace = "com.superretro.ultra"
  compileSdk = 36

  val localAppData = System.getenv("LOCALAPPDATA")
  if (!localAppData.isNullOrBlank()) {
    val betaNdk = file("$localAppData/Android/Sdk/ndk/android-ndk-r30-beta1")
    if (betaNdk.exists()) {
      ndkVersion = "30.0.14904198"
      ndkPath = betaNdk.absolutePath
    }
  }

  val donationUrl = (project.findProperty("superretro.donationUrl") as String?).orEmpty()

  defaultConfig {
    applicationId = "com.retrovault.ultra"
    minSdk = 26
    versionCode = 4
    versionName = "1.3.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    val privacyPolicyUrl = (project.findProperty("retrovault.privacyPolicyUrl") as String?).orEmpty()
    buildConfigField("String", "PRIVACY_POLICY_URL", "\"$privacyPolicyUrl\"")
    // Endpoint WebSocket seguro, por ejemplo wss://relay.ejemplo.com/relay
    val relayUrl = (project.findProperty("superretro.relayUrl") as String?).orEmpty()
    buildConfigField("String", "RELAY_URL", "\"$relayUrl\"")

    externalNativeBuild {
      cmake {
        cppFlags += listOf("-std=c++17", "-O2")
      }
    }
  }

  flavorDimensions += "distribution"
  productFlavors {
    create("foss") {
      dimension = "distribution"
      // F-Droid / IzzyOnDroid / GitHub Releases: 100% sin bibliotecas de Google Play Billing,
      // descarga núcleos libres on-demand (targetSdk 28 permite W^X/dlopen privado en Android).
      @Suppress("ExpiredTargetSdkVersion")
      targetSdk = 28
      buildConfigField("boolean", "DYNAMIC_CORES_ENABLED", "true")
      buildConfigField("String", "DONATION_URL", "\"$donationUrl\"")
      ndk {
        abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
      }
    }
    create("sideload") {
      dimension = "distribution"
      // Variante experimental/local: conserva el actualizador de .so para
      // instalaciones directas y pruebas de desarrollo.
      @Suppress("ExpiredTargetSdkVersion")
      targetSdk = 28
      buildConfigField("boolean", "DYNAMIC_CORES_ENABLED", "true")
      buildConfigField("String", "DONATION_URL", "\"$donationUrl\"")
      ndk {
        abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
      }
    }
    create("store") {
      dimension = "distribution"
      // Google Play: núcleos OSI integrados en el AAB, sin descarga de .so ni enlaces de pago externos.
      targetSdk = 36
      buildConfigField("boolean", "DYNAMIC_CORES_ENABLED", "false")
      buildConfigField("String", "DONATION_URL", "\"\"")
      ndk {
        abiFilters += listOf("arm64-v8a")
      }
    }
  }

  sourceSets {
    getByName("store") {
      kotlin.directories.add("src/billing/java")
    }
    getByName("sideload") {
      kotlin.directories.add("src/billing/java")
    }
  }

  externalNativeBuild {
    cmake {
      path = file("src/main/cpp/CMakeLists.txt")
      version = "3.31.6"
    }
  }

  val releaseSigningFile = rootProject.file("release-signing.properties")
  val releaseSigning = Properties().apply {
    if (releaseSigningFile.exists()) {
      releaseSigningFile.inputStream().use { load(it) }
    }
  }
  signingConfigs {
    val envStorePath = System.getenv("RETROVAULT_KEYSTORE_PATH")
    val envStorePass = System.getenv("RETROVAULT_KEYSTORE_PASSWORD")
    val envAlias = System.getenv("RETROVAULT_KEY_ALIAS")
    val envKeyPass = System.getenv("RETROVAULT_KEY_PASSWORD")

    if (!envStorePath.isNullOrBlank() && file(envStorePath).exists()) {
      create("release") {
        storeFile = file(envStorePath)
        storePassword = envStorePass
        keyAlias = envAlias
        keyPassword = envKeyPass
      }
    } else if (releaseSigningFile.exists()) {
      create("release") {
        storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
        storePassword = releaseSigning.getProperty("storePassword")
        keyAlias = releaseSigning.getProperty("keyAlias")
        keyPassword = releaseSigning.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      ndk {
        debugSymbolLevel = "SYMBOL_TABLE"
      }
      signingConfig = signingConfigs.findByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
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

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.documentfile)
  "storeImplementation"(libs.android.billing.ktx)
  "sideloadImplementation"(libs.android.billing.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.okhttp)

  debugImplementation(libs.androidx.compose.ui.tooling)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
