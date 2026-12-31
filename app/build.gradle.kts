plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.uzuu.shipgoal"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.uzuu.shipgoal"
        minSdk = 28
        targetSdk = 37
        versionCode = providers.gradleProperty("shipgoalVersionCode").orNull?.toInt() ?: 2
        versionName = providers.gradleProperty("shipgoalVersionName").orNull ?: "1.9.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "edition"
    productFlavors {
        create("free") {
            dimension = "edition"
            buildConfigField("boolean", "PREMIUM", "false")
        }
        create("premium") {
            dimension = "edition"
            applicationIdSuffix = ".premium"
            buildConfigField("boolean", "PREMIUM", "true")
        }
    }

    val uploadStore = providers.environmentVariable("SHIPGOAL_UPLOAD_STORE").orNull
    if (uploadStore != null) {
        signingConfigs.create("upload") {
            storeFile = file(uploadStore)
            storeType = "PKCS12"
            storePassword = providers.environmentVariable("SHIPGOAL_UPLOAD_PASSWORD").get()
            keyAlias = "upload"
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            if (uploadStore != null) {
                signingConfig = signingConfigs.getByName("upload")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Align Hilt's metadata reader with the project's Kotlin compiler.
val kotlinMetadataVersion = libs.versions.kotlin.get()
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion(kotlinMetadataVersion)
        }
    }
}

dependencies {
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.compose)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.json)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
