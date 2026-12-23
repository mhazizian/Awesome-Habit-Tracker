import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

// The key for the released app. It is kept outside the repository, and without it the release build is not signed.
val signingFolder = file("${System.getProperty("user.home")}/Habits signing")
val signing: Properties? = providers.fileContents(layout.projectDirectory.file("$signingFolder/keystore.properties")).asText.orNull
    ?.let { text -> Properties().apply { load(text.reader()) } }

android {
    // Only the package of the code. The app is known by its application ID.
    namespace = "com.example.habits"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        // Permanent: Android takes another one for another app.
        applicationId = "io.github.mhazizian.habits"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signing != null) create("release") {
            storeFile = signingFolder.resolve(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("password")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("password")
        }
    }

    buildTypes {
        // The real app, on the phone and for others.
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
        }
        // "Habits Debug": only for the tests on a device, so that they never touch the real app.
        getByName("debug") {
            applicationIdSuffix = ".debug"
        }
        // "Habits Demo": installed beside the real app, with its own database full of sample data.
        create("demo") {
            initWith(getByName("debug"))
            // Android runs debuggable apps without compiled code, which makes Compose very slow.
            isDebuggable = false
            applicationIdSuffix = ".demo"
            matchingFallbacks += "debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // The language can be chosen in the app, so every download needs all of them.
    bundle {
        language { enableSplit = false }
    }

    // Data about the libraries that only Google Play can read.
    dependenciesInfo {
        includeInApk = false
    }
}

// The exported schemas are committed: future migrations and their tests need them.
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.android)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    constraints {
        implementation(libs.androidx.work.runtime) {
            because("Glance updates widgets with it, but asks for a version from 2021")
        }
        implementation(libs.kotlinx.serialization.core) {
            because("room3-testing needs this version, and the tests share the app's libraries")
        }
    }

    testImplementation(libs.junit)
    // Part of Android itself, but only as empty stubs in unit tests.
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
