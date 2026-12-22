import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.jetbrains.kotlin.plugin.serialization)
}

// Secretos fuera del repositorio: local.properties (ignorado por Git)
// o variables de entorno en CI. Ver local.properties.example.
val localProperties = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) propsFile.inputStream().use { load(it) }
}

fun secret(name: String): String {
    val raw = System.getenv(name) ?: localProperties.getProperty(name) ?: ""
    return raw.trim().removeSurrounding("\"").removeSurrounding("'").trim()
}

fun quoted(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.tivipro"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tivipro"
        minSdk = 24
        targetSdk = 37
        versionCode = 22
        versionName = "2.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val tmdbKey = secret("TMDB_API_KEY").ifBlank { "8476a7ab80ad76f0936744df0430e67c" }
        val traktKey = secret("TRAKT_CLIENT_ID").ifBlank { "3guafYpHbLYHojih11jw9UU52bN5n3KaN7PT-2qwAo8" }
        val gdriveId = secret("GOOGLE_DRIVE_CLIENT_ID")
        val gdriveSecret = secret("GOOGLE_DRIVE_CLIENT_SECRET")
        buildConfigField("String", "BASIC_AUTH_USER", quoted(secret("BASIC_AUTH_USER")))
        buildConfigField("String", "BASIC_AUTH_PASS", quoted(secret("BASIC_AUTH_PASS")))
        buildConfigField("String", "TMDB_API_KEY", quoted(tmdbKey))
        buildConfigField("String", "MDBLIST_API_KEY", quoted(secret("MDBLIST_API_KEY")))
        buildConfigField("String", "TRAKT_CLIENT_ID", quoted(traktKey))
        buildConfigField("String", "GOOGLE_DRIVE_CLIENT_ID", quoted(gdriveId))
        buildConfigField("String", "GOOGLE_DRIVE_CLIENT_SECRET", quoted(gdriveSecret))

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            buildConfigField("boolean", "SOLO_GRATIS", "false")
        }
        create("amazon") {
            dimension = "distribution"
            buildConfigField("boolean", "SOLO_GRATIS", "true")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            val storePath = secret("TIVIPRO_KEYSTORE_PATH")
            val defaultKsFile = rootProject.file("keystore/tivipro_release.jks")
            if (storePath.isNotBlank() && rootProject.file(storePath).exists()) {
                storeFile = rootProject.file(storePath)
                storePassword = secret("TIVIPRO_KEYSTORE_PASSWORD")
                keyAlias = secret("TIVIPRO_KEY_ALIAS")
                keyPassword = secret("TIVIPRO_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            } else if (defaultKsFile.exists()) {
                storeFile = defaultKsFile
                storePassword = "tivipro123"
                keyAlias = "tivipro"
                keyPassword = "tivipro123"
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    packaging {
        resources {
            excludes += listOf(
                "META-INF/*.version",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.kotlin_module",
                "META-INF/maven/**",
                "META-INF/proguard/**",
                "**/attach_hotspot_windows.dll",
                "META-INF/licenses/**",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1"
            )
        }
        jniLibs {
            excludes += listOf(
                "**/gdb.setup",
                "**/gdbserver",
                "**/*.la",
                "**/*.a"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val flavor = variant.flavorName ?: ""
            val buildType = variant.buildType ?: ""
            val filter = output.filters.firstOrNull()?.identifier
            val name = if (filter != null) {
                "tivipro-$flavor-$buildType-$filter.apk"
            } else if (flavor.isNotBlank()) {
                "tivipro-$flavor-$buildType.apk"
            } else {
                "tivipro.apk"
            }
            output.outputFileName.set(name)
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.adaptive)
    implementation(libs.androidx.compose.adaptive.layout)
    implementation(libs.androidx.compose.adaptive.navigation3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation(libs.play.services.auth)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.coil.compose)
    implementation(libs.converter.moshi)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.logging.interceptor)
    implementation(libs.material)
    implementation(libs.moshi.kotlin)
    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.retrofit)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    "ksp"(libs.moshi.kotlin.codegen)
}

abstract class CopyApkTask : DefaultTask() {
    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputFile: RegularFileProperty

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun copy() {
        val inF = inputFile.orNull?.asFile
        if (inF != null && inF.exists()) {
            inF.copyTo(outputFile.get().asFile, overwrite = true)
            logger.lifecycle("Copied APK to ${outputFile.get().asFile}")
        }
    }
}

val copyGithubReleaseApk = tasks.register<CopyApkTask>("copyGithubReleaseApk") {
    inputFile.set(layout.buildDirectory.file("outputs/apk/github/release/tivipro-github-release.apk"))
    outputFile.set(layout.projectDirectory.file("../tivipro.apk"))
}

val copyAmazonReleaseApk = tasks.register<CopyApkTask>("copyAmazonReleaseApk") {
    inputFile.set(layout.buildDirectory.file("outputs/apk/amazon/release/tivipro-amazon-release.apk"))
    outputFile.set(layout.projectDirectory.file("../tivipro-amazon.apk"))
}

tasks.configureEach {
    if (name == "assembleGithubRelease") {
        finalizedBy(copyGithubReleaseApk)
    } else if (name == "assembleAmazonRelease") {
        finalizedBy(copyAmazonReleaseApk)
    }
}
