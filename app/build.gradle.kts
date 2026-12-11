plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

// versionName is 0.<phase>.<run>; versionCode is the build workflow's run number.
val phase = 1
val buildNumber = (System.getenv("VERSION_CODE") ?: "1").toInt()

// Release signing comes only from the CI secrets; without them the release APK is left unsigned.
val releaseKeyFile: String? = System.getenv("KEYSTORE_FILE")
val releaseKeyPassword: String? = System.getenv("KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = System.getenv("KEY_ALIAS")

android {
    namespace = "io.github.wotworth.palisades"
    compileSdk = 37

    defaultConfig {
        // The launcher's prefix (io.github.wotworth) plus ".palisades". Never change it: the launcher looks for it.
        applicationId = "io.github.wotworth.palisades"
        minSdk = 33
        targetSdk = 37
        versionCode = buildNumber
        versionName = "0.$phase.$buildNumber"
    }

    signingConfigs {
        if (releaseKeyFile != null && releaseKeyPassword != null && releaseKeyAlias != null) {
            create("upload") {
                storeFile = file(releaseKeyFile)
                storePassword = releaseKeyPassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED", "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
            it.maxHeapSize = "3g"
            // Where the screenshot test writes the mockups and the sanity report (repo root).
            it.systemProperty("palisades.root", rootDir.absolutePath)
            System.getenv("ROBOLECTRIC_REPO_URL")?.let { url -> it.systemProperty("robolectric.dependency.repo.url", url) }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

roborazzi {
    outputDir.set(file("build/outputs/roborazzi"))
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.work.runtime)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.espresso.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.work.testing)
    debugImplementation(libs.compose.ui.test.manifest)
}
