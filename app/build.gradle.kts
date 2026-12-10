import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun prop(name: String): String = (findProperty(name) as String?).orEmpty()

// Signature de release : fournie par la CI (secrets) ; sinon clé de debug pour un APK installable de test.
val releaseKeystore = prop("cedKeystoreFile").takeIf { it.isNotEmpty() }?.let { path ->
    rootProject.file(path).also { if (!it.exists()) throw GradleException("Clé de signature introuvable : $path") }
}

android {
    namespace = "com.gnakrylive.app"
    compileSdk = 36

    defaultConfig {
        // ⚠️ L'identifiant ne peut plus changer après la 1re publication sur Google Play.
        applicationId = "com.gnakrylive.app"
        minSdk = 26          // Android 8.0
        targetSdk = 36
        // Le workflow Release le calcule à partir du numéro de version (0.2.0 -> 2000) : toujours croissant.
        versionCode = prop("cedVersionCode").toIntOrNull() ?: 1
        versionName = prop("cedVersionName").ifEmpty { "0.1.0" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_URL", "\"${prop("cedApiUrl")}\"")
        buildConfigField("String", "ANON_KEY", "\"${prop("cedAnonKey")}\"")
        buildConfigField("String", "TILE_URL", "\"${prop("cedTileUrl")}\"")
        buildConfigField("String", "MAP_PACK_URL", "\"${prop("cedMapPackUrl")}\"")
        buildConfigField("String", "SPEEDTEST_URL", "\"${prop("cedSpeedTestUrl")}\"")
        // Notifications push (Firebase Cloud Messaging). Vide = pas de push, l'appli fonctionne quand même.
        // Valeurs publiques du fichier google-services.json : pas besoin du plugin Google Services.
        buildConfigField("String", "FIREBASE_APP_ID", "\"${prop("cedFirebaseAppId")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${prop("cedFirebaseApiKey")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${prop("cedFirebaseProjectId")}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${prop("cedFirebaseSenderId")}\"")
    }

    // Une seule langue embarquée au MVP : on retire les traductions des bibliothèques.
    androidResources {
        localeFilters += listOf("fr")
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = prop("cedKeystorePassword")
                keyAlias = prop("cedKeyAlias")
                keyPassword = prop("cedKeyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // R8 : supprime le code et les ressources inutilisés -> APK de quelques Mo.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            // Rapport de couverture des tests (JaCoCo intégré à AGP).
            enableUnitTestCoverage = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/*.version",
            "/kotlin/**",
            "DebugProbesKt.bin",
        )
    }

    testOptions {
        unitTests {
            // Robolectric : tests Android (Room, WorkManager, écrans Compose) sur la JVM, sans émulateur.
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                // Racine du dépôt, pour les tests qui comparent l'appli aux fichiers du serveur.
                it.systemProperty("repoRoot", rootDir.absolutePath)
                // Nécessaire pour que la couverture compte le code exécuté sous Robolectric.
                it.extensions.configure(JacocoTaskExtension::class) {
                    isIncludeNoLocationClasses = true
                    excludes = listOf("jdk.internal.*")
                }
                it.testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
            }
        }
        animationsDisabled = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        // Toutes les alertes lint dans le journal de la CI.
        textReport = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.work.runtime.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.osmdroid)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(libs.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
