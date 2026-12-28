plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.zirakusa.nivel"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zirakusa.nivel"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "1.3.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Signed like Stone, Luma, Calculadora, Notas and Gateway Hub (the hub recognises the same developer).
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Screenshots of the screens land in app/build/screenshots .
        unitTests.all { it.systemProperty("roborazzi.test.record", "true") }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) } }

dependencies {
    // Ajustes compartidos de la familia (de Stone): ver familia/ y FAMILIA.md de Inicio.
    implementation(project(":familia"))
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Same coroutines as Stone, Luma, Calculadora and Notas (the MCP handler answers with them).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // Metro AR (beta): Google's ARCore, optional (meta-data in the manifest). It adds no internet permission.
    implementation("com.google.ar:core:1.58.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    // «Laboratorio»: the engine of the sonar, the seismograph, the air viewer and the physics tools, already built (Rust + its Kotlin
    // bridge). Only arm64-v8a and armeabi-v7a. See ARQUITECTURA.md › Laboratorio.
    implementation(files("libs/laboratorio.aar"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.79.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// The shared module's tests run with the app's (":app:testDebugUnitTest").
tasks.matching { it.name == "testDebugUnitTest" }.configureEach { dependsOn(":familia:testDebugUnitTest") }
