plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

fun resolveGitHubPagesBaseUrl(): String {
    val explicit = providers.gradleProperty("contentBaseUrl").orNull
        ?: System.getenv("ORACLE_CONTENT_BASE_URL")
    if (!explicit.isNullOrBlank()) {
        return if (explicit.endsWith("/")) explicit else "$explicit/"
    }
    val repo = System.getenv("GITHUB_REPOSITORY")
    if (!repo.isNullOrBlank() && repo.contains("/")) {
        val parts = repo.split("/")
        val owner = parts[0].lowercase()
        val name = parts[1]
        return if (name.equals("$owner.github.io", ignoreCase = true)) {
            "https://$owner.github.io/"
        } else {
            "https://$owner.github.io/$name/"
        }
    }
    return ""
}

fun resolveApkDownloadUrl(): String {
    val explicit = providers.gradleProperty("apkDownloadUrl").orNull
        ?: System.getenv("ORACLE_APK_URL")
    if (!explicit.isNullOrBlank()) return explicit
    val repo = System.getenv("GITHUB_REPOSITORY")
    return if (!repo.isNullOrBlank()) {
        "https://github.com/$repo/releases/latest/download/oracle.apk"
    } else {
        ""
    }
}

fun resolveFallbackRawBaseUrl(): String {
    val repo = System.getenv("GITHUB_REPOSITORY")
    return if (!repo.isNullOrBlank() && repo.contains("/")) {
        "https://raw.githubusercontent.com/$repo/main/public/content/"
    } else {
        ""
    }
}

val resolvedVersionCode = (providers.gradleProperty("versionCode").orNull
    ?: System.getenv("ORACLE_VERSION_CODE"))
    ?.toIntOrNull()
    ?: 1

val resolvedVersionName = providers.gradleProperty("versionName").orNull
    ?: System.getenv("ORACLE_VERSION_NAME")
    ?: "1.0.$resolvedVersionCode"

android {
    namespace = "app.oracle.observatoire"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.oracle.observatoire"
        minSdk = 26
        targetSdk = 35
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        buildConfigField("String", "CONTENT_BASE_URL", "\"${resolveGitHubPagesBaseUrl()}\"")
        buildConfigField("String", "FALLBACK_CONTENT_BASE_URL", "\"${resolveFallbackRawBaseUrl()}\"")
        buildConfigField("String", "APK_DOWNLOAD_URL", "\"${resolveApkDownloadUrl()}\"")
        buildConfigField("int", "SUPPORTED_SCHEMA_VERSION", "1")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Room (persistance locale atomique)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore (préférences & état lu isolés du contenu distant)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // WorkManager (synchronisation toutes les 6h en arrière-plan)
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Coil (images distantes optionnelles)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Chrome Custom Tabs (ouverture fluide des sources d’origine)
    implementation("androidx.browser:browser:1.8.0")
}
