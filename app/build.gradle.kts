import java.util.Properties

plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
}

val signingFile = rootProject.layout.projectDirectory.file("signing.properties")
val signingProperties = Properties().apply {
    providers.fileContents(signingFile).asBytes.orNull?.inputStream()?.use(::load)
}
val signingValues = listOf("KEYSTORE_FILE", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")
    .associateWith { name ->
        providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
            ?: signingProperties.getProperty(name)?.takeIf { it.isNotBlank() }
    }
val releaseKeystore = signingValues["KEYSTORE_FILE"]?.let(rootProject::file)
val missingSigningFields = signingValues.filterValues { it == null }.keys.toList()

val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    doLast {
        if (missingSigningFields.isNotEmpty()) {
            throw GradleException(
                "Set ${missingSigningFields.joinToString()} in signing.properties or the environment.",
            )
        }
        if (releaseKeystore?.isFile != true) {
            throw GradleException("KEYSTORE_FILE must point to an existing PKCS12 keystore.")
        }
    }
}

tasks.matching { it.name in setOf("validateSigningRelease", "packageRelease", "signReleaseBundle") }.configureEach {
    dependsOn(checkReleaseSigning)
}

android {
    namespace = "com.rrrrrude.bettercolor"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.rrrrrude.bettercolor"
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        create("release") {
            storeType = "PKCS12"
            storeFile = releaseKeystore
            storePassword = signingValues["KEYSTORE_PASSWORD"]
            keyAlias = signingValues["KEY_ALIAS"]
            keyPassword = signingValues["KEY_PASSWORD"]
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging.resources.excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.version")
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core:1.19.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
    implementation("com.materialkolor:material-color-utilities:6.1.0")

    val miuix = "0.9.5-rc06"
    implementation("top.yukonga.miuix.kmp:miuix-ui:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-preference:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-blur:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-material:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-nav:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-glass:$miuix")

    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}
