import org.gradle.api.GradleException
import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}
val releaseStorePath = System.getenv("CIFLIX_KEYSTORE_PATH")
    ?: keystoreProps.getProperty("storeFile")
val releaseStorePassword = System.getenv("CIFLIX_KEYSTORE_PASSWORD")
    ?: keystoreProps.getProperty("storePassword")
val releaseKeyAlias = System.getenv("CIFLIX_KEY_ALIAS")
    ?: keystoreProps.getProperty("keyAlias")
val releaseKeyPassword = System.getenv("CIFLIX_KEY_PASSWORD")
    ?: keystoreProps.getProperty("keyPassword")
val requireReleaseSigning = System.getenv("CIFLIX_REQUIRE_RELEASE_SIGNING")
    ?.equals("true", ignoreCase = true) == true

val localPropsFile = rootProject.file("local.properties")
val localProps = Properties().apply {
    if (localPropsFile.exists()) {
        localPropsFile.inputStream().use { load(it) }
    }
}
val tmdbApiKey = (System.getenv("CIFLIX_TMDB_API_KEY")
    ?: System.getenv("TMDB_API_KEY")
    ?: localProps.getProperty("tmdbApiKey")
    ?: "").replace("\"", "\\\"")

googleServices {
    // The Firebase config is release-only until a separate debug Firebase app is registered.
    missingGoogleServicesStrategy = MissingGoogleServicesStrategy.IGNORE
}

android {
    namespace = "com.ciflix.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ciflix.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3-beta3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbApiKey\"")
    }

    val releaseSigningFields = listOf(
        releaseStorePath,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    )
    val hasAnyReleaseSigningField = releaseSigningFields.any { !it.isNullOrBlank() }
    val hasAllReleaseSigningFields = releaseSigningFields.all { !it.isNullOrBlank() }

    if (hasAnyReleaseSigningField && !hasAllReleaseSigningFields) {
        throw GradleException(
            "Incomplete Release signing configuration: provide all four of storeFile/CIFLIX_KEYSTORE_PATH, storePassword/CIFLIX_KEYSTORE_PASSWORD, keyAlias/CIFLIX_KEY_ALIAS, and keyPassword/CIFLIX_KEY_PASSWORD."
        )
    }

    signingConfigs {
        if (hasAllReleaseSigningFields) {
            val resolvedStoreFile = rootProject.file(releaseStorePath!!)
            if (requireReleaseSigning && !resolvedStoreFile.isFile) {
                throw GradleException("Release keystore file not found at configured path.")
            }
            create("release") {
                storeFile = resolvedStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        } else if (requireReleaseSigning) {
            throw GradleException(
                "CIFLIX_REQUIRE_RELEASE_SIGNING=true is set, but Release keystore credentials are missing."
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // Use the registered Firebase application ID for Debug too, so Firebase Auth
        // is initialized when the account sheet is opened in the test APK.
        debug { }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("androidx.fragment:fragment-ktx:1.8.6")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("com.google.android.material:material:1.12.0")

    // Media3 ExoPlayer (MP4, HLS, DASH, OkHttp DataSource)
    val media3 = "1.6.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-session:$media3")

    // Room + DataStore
    val room = "2.7.2"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")
    implementation("androidx.datastore:datastore-preferences:1.1.2")

    // Networking, Serialization, HTML/JSON Parsing & Images
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.2")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.18.2")
    implementation("io.coil-kt.coil3:coil-compose:3.1.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.1.0")

    // Hilt DI
    implementation("com.google.dagger:hilt-android:2.55")
    ksp("com.google.dagger:hilt-compiler:2.55")

    // Unit Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.json:json:20240303")
}
