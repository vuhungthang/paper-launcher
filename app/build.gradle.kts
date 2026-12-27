import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

data class ReleaseSigning(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

fun loadReleaseSigning(): ReleaseSigning? {
    val raw = (project.findProperty("paperSigningProperties") as String?)
        ?.takeIf { it.isNotBlank() }
        ?: System.getenv("PAPER_SIGNING_PROPERTIES")?.takeIf { it.isNotBlank() }
        ?: return null
    val file = File(raw).let { if (it.isAbsolute) it else rootProject.file(raw) }
    if (!file.isFile) return null
    val root = rootProject.projectDir.canonicalFile.toPath()
    val candidate = file.canonicalFile.toPath()
    if (candidate.startsWith(root)) {
        throw GradleException("paperSigningProperties must point at a file outside the repository: $raw")
    }
    val properties = Properties()
    file.inputStream().use { properties.load(it) }
    val storeFileRaw = properties.getProperty("storeFile")?.trim().orEmpty()
    val storePassword = properties.getProperty("storePassword")?.trim().orEmpty()
    val keyAlias = properties.getProperty("keyAlias")?.trim().orEmpty()
    val keyPassword = properties.getProperty("keyPassword")?.trim().orEmpty()
    if (storeFileRaw.isEmpty() || storePassword.isEmpty() || keyAlias.isEmpty() || keyPassword.isEmpty()) {
        return null
    }
    val storeFile = File(storeFileRaw).let {
        if (it.isAbsolute) it else File(file.parentFile, storeFileRaw)
    }
    return ReleaseSigning(
        storeFile = storeFile,
        storePassword = storePassword,
        keyAlias = keyAlias,
        keyPassword = keyPassword,
    )
}

val releaseSigning = loadReleaseSigning()

android {
    namespace = "app.paper.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.paper.launcher"
        minSdk = 31
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = releaseSigning.storeFile
                storePassword = releaseSigning.storePassword
                keyAlias = releaseSigning.keyAlias
                keyPassword = releaseSigning.keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (releaseSigning != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    testImplementation("junit:junit:4.13.2")
}
