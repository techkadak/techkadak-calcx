plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.kapt")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val prop = { name: String, def: String -> (project.findProperty(name) as String?)?.takeIf { it.isNotBlank() } ?: def }

// ---- Release signing (env vars, GitHub Actions). Keystore kabhi repo me commit nahi hota. ----
val ksPath: String? = System.getenv("CALCX_KEYSTORE_PATH")
val hasSigning = ksPath != null && file(ksPath).exists()

android {
    namespace = "com.calcx.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.calcx.app"
        minSdk = 24
        targetSdk = 34
        versionCode = prop("CALCX_VERSION_CODE", "1").toInt()
        versionName = prop("CALCX_VERSION_NAME", "1.0.0")

        // Update server base + release channel (Direct APK build).
        buildConfigField("String", "UPDATE_SERVER_BASE",
            "\"${prop("CALCX_UPDATE_SERVER", "https://calcx.example.com").trimEnd('/')}\"")
        buildConfigField("String", "UPDATE_DEFAULT_CHANNEL", "\"${prop("CALCX_CHANNEL", "stable")}\"")
        buildConfigField("boolean", "PLAY_DISTRIBUTION", "false")
        buildConfigField("boolean", "DIRECT_DISTRIBUTION", "true")

        // Ed25519 public key (hex) jo manifest signatures verify karta hai. Sirf public key.
        // Production me isse apni API pe generate karke dalo — example value kabhi use mat karo.
        buildConfigField("String", "UPDATE_MANIFEST_PUBLIC_KEY",
            "\"${prop("CALCX_MANIFEST_PUBKEY", "REPLACE_WITH_REAL_ED25519_PUBKEY")}\"")

        vectorDrawables { useSupportLibrary = true }
        resourceConfigurations += listOf("en")
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = file(ksPath!!)
                storePassword = System.getenv("CALCX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CALCX_KEY_ALIAS")
                keyPassword = System.getenv("CALCX_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    // ---- Two independent distribution configurations. Mechanics are isolated. ----
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            applicationId = "com.calcx.app"
            buildConfigField("boolean", "PLAY_DISTRIBUTION", "true")
            buildConfigField("boolean", "DIRECT_DISTRIBUTION", "false")
        }
        create("direct") {
            dimension = "distribution"
            applicationId = "com.calcx.app"
            buildConfigField("boolean", "PLAY_DISTRIBUTION", "false")
            buildConfigField("boolean", "DIRECT_DISTRIBUTION", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/*.version") }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Core
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-process:2.8.4")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.56.2")
    kapt("com.google.dagger:hilt-compiler:2.56.2")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("androidx.hilt:hilt-work:1.2.0")
    kapt("androidx.hilt:hilt-compiler:1.2.0")

    // Room (KSP for codegen)
    implementation("androidx.room:room-runtime:2.7.0")
    implementation("androidx.room:room-ktx:2.7.0")
    ksp("androidx.room:room-compiler:2.7.0")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Ed25519 signature verification (pure Kotlin, no native)
    implementation("net.i2p.crypto:eddsa:0.3.0")

    // Google Play In-App Updates (play flavor only; explicit config names)
    add("playImplementation", "com.google.android.play:app-update:2.1.0")
    add("playImplementation", "com.google.android.play:app-update-ktx:2.1.0")

    // Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("com.google.truth:truth:1.4.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

kapt { correctErrorTypes = true }

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.log", "true")
}
