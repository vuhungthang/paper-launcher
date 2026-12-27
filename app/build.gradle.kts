import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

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

data class SigningResolution(
    val signing: ReleaseSigning?,
    val error: String?,
)

fun resolveReleaseSigning(): SigningResolution {
    val propertyConfigured = project.hasProperty("paperSigningProperties")
    val propertyValue = if (propertyConfigured) {
        project.findProperty("paperSigningProperties")?.toString()
    } else {
        null
    }
    val envValue = System.getenv("PAPER_SIGNING_PROPERTIES")
    val raw = when {
        propertyConfigured -> propertyValue.orEmpty()
        envValue != null -> envValue
        else -> return SigningResolution(null, null)
    }
    val sourceName = if (propertyConfigured) {
        "Gradle property paperSigningProperties"
    } else {
        "environment variable PAPER_SIGNING_PROPERTIES"
    }
    val file = File(raw).let { if (it.isAbsolute) it else rootProject.file(raw) }
    if (!file.isFile) {
        return SigningResolution(
            null,
            "Release signing properties file named by $sourceName is missing.",
        )
    }
    return try {
        val root = rootProject.projectDir.canonicalFile.toPath()
        if (file.canonicalFile.toPath().startsWith(root)) {
            return SigningResolution(
                null,
                "Release signing properties file named by $sourceName must be outside the repository.",
            )
        }
        val properties = Properties()
        file.inputStream().use { properties.load(it) }
        val storeFileRaw = properties.getProperty("storeFile")?.trim().orEmpty()
        val storePassword = properties.getProperty("storePassword")?.trim().orEmpty()
        val keyAlias = properties.getProperty("keyAlias")?.trim().orEmpty()
        val keyPassword = properties.getProperty("keyPassword")?.trim().orEmpty()
        val missingFields = ArrayList<String>()
        if (storeFileRaw.isEmpty()) missingFields.add("storeFile")
        if (storePassword.isEmpty()) missingFields.add("storePassword")
        if (keyAlias.isEmpty()) missingFields.add("keyAlias")
        if (keyPassword.isEmpty()) missingFields.add("keyPassword")
        if (missingFields.isNotEmpty()) {
            return SigningResolution(
                null,
                "Release signing properties file named by $sourceName is missing field(s): " +
                    missingFields.joinToString(", ") + ".",
            )
        }
        val storeFile = File(storeFileRaw).let {
            if (it.isAbsolute) it else File(file.parentFile, storeFileRaw)
        }
        if (!storeFile.isFile) {
            return SigningResolution(
                null,
                "Release signing keystore (storeFile) named by $sourceName is missing.",
            )
        }
        SigningResolution(
            signing = ReleaseSigning(
                storeFile = storeFile,
                storePassword = storePassword,
                keyAlias = keyAlias,
                keyPassword = keyPassword,
            ),
            error = null,
        )
    } catch (_: Exception) {
        SigningResolution(
            null,
            "Release signing properties file named by $sourceName could not be read.",
        )
    }
}

val signingResolution = resolveReleaseSigning()
val releaseSigning = signingResolution.signing
val signingProblem = signingResolution.error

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

tasks.matching {
    it.name == "packageRelease" ||
        it.name == "bundleRelease" ||
        it.name == "packageReleaseBundle"
}.configureEach {
    doFirst {
        signingProblem?.let { message -> throw GradleException(message) }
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
