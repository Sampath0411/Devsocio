import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

// Release signing material lives in android/key.properties (git-ignored).
// CI writes that file from repository secrets; local builds without it fall
// back to the debug signing key.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
val hasReleaseKeystore = keystorePropertiesFile.exists().also { exists ->
    if (exists) keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

fun envOrBuildConfig(name: String, fallback: String): String {
    val fromGradle = (project.findProperty(name) as String?)?.takeIf { it.isNotBlank() }
    val fromEnv = System.getenv(name)?.takeIf { it.isNotBlank() }
    val value = fromGradle ?: fromEnv ?: fallback
    return "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
}

android {
    namespace = "com.devsocio.devsocio"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.devsocio.devsocio"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "2.0.1"

        buildConfigField("String", "API_BASE", envOrBuildConfig("API_BASE", "https://devsocio-black.vercel.app"))
        buildConfigField("String", "WEB_BASE_URL", envOrBuildConfig("WEB_BASE_URL", "https://devsocio-8f0c0.web.app"))
        buildConfigField("String", "CLOUDINARY_CLOUD", envOrBuildConfig("CLOUDINARY_CLOUD", ""))
        buildConfigField("String", "CLOUDINARY_PRESET", envOrBuildConfig("CLOUDINARY_PRESET", ""))
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", envOrBuildConfig("GOOGLE_WEB_CLIENT_ID", "340656300838-hv7aj9pjaahkfgtmm5g3d6iqqje05b4s.apps.googleusercontent.com"))
        buildConfigField("String", "GITHUB_REPO_URL", envOrBuildConfig("GITHUB_REPO_URL", "https://github.com/Sampath0411/Devsocio"))
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
            }
        }
    }

    buildTypes {
        debug {
            // Keep the registered applicationId so google-services.json matches
            // both debug and release builds.
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = false
        // Release lint vital pulls the full lint toolchain from Maven Central on
        // every CI run (and has hit 429 rate limits). Keep release builds fast
        // and deterministic; lint still runs locally via `./gradlew lint`.
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-process:2.9.0")
    implementation("androidx.core:core-splashscreen:1.0.1")

    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")

    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
