plugins { id("com.android.application") }

android {
    namespace = "app.sansreels"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.sansreels"
        minSdk = 30 // takeScreenshot() du service d'accessibilité
        targetSdk = 36
        versionCode = 8
        versionName = "1.7"
    }
    buildTypes {
        // Signée avec la clé de debug de la machine qui compile (~/.android/debug.keystore).
        // Garder cette clé, sinon une mise à jour oblige à désinstaller d'abord.
        release {
            signingConfig = signingConfigs.getByName("debug")
            // Sans ça, toute la bibliothèque Kotlin part dans l'APK (2 Mo de code inutilisé).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

android.packaging.resources.excludes += listOf("kotlin/**", "META-INF/**", "DebugProbesKt.bin")

dependencies { testImplementation("junit:junit:4.13.2") }
