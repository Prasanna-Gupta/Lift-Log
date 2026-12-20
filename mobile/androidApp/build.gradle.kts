import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    id("com.google.gms.google-services")
}

// Reads a .properties file next to settings.gradle.kts (the mobile/ folder), or null if absent.
fun loadProperties(name: String): Properties? =
    rootProject.file(name).takeIf { it.isFile }?.let { file ->
        Properties().apply { file.inputStream().use { load(it) } }
    }

// The version lives in mobile/version.properties so a release is a one-line bump.
// versionCode is derived from versionName (1.2.3 -> 10203), so it always goes up
// when the name does and the two can never disagree.
val appVersionName: String = loadProperties("version.properties")?.getProperty("versionName")?.trim()
    ?: error("mobile/version.properties must define versionName, e.g. versionName=1.0.0")
val appVersionCode: Int = run {
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(appVersionName)?.destructured?.toList()
        ?.map { it.toInt() }
        ?: error("versionName must look like MAJOR.MINOR.PATCH, got '$appVersionName'")
    val (major, minor, patch) = parts
    require(minor < 100 && patch < 100) { "MINOR and PATCH must be below 100, got '$appVersionName'" }
    major * 10_000 + minor * 100 + patch
}

// Release signing. mobile/keystore.properties is git-ignored and only exists on your
// machine (see keystore.properties.example). Without it, release builds fall back to
// the debug key so `installRelease` still works for local testing and CI.
val keystoreProperties: Properties? = loadProperties("keystore.properties")

fun keystorePath(raw: String): File =
    if (raw.startsWith("~/")) File(System.getProperty("user.home"), raw.removePrefix("~/")) else rootProject.file(raw)

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation("androidx.health.connect:connect-client:1.1.0")
    // Installs the baseline profiles Compose ships, so scrolling code is compiled
    // ahead of time instead of interpreted on first use.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // Firebase/Play Services pull in an ancient androidx.fragment transitively. The
    // ActivityResult launchers in MainActivity need 1.3.0+, and release lint fails without it.
    implementation("androidx.fragment:fragment-ktx:1.8.9")

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.asur.gymapp"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.asur.gymapp"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersionName
    }
    signingConfigs {
        keystoreProperties?.let { props ->
            create("release") {
                fun required(key: String): String = props.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: error("mobile/keystore.properties is missing '$key'")
                storeFile = keystorePath(required("storeFile")).also {
                    check(it.isFile) { "Keystore not found at $it (storeFile in mobile/keystore.properties)" }
                }
                storePassword = required("storePassword")
                keyAlias = required("keyAlias")
                keyPassword = required("keyPassword")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            // Compose is several times slower in debug builds (no R8, ART runs the
            // app as debuggable), so judge scrolling on this build, not on debug.
            isMinifyEnabled = true
            isShrinkResources = true
            // Your upload key when mobile/keystore.properties exists, otherwise the debug key.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}
