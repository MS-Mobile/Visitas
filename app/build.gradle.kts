import com.project.starter.easylauncher.filter.ColorRibbonFilter
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

@Suppress("DSL_SCOPE_VIOLATION") // TODO: Remove once KTIJ-19369 is fixed
plugins {
    alias(libs.plugins.com.android.application)
    alias(libs.plugins.com.google.devtools.ksp)
    alias(libs.plugins.com.google.dagger.hilt.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sentry.android.gradle.plugin)
    alias(libs.plugins.easylauncher)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.compose.screenshot)
}

android {
    namespace = "com.msmobile.visitas"
    compileSdk {
        // Accepts a major level ("37") or a minor SDK release ("37.1").
        val compileSdkLevel = libs.versions.android.compile.sdk.get()
        val majorLevel = compileSdkLevel.substringBefore('.').toInt()
        val minorLevel = compileSdkLevel.substringAfter('.', missingDelimiterValue = "").toIntOrNull()
        version = release(majorLevel) {
            minorApiLevel = minorLevel
        }
    }

    defaultConfig {
        applicationId = "com.msmobile.visitas"
        minSdk = libs.versions.android.min.sdk.get().toInt()
        targetSdk = libs.versions.android.target.sdk.get().toInt()
        versionCode = System.getenv(EnvKeys.VERSION_CODE)?.toIntOrNull() ?: 1
        versionName = requireVersionName()

        testInstrumentationRunner = "com.msmobile.visitas.HiltTestRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystoreFile = System.getenv(EnvKeys.KEYSTORE_FILE)
            if (keystoreFile != null) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv(EnvKeys.KEYSTORE_PASSWORD)
                keyAlias = System.getenv(EnvKeys.KEYSTORE_ALIAS)
                keyPassword = System.getenv(EnvKeys.KEYSTORE_PASSWORD)
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isDefault = true
            buildConfigField(
                "String",
                EnvKeys.ENCRYPTION_PASSPHRASE,
                "\"${System.getenv(EnvKeys.ENCRYPTION_PASSPHRASE) ?: ""}\""
            )
            buildConfigField(
                "String",
                EnvKeys.SENTRY_DSN,
                "\"${System.getenv(EnvKeys.SENTRY_DSN) ?: ""}\""
            )
        }
        release {
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            buildConfigField(
                "String",
                EnvKeys.ENCRYPTION_PASSPHRASE,
                "\"${requireEnvVariable(EnvKeys.ENCRYPTION_PASSPHRASE)}\""
            )
            buildConfigField(
                "String",
                EnvKeys.SENTRY_DSN,
                "\"${requireEnvVariable(EnvKeys.SENTRY_DSN)}\""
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("appfunctions:aggregateAppFunctions", "true")
}

sentry {
    val sentryOrg = System.getenv(EnvKeys.SENTRY_ORG)
    val sentryProject = System.getenv(EnvKeys.SENTRY_PROJECT)
    val sentryAuthToken = System.getenv(EnvKeys.SENTRY_AUTH_TOKEN)

    if (
        !sentryOrg.isNullOrBlank()
        && !sentryProject.isNullOrBlank()
        && !sentryAuthToken.isNullOrBlank()
    ) {
        org.set(sentryOrg)
        projectName.set(sentryProject)
        authToken.set(sentryAuthToken)
        autoUploadProguardMapping.set(true)
        includeSourceContext.set(true)
    } else {
        autoUploadProguardMapping.set(false)
        includeSourceContext.set(false)
    }

    tracingInstrumentation {
        enabled.set(true)
        features.set(
            setOf(
                io.sentry.android.gradle.extensions.InstrumentationFeature.DATABASE,
                io.sentry.android.gradle.extensions.InstrumentationFeature.FILE_IO,
                io.sentry.android.gradle.extensions.InstrumentationFeature.COMPOSE,
            )
        )
    }
}

easylauncher {
    buildTypes {
        create("debug") {
            filters(
                customRibbon(
                    gravity = ColorRibbonFilter.Gravity.BOTTOM,
                    label = "DEV"
                )
            )

        }
        create("release") {
            enable(false)
        }
    }
}

dependencies {

    implementation(libs.appfunctions)
    implementation(libs.appfunctions.service)
    ksp(libs.appfunctions.compiler)

    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.compose)
    implementation(libs.activity.compose)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.material3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.moshi)
    implementation(libs.moshi.kotlin)
    implementation(libs.hilt.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.play.services.location)
    implementation(libs.play.appupdate)
    implementation(libs.play.appupdate.ktx)
    implementation(libs.material.icons)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.androidx.security.crypto)
    implementation(libs.webkit)
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(platform(libs.sentry.bom))
    implementation(libs.sentry.android)
    implementation(libs.sentry.compose)
    implementation(libs.sentry.sqlite)
    ksp(libs.room.compiler)
    ksp(libs.moshi.kotlin.codegen)
    ksp(libs.dagger.compiler)
    ksp(libs.hilt.compiler)
    constraints {
        // Dagger lags behind Kotlin releases, and its bundled kotlin-metadata-jvm rejects classes
        // compiled by a newer Kotlin: https://github.com/google/dagger/issues/5415
        ksp(libs.kotlin.metadata.jvm)
        kspAndroidTest(libs.kotlin.metadata.jvm)
    }
    testImplementation(platform(libs.kotlinx.coroutines.bom))
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.kotlinx.coroutines.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // Add these testing dependencies
    androidTestImplementation(libs.hilt.android.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.android.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    kspAndroidTest(libs.hilt.android.compiler)

    debugImplementation(libs.ui.tooling)
    screenshotTestImplementation(libs.screenshot.validation.api)
    screenshotTestImplementation(libs.ui.tooling)
}

private object EnvKeys {
    const val VERSION_CODE = "VERSION_CODE"
    const val KEYSTORE_FILE = "KEYSTORE_FILE"
    const val KEYSTORE_PASSWORD = "KEYSTORE_PASSWORD"
    const val KEYSTORE_ALIAS = "KEYSTORE_ALIAS"
    const val ENCRYPTION_PASSPHRASE = "ENCRYPTION_PASSPHRASE"
    const val SENTRY_DSN = "SENTRY_DSN"
    const val SENTRY_ORG = "SENTRY_ORG"
    const val SENTRY_PROJECT = "SENTRY_PROJECT"
    const val SENTRY_AUTH_TOKEN = "SENTRY_AUTH_TOKEN"
}

private fun requireEnvVariable(key: String): String {
    return System.getenv(key) ?: error("$key environment variable is required for release builds")
}

private fun requireVersionName(): String {
    val versionPropsFile = file("${rootProject.projectDir}/version.properties")

    if (!versionPropsFile.exists()) {
        error("version.properties file not found at ${versionPropsFile.absolutePath}")
    }

    val versionProps = Properties().apply {
        versionPropsFile.inputStream().use { load(it) }
    }
    val versionName = versionProps.getProperty("versionName")
        ?: error("versionName property not found in version.properties")

    return versionName
}
