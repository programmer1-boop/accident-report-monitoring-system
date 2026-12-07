plugins {
    alias(libs.plugins.android.application)
}

val releaseApiBaseUrl = providers.gradleProperty("ARMS_API_BASE_URL")
    .orElse(providers.environmentVariable("ARMS_API_BASE_URL"))
    .orNull
    ?.trimEnd('/')
val releaseApiBaseUrlIsValid = releaseApiBaseUrl?.let {
    it.startsWith("https://", ignoreCase = true) && it.endsWith("/api")
} == true
val escapedReleaseApiBaseUrl = releaseApiBaseUrl
    ?.takeIf { releaseApiBaseUrlIsValid }
    ?.replace("\\", "\\\\")
    ?.replace("\"", "\\\"")
    ?: ""

val validateReleaseApiBaseUrl = tasks.register("validateReleaseApiBaseUrl") {
    doLast {
        if (!releaseApiBaseUrlIsValid) {
            throw GradleException("Set ARMS_API_BASE_URL to an HTTPS URL ending in /api before building a release.")
        }
    }
}

tasks.configureEach {
    if (name != "validateReleaseApiBaseUrl" && name.contains("Release", ignoreCase = true)) {
        dependsOn(validateReleaseApiBaseUrl)
    }
}

android {
    namespace = "com.example.accidentreportandmonitoringsystem"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.accidentreportandmonitoringsystem"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }
    buildTypes {
        debug {
            buildConfigField("String", "ARMS_API_BASE_URL", "\"http://10.0.2.2:5000/api\"")
        }
        release {
            buildConfigField("String", "ARMS_API_BASE_URL", "\"$escapedReleaseApiBaseUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    // Retrofit + OkHttp Networking (Pure Java REST API & Multipart Upload)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-scalars:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // 100% Free Native Map SDK (OSMDroid Pure Java + Offline Tile Caching) & Android Location Services
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Firebase Cloud Messaging (Push Notifications Only)
    implementation("com.google.firebase:firebase-messaging:24.0.0")

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
