plugins {
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

// A personal build works without Firebase. A relay-enabled build requires both settings.
val relayUrl = providers.gradleProperty("dragonPushRelay").orNull.orEmpty().trimEnd('/')
if (relayUrl.isNotEmpty()) {
    require(relayUrl.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?(/[a-zA-Z0-9_-]+)*"))) {
        "dragonPushRelay must be an HTTPS base URL without credentials or query parameters"
    }
    require(file("google-services.json").isFile) { "Push requires app/google-services.json" }
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.example.mediamanager"
    compileSdk = 35

    defaultConfig {
        manifestPlaceholders["dragonPushEnabled"] = relayUrl.isNotEmpty().toString()
        buildConfigField("String", "PUSH_RELAY_URL", "\"$relayUrl\"")
        applicationId = "com.example.mediamanager"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("dragonAppBuild").get().toInt()
        versionName = providers.gradleProperty("dragonVersion").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.firebase.messaging)
    implementation(libs.mlkit.text)
    // Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Retrofit + OkHttp
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // DataStore
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)

    // Navigation
    implementation(libs.navigation.compose)

    // Coil
    implementation(libs.coil.compose)

    // Lifecycle ViewModel Compose
    implementation(libs.lifecycle.viewmodel.compose)

    // Splash Screen
    implementation(libs.splashscreen)

    // Adaptive layouts and foldable posture support
    implementation(libs.material3.window.size)
    implementation(libs.material3.adaptive)
    implementation(libs.material3.adaptive.layout)
    implementation(libs.material3.adaptive.navigation)
    implementation(libs.window.core)

    // TV Compose (for Android TV support)
    implementation(libs.tv.foundation)
    implementation(libs.tv.material)

    // Tasker Plugin
    implementation(libs.tasker.plugin)

    // Wear OS Data Layer (for syncing settings to watch)
    implementation(libs.play.services.wearable)
    implementation(libs.coroutines.play.services)

    // Android Auto templated app
    implementation(libs.car.app)
    implementation(libs.car.app.projected)

    // Glance home-screen widget
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.car.app.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
