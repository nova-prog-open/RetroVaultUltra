plugins {
  alias(libs.plugins.android.application)
}

android {
  namespace = "com.superretro.corepack.local"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.superretro.corepack.local"
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0.0"

    ndk {
      abiFilters += listOf("arm64-v8a")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
  }
}
