plugins { id("com.android.application") }

// Banc d'essai pour l'émulateur : même nom de paquet et mêmes identifiants de vues qu'Instagram.
// Ne pas installer sur un vrai téléphone (Android le refuse si Instagram y est déjà).
android {
    namespace = "com.instagram.android"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.instagram.android"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "faux"
    }
    flavorDimensions += "app"
    productFlavors {
        create("insta") { dimension = "app" }
        create("tok") { dimension = "app"; applicationId = "com.zhiliaoapp.musically" }
        create("tube") { dimension = "app"; applicationId = "com.google.android.youtube" }
    }
}
