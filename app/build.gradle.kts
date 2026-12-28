import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val ALLOW_UNSIGNED_RELEASE_PROPERTY = "paper.allowUnsignedRelease"
val allowUnsignedRelease = project.findProperty(ALLOW_UNSIGNED_RELEASE_PROPERTY)
    ?.toString()
    ?.trim()
    ?.equals("true", ignoreCase = true) == true

fun hasLoosePosixPermissions(file: File): Boolean? = try {
    val permissions = Files.getPosixFilePermissions(file.canonicalFile.toPath())
    permissions.any { permission ->
        permission == PosixFilePermission.GROUP_READ ||
            permission == PosixFilePermission.GROUP_WRITE ||
            permission == PosixFilePermission.OTHERS_READ ||
            permission == PosixFilePermission.OTHERS_WRITE
    }
} catch (_: UnsupportedOperationException) {
    null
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
        else -> {
            if (allowUnsignedRelease) {
                return SigningResolution(null, null)
            }
            return SigningResolution(
                null,
                "Release signing is not configured. Provide the paperSigningProperties " +
                    "Gradle property or PAPER_SIGNING_PROPERTIES environment variable, or " +
                    "pass -P$ALLOW_UNSIGNED_RELEASE_PROPERTY=true to opt in to an unsigned release.",
            )
        }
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
        if (hasLoosePosixPermissions(file) == true) {
            return SigningResolution(
                null,
                "Release signing properties file named by $sourceName is readable or writable " +
                    "by group or others; POSIX permissions must be owner-only.",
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
        if (storeFile.canonicalFile.toPath().startsWith(root)) {
            return SigningResolution(
                null,
                "Release signing keystore (storeFile) named by $sourceName must be outside the repository.",
            )
        }
        if (hasLoosePosixPermissions(storeFile) == true) {
            return SigningResolution(
                null,
                "Release signing keystore (storeFile) named by $sourceName is readable or " +
                    "writable by group or others; POSIX permissions must be owner-only.",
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
        versionCode = 3
        versionName = "1.2"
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

val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    doLast {
        signingProblem?.let { message -> throw GradleException(message) }
    }
}

tasks.matching {
    it.name == "packageRelease" ||
        it.name == "bundleRelease" ||
        it.name == "packageReleaseBundle"
}.configureEach {
    dependsOn(validateReleaseSigning)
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
