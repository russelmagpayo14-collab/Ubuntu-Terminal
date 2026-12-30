plugins { id("com.android.library") }

android {
    namespace = "com.termux.terminal"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    externalNativeBuild {
        ndkBuild { path = file("src/main/jni/Android.mk") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies { implementation("androidx.annotation:annotation:1.9.1") }
