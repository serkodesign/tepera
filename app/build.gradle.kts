// ПРИМІТКА: версії бібліотек нижче орієнтовні — перевір актуальні перед збіркою.

import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

// PUB-6 (SRS): upload-keystore для Play App Signing. `key.properties` (і сам `.jks`) НІКОЛИ не
// комітяться (.gitignore) — файл існує лише локально й у резервній копії розробника. Білд без
// нього (напр. свіжий клон репозиторію) просто не підписує release-варіант, а не падає.
val keystorePropertiesFile = rootProject.file("key.properties")
val keystoreProperties = Properties()
val hasSigningConfig = keystorePropertiesFile.exists()
if (hasSigningConfig) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

// Фаза 3 аналітики: ключ проєкту PostHog лише з local.properties (`posthog.apiKey=phc_...`), НЕ комітиться.
// Порожній ключ → віддалена аналітика вимкнена цілком (NoOp), нічого не йде в мережу.
val localProperties = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) FileInputStream(f).use { load(it) }
}
val posthogApiKey: String = (localProperties.getProperty("posthog.apiKey") ?: "").trim()

android {
    namespace = "com.serkodesign.tepera"
    // compileSdk 37, окремо від targetSdk: новіший Compose BOM вимагає компіляції проти API 37,
    // але targetSdk (нижче) свідомо лишається 36 — саме targetSdk, а не compileSdk, регулює
    // Google Play політику з 31.08.2026 (SRS PUB-4, CLAUDE.md).
    compileSdk = 37

    // Список мов для системних «Мов застосунку» (Android 13+): locales_config.xml генерується з папок values-<мова>.
    // Нова мова = нова папка res/values-xx; мова за замовчуванням (values/) — англійська, див. resources.properties.
    androidResources {
        generateLocaleConfig = true
    }

    defaultConfig {
        applicationId = "com.serkodesign.tepera"
        minSdk = 26        // Android 8.0 — нижня межа сумісності (SRS 5.6)
        targetSdk = 36      // Android 16 — обов'язково для Google Play з 31.08.2026 (SRS PUB-4)
        versionCode = 24
        versionName = "1.0.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Ключ PostHog вшивається лише в release (див. buildTypes): debug-збірки без ключа, щоб тести не потрапляли в бойові метрики.
        buildConfigField("String", "POSTHOG_KEY", "\"\"")
        // Коміт тестової збірки для екрана тестувальника: номер версії в них однаковий. На комп'ютері — "local".
        buildConfigField("String", "BUILD_COMMIT", "\"${(System.getenv("GITHUB_SHA") ?: "local").take(7)}\"")
    }

    // `production` — основна версія для Play (`bundleProductionRelease`), `beta` — тестові збірки (`bundleBetaRelease`).
    // Код і ресурси обох однакові: спільна папка `src/full` (див. sourceSets). 
    // УВАГА: applicationId один на всіх, тож versionCode має бути унікальним і зростати спільно для production і beta.
    flavorDimensions += "distribution"
    productFlavors {
        create("production") {
            dimension = "distribution"
            versionName = "1.6.8"
            versionCode = 73
            buildConfigField("boolean", "GATE_ACCESSIBILITY", "true")
        }
        create("beta") {
            dimension = "distribution"
            versionName = "1.6.9-beta"
            versionCode = 74
            buildConfigField("boolean", "GATE_ACCESSIBILITY", "true")
        }
    }

    signingConfigs {
        if (hasSigningConfig) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        release {
            buildConfigField("String", "POSTHOG_KEY", "\"$posthogApiKey\"")
            // R8: мінімізація й обфускація DEX (вимога Play Console "DEX code optimization")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    sourceSets {
        // Служба доступності, Берсерк і підказка поверх стрічки — спільні для production і beta.
        listOf("production", "beta").forEach { flavor ->
            getByName(flavor) {
                java.srcDir("src/full/java")
                res.srcDir("src/full/res")
                manifest.srcFile("src/full/AndroidManifest.xml")
            }
        }
        // Схеми Room для MigrationTest (androidTest).
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }

    // Скриншоти екранів (ScreensTest) читають справжні ресурси застосунку.
    testOptions { unitTests.isIncludeAndroidResources = true }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

// NFR-5.3: явна стратегія Room-міграцій починається з експорту схеми — без цього немає з чим
// звіряти Migration-об'єкти, коли з'явиться перша зміна схеми.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2026.08.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    // @Preview для компонентів дизайн-системи v3.1: анотація лише на етапі компіляції (не потрапляє в APK),
    // інструментарій для рендеру превʼю в Android Studio — лише в debug-збірках.
    compileOnly("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")
    // Матове скло навбару (Figma node 395:1011): розмиття фону за навбаром, API 26+ (RenderScript-fallback на старих версіях).
    implementation("dev.chrisbanes.haze:haze:1.7.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.navigation:navigation-compose:2.10.0")

    // Room
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    // DataStore — анонімний device-ID (NFR-7.3) і налаштування таргету Online-часу (FR-3.4)
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    // v2.0: Health Connect ВИДАЛЕНО (перенесено на post-MVP, SRS 3.1)

    // Jetpack Glance — адаптивний домашній віджет (FR-4.1)
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.glance:glance-material3:1.2.0")

    // WorkManager — періодичне оновлення віджета (FR-4.3), ~30 хв інтервал
    implementation("androidx.work:work-runtime-ktx:2.11.2")

    // Crashlytics (Фаза 5) — лише crash-репортинг, СВІДОМО без firebase-analytics
    // (CLAUDE.md: жодної usage-аналітики в MVP, тільки crash-репорти).
    implementation(platform("com.google.firebase:firebase-bom:34.18.0"))
    implementation("com.google.firebase:firebase-crashlytics")

    // Фаза 3 аналітики (рівень 2): PostHog EU, анонімно, лише за згодою (opt-in). Версія 3.x за планом; є й 4.1.0.
    implementation("com.posthog:posthog-android:3.77.1")

    // CC-9: м'яка пропозиція оновитись — Remote Config (той самий Firebase-проєкт) носить
    // "latest_version_code"/"whats_new_*", без власного бекенду. kotlinx-coroutines-play-services
    // дає Task.await() для fetchAndActivate().
    implementation("com.google.firebase:firebase-config")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    // Google Play In-App Updates (гнучкий режим): Play сам повідомляє, що вийшла нова версія.
    implementation("com.google.android.play:app-update:2.1.0")
    // Google Play In-App Review: системне вікно оцінки (один раз, util/ReviewPrompt).
    implementation("com.google.android.play:review:2.0.2")

    // T-13 (tepera-dev-spec.md): перший юніт-тест у проєкті — "рушій карток" навмисно спроєктований
    // як чиста Kotlin-логіка без Android-залежностей (CardEngine + CardHistorySource), тому досить
    // звичайного JUnit4 на JVM, без Robolectric/instrumented-тестів (CLAUDE.md: "поза обсягом MVP —
    // повне тест-покриття, лише smoke-тести" — цей тест саме такий: одна ціла підсистема, не все підряд).
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // JSON-фікстури алгоритму годин ризику (v3 MVP)

    // Скриншоти екранів без телефона (`-Pscreens`, workflow «Екрани»). Лише для тестів, в APK не потрапляють.
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")

    // Міграції Room перевіряє інструментальний тест на пристрої (androidTest), схеми беруться з app/schemas.
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}

// Скриншоти запускаються окремо: звичайні тести лишаються швидкими.
val screensOnly = providers.gradleProperty("screens").isPresent
tasks.withType<Test>().configureEach {
    if (screensOnly) {
        filter { includeTestsMatching("com.serkodesign.tepera.screens.*") }
        systemProperty("roborazzi.test.record", "true")
        maxHeapSize = "3g"
    } else {
        filter { excludeTestsMatching("com.serkodesign.tepera.screens.*") }
    }
}
