plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun prop(name: String): String = (findProperty(name) as String?).orEmpty()

android {
    namespace = "com.gnakrylive.app"
    compileSdk = 36

    defaultConfig {
        // ⚠️ L'identifiant ne peut plus changer après la 1re publication sur Google Play.
        applicationId = "com.gnakrylive.app"
        minSdk = 26          // Android 8.0
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "API_URL", "\"${prop("cedApiUrl")}\"")
        buildConfigField("String", "ANON_KEY", "\"${prop("cedAnonKey")}\"")
        buildConfigField("String", "TILE_URL", "\"${prop("cedTileUrl")}\"")
        buildConfigField("String", "MAP_PACK_URL", "\"${prop("cedMapPackUrl")}\"")
        buildConfigField("String", "SPEEDTEST_URL", "\"${prop("cedSpeedTestUrl")}\"")
    }

    // Une seule langue embarquée au MVP : on retire les traductions des bibliothèques.
    androidResources {
        localeFilters += listOf("fr")
    }

    buildTypes {
        release {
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
    implementation(libs.osmdroid)

    testImplementation(libs.junit)
}
