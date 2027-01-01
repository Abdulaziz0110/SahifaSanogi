import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

fun envOrNull(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

// Versiya raqami = GitHub Actions run raqami (workflow fayli nomi o'zgarmasin, aks holda raqam 1 dan boshlanadi).
val buildNumber = envOrNull("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
// Robolectric rasmlari: -Probo=1 bo'lganda src/robo testlari qo'shiladi.
val roboShots = (findProperty("robo") as String?) == "1"

android {
    namespace = "uz.abdulaziz.quronsanoq"
    compileSdk = 35

    defaultConfig {
        applicationId = "uz.abdulaziz.quronsanoq"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "3.0.$buildNumber"
    }

    // Imzo: release APK CI'da vaqtinchalik kalit bilan yig'iladi, keyin signing/imzola.sh uni haqiqiy kalit bilan
    // qayta imzolaydi (kalit repoda shifrlangan, paroli faqat GitHub Secrets'da — KALIT). Kodda parol yo'q.
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        xmlReport = true
        htmlReport = true
        textReport = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    androidResources {
        // Mushaf bazasi siqilmasin: birinchi ochilishda tez nusxalanadi.
        noCompress += "db"
    }

    sourceSets {
        getByName("test") {
            if (roboShots) java.srcDir("src/robo/java")
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "3g"
                // Robolectric: har test alohida JVM'da (Room/coroutine ip-lari testlar orasida qolib ketmasin).
                if (roboShots) it.setForkEvery(1L)
                it.systemProperty("shots", (findProperty("shots") ?: "build/shots").toString())
                findProperty("shotFonts")?.let { dir -> it.systemProperty("shotFonts", dir.toString()) }
                findProperty("roboRepo")?.let { repo -> it.systemProperty("robolectric.dependency.repo.url", repo.toString()) }
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:engine"))

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    testImplementation("junit:junit:4.13.2")
    if (roboShots) {
        testImplementation("org.robolectric:robolectric:4.16.1")
        testImplementation("androidx.test:core:1.6.1")
        testImplementation("androidx.test.ext:junit:1.2.1")
        testImplementation("androidx.work:work-testing:2.10.0")
        testImplementation(composeBom)
        testImplementation("androidx.compose.ui:ui-test-junit4")
    }
}
