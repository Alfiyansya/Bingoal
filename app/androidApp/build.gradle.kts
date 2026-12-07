import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":app:shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.ktor.clientOkhttp)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)

    // Debug builds of every flavor inspect HTTP and watch for leaks; release builds get the no-op Chucker.
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.noop)
    debugImplementation(libs.leakcanary)
}

// Computed out here: inside abi {} the IDE resolves the collection lambda against AbiSplit and warns.
val isBundleBuild = gradle.startParameter.taskNames.any { "bundle" in it.lowercase() }

android {
    namespace = "id.alfiansyah.bingoal"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "id.alfiansyah.bingoal"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
    // The flavor's name picks the app's Env (AppModel.kt): dev allows demo rooms and every role on one phone.
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        create("staging") {
            dimension = "env"
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
        }
        create("prod") {
            dimension = "env"
        }
    }
    // Both keys live outside the repo; paths and passwords come from ~/.gradle/gradle.properties
    // (bingoalDebug* / bingoalRelease*, or ORG_GRADLE_PROJECT_bingoal* env vars on CI).
    // No debug props → AGP's ~/.android/debug.keystore; no release props → release uses the debug key.
    signingConfigs {
        for (type in listOf("Debug", "Release")) {
            fun prop(key: String) = providers.gradleProperty("bingoal$type$key")
            prop("StoreFile").orNull?.let { path ->
                maybeCreate(type.lowercase()).apply {
                    storeFile = file(path)
                    storePassword = prop("StorePassword").get()
                    keyAlias = prop("KeyAlias").get()
                    keyPassword = prop("KeyPassword").get()
                }
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // The UI is English only, so drop the libraries' other translations.
    androidResources {
        localeFilters += "en"
    }
    // ML Kit's native libs are most of the app: one APK per ARM ABI (phones and Apple Silicon emulators).
    // Off for bundles (Play already serves each phone its own ABI): with shrinkResources, AGP refuses
    // split APKs in a bundle build (issuetracker.google.com/402800800), so build APKs and AABs separately.
    splits {
        abi {
            isEnable = !isBundleBuild
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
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
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}