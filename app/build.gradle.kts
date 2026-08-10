plugins { id("com.android.application") }

android {
    namespace = "br.com.lotomania.laranja"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.lotomania.laranja"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
