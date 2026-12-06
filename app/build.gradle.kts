import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "ru.bereza.megakart"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.bereza.skidka"
        minSdk = 24
        targetSdk = 36
        versionCode = 68
        versionName = "1.7.1-beta"

        vectorDrawables { useSupportLibrary = true }

        // РќРµРѕР±СЏР·Р°С‚РµР»СЊРЅС‹Рµ РїР°СЂР°РјРµС‚СЂС‹ OAuth РЇРЅРґРµРєСЃР°: РїРµСЂРµРґР°СЋС‚СЃСЏ РёР· gradle.properties.
        val yandexClientId = (project.findProperty("yandex.clientId") as String?).orEmpty()
        val yandexRedirect = (project.findProperty("yandex.redirectUri") as String?)
            ?: "https://oauth.yandex.ru/verification_code"
        buildConfigField("String", "YANDEX_CLIENT_ID", "\"$yandexClientId\"")
        buildConfigField("String", "YANDEX_REDIRECT_URI", "\"$yandexRedirect\"")
        // Секрет в APK не встраивается: содержимое APK публично (аудит A-01).
        // Секрет больше не публикуется в конструкторе: обмен кода идёт
        // через PKCE, client_secret в APK не нужен и недопустим.
        buildConfigField("String", "YANDEX_CLIENT_SECRET", "\"\"")

        // РЎСЃС‹Р»РєР° РЅР° РѕРїР»Р°С‚Сѓ РґР»СЏ РїРѕРґРґРµСЂР¶РєРё СЂР°Р·СЂР°Р±РѕС‚С‡РёРєР° (Р®Kassa / Р®Money).
        // РџРѕРґРґРµСЂР¶РёРІР°РµС‚СЃСЏ РїРѕРґСЃС‚Р°РЅРѕРІРєР° {amount}; РµСЃР»Рё РїСѓСЃС‚Рѕ вЂ” СЌРєСЂР°РЅ РїРѕРєР°Р¶РµС‚ РёРЅСЃС‚СЂСѓРєС†РёСЋ.
        val yookassaUrl = (project.findProperty("yookassa.paymentUrl") as String?).orEmpty()
        buildConfigField("String", "YOOKASSA_PAYMENT_URL", "\"$yookassaUrl\"")

        // RuStore Pay: числовой ID приложения из консоли и схема возврата после оплаты.
        val rustoreAppId = (project.findProperty("rustore.appId") as String?).orEmpty()
        buildConfigField("String", "RUSTORE_APP_ID", "\"$rustoreAppId\"")
        buildConfigField("String", "RUSTORE_SCHEME", "\"ru.bereza.skidka.rustore.scheme\"")
    }

    signingConfigs {
        create("release") {
            // РљР»СЋС‡ РїРѕСЃС‚Р°РІР»СЏРµС‚СЃСЏ РІРјРµСЃС‚Рµ СЃ РїСЂРѕРµРєС‚РѕРј РґР»СЏ СЃР±РѕСЂРєРё СѓСЃС‚Р°РЅРѕРІРѕС‡РЅРѕРіРѕ С„Р°Р№Р»Р°.
            // РџРµСЂРµРґ РїСѓР±Р»РёРєР°С†РёРµР№ Р·Р°РјРµРЅРёС‚Рµ РµРіРѕ РЅР° СЃРѕР±СЃС‚РІРµРЅРЅС‹Р№ Рё РЅРµ С…СЂР°РЅРёС‚Рµ РІ СЂРµРїРѕР·РёС‚РѕСЂРёРё.
            storeFile = file("megakart-release.jks")
            storePassword = (project.findProperty("megakart.storePassword") as String?) ?: "megakart2026"
            keyAlias = (project.findProperty("megakart.keyAlias") as String?) ?: "megakart"
            keyPassword = (project.findProperty("megakart.keyPassword") as String?) ?: "megakart2026"
            // Все схемы подписи: v1 (JAR) — старым устройствам и проверялкам,
            // v2/v3 — Android 7+, v4 — инкрементальная установка.
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.enabled = providers.gradleProperty("runUnitTests").isPresent }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xjvm-default=all")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    val composeUi = "1.7.3"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.compose.ui:ui:$composeUi")
    implementation("androidx.compose.ui:ui-graphics:$composeUi")
    implementation("androidx.compose.ui:ui-tooling-preview:$composeUi")
    implementation("androidx.compose.foundation:foundation:$composeUi")
    implementation("androidx.compose.material3:material3:1.3.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.3")
    implementation("androidx.navigation:navigation-compose:2.8.4")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")

    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("androidx.work:work-runtime-ktx:2.10.5")

    implementation("androidx.camera:camera-core:1.6.1")
    implementation("androidx.camera:camera-camera2:1.6.1")
    implementation("androidx.camera:camera-lifecycle:1.6.1")
    implementation("androidx.camera:camera-view:1.6.1")

    implementation("ru.rustore.sdk:billingclient:10.3.1")
    implementation("ru.rustore.sdk:appupdate:10.3.1")
    implementation(project(":core:sync"))
    implementation("com.google.android.gms:play-services-wearable:18.2.0")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.github.adaptech-cz.Tesseract4Android:tesseract4android:4.8.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("net.lingala.zip4j:zip4j:2.11.5")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
