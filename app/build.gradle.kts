import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * The signing key lives OUTSIDE the working tree: a keystore inside the repository is a keystore
 * anyone who can clone can sign with, and the signature is the only thing that lets an update
 * install over an existing copy of the app.
 */
val keystorePropertiesFile: File = System.getenv("DAFTAR_KEYSTORE_PROPERTIES")
    ?.let { file(it) }
    ?: File(System.getProperty("user.home"), ".daftar/keystore.properties")

val keystoreProperties: Properties = Properties()
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { stream -> keystoreProperties.load(stream) }
}

var hasReleaseSigning = false

android {
    namespace = "com.kiralcodes.daftar"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.kiralcodes.daftar"
        minSdk = 26
        targetSdk = 36
        versionCode = 65
        versionName = "1.30.7"
    }

    if (!keystoreProperties.isEmpty) {
        signingConfigs {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }

        hasReleaseSigning = true
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Robolectric needs the app's resources and manifest to draw a real screen.
            isIncludeAndroidResources = true
            // 1.30.6: the timing tests print their figures, and those figures belong in the build log, not in a comment.
            all { t -> t.testLogging { showStandardStreams = true } }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.matching { it.name.contains("Release") }.configureEach {
    doFirst {
        require(hasReleaseSigning) {
            "No release key: put storeFile/storePassword/keyAlias/keyPassword in $keystorePropertiesFile"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

// Robolectric on JDK 17+ has to reach into jdk.internal.access to fake file descriptors.
tasks.withType<Test>().configureEach {
    // Screen-capture runs: -PdaftarTheme=dark draws the dark look, -PscreensDir=... picks where the PNGs go.
    providers.gradleProperty("daftarTheme").orNull?.let { systemProperty("daftar.theme", it) }
    providers.gradleProperty("screensDir").orNull?.let { systemProperty("screens.dir", it) }
    jvmArgs(
        "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
    )
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime)
    implementation(libs.play.services.auth)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // org.json is a stub on a plain JVM test; the real jar makes the shared test vectors readable.
    testImplementation(libs.json)
}
