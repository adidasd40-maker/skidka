plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ru.bereza.skidka.wear"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.bereza.skidka"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            // Тот же ключ, что у телефона: без совпадения подписи
            // Wear Data Layer не пропускает обмен данными.
            storeFile = file("../app/megakart-release.jks")
            storePassword = (project.findProperty("megakart.storePassword") as String?) ?: "megakart2026"
            keyAlias = (project.findProperty("megakart.keyAlias") as String?) ?: "megakart"
            keyPassword = (project.findProperty("megakart.keyPassword") as String?) ?: "megakart2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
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
    }
}

dependencies {
    implementation(project(":core:sync"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    // Wear Material 3: каркас экрана и «линзовый» список под круглый экран.
    implementation("androidx.wear.compose:compose-material3:1.6.0")
    implementation("androidx.wear.compose:compose-foundation:1.6.0")

    // Плитка и компликация на циферблате.
    implementation("androidx.wear.tiles:tiles:1.6.2")
    implementation("com.google.guava:guava:33.3.1-android")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.3.0")

    implementation("com.google.android.gms:play-services-wearable:18.2.0")
    implementation("com.google.zxing:core:3.5.3")
}
