plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.fyro.argus"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.fyro.argus"
        // Galaxy J5 2016 : Android 6.0.1 d'origine, 7.1.1 après mise à jour.
        minSdk = 23
        targetSdk = 36
        // Fournis par le workflow « Publier une version » à partir du tag (v1.2.0).
        versionCode = System.getenv("ARGUS_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("ARGUS_VERSION_NAME") ?: "0.1.0"
    }

    // La clé de signature n'est jamais dans le dépôt : le workflow la reçoit des secrets GitHub.
    val keystore = System.getenv("ARGUS_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = keystore
                storePassword = System.getenv("ARGUS_KEYSTORE_PASSWORD")
                keyAlias = "argus"
                keyPassword = System.getenv("ARGUS_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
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
        viewBinding = true
    }
}

dependencies {
    val camerax = "1.4.2"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("androidx.camera:camera-effects:$camerax")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-service:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    // Dossier partagé Windows (SMB 2 et 3).
    implementation("eu.agno3.jcifs:jcifs-ng:2.1.10")
    implementation("com.google.android.material:material:1.12.0")

    testImplementation("junit:junit:4.13.2")
}
