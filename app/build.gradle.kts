import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localPropsProvider = providers.fileContents(
    rootProject.layout.projectDirectory.file("local.properties")
).asText.map { content ->
    Properties().apply { load(content.reader()) }
}

android {
    namespace = "com.toukirstudio.accentcoach"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.toukirstudio.accentcoach"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val geminiKey = localPropsProvider.orNull?.getProperty("GEMINI_API_KEY")?.trim().orEmpty()
        val escapedGeminiKey = geminiKey.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "GEMINI_API_KEY", "\"$escapedGeminiKey\"")
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            val localProps = localPropsProvider.orNull
            val configuredPath = localProps?.getProperty("RELEASE_STORE_FILE")?.trim().orEmpty()
            val keystoreFile = if (configuredPath.isNotEmpty()) {
                file(configuredPath)
            } else {
                rootProject.layout.projectDirectory.file("release-key-TKR.jks").asFile
            }
            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = localProps?.getProperty("RELEASE_STORE_PASSWORD").orEmpty()
                keyAlias = localProps?.getProperty("RELEASE_KEY_ALIAS").orEmpty()
                keyPassword = localProps?.getProperty("RELEASE_KEY_PASSWORD").orEmpty()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val releaseSigning = signingConfigs.getByName("release")
            signingConfig = if (releaseSigning.storeFile?.exists() == true) releaseSigning else signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            ndk {
                abiFilters += listOf("x86_64")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
 implementation(libs.androidx.core.ktx)
 implementation(libs.androidx.lifecycle.runtime.ktx)
 implementation(libs.androidx.lifecycle.viewmodel.compose)
 implementation(libs.androidx.activity.compose)

 implementation(platform(libs.androidx.compose.bom))
 implementation(libs.androidx.ui)
 implementation(libs.androidx.ui.graphics)
 implementation(libs.androidx.ui.tooling.preview)
 implementation(libs.androidx.material3)
 implementation(libs.androidx.material.icons.extended)
 implementation(libs.androidx.navigation.compose)
 implementation(libs.kotlinx.serialization.json)

 implementation(libs.androidx.room.runtime)
 implementation(libs.androidx.room.ktx)
 ksp(libs.androidx.room.compiler)

 implementation(libs.androidx.datastore.preferences)

 implementation(libs.kotlinx.coroutines.core)
 implementation(libs.kotlinx.coroutines.android)

 testImplementation(libs.junit)
 testImplementation(libs.kotlinx.coroutines.test)
 testImplementation(libs.turbine)
 debugImplementation(libs.androidx.ui.tooling)

 androidTestImplementation(platform(libs.androidx.compose.bom))
 androidTestImplementation(libs.androidx.ui.test.junit4)
 debugImplementation(libs.androidx.ui.test.manifest)
}