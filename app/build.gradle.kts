import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProps = Properties().apply {
    listOf("local.properties", "secrets.properties").forEach { filename ->
        val file = rootProject.file(filename)
        if (file.exists()) {
            file.inputStream().use(::load)
        }
    }
}

fun secret(vararg names: String, default: String = ""): String {
    for (name in names) {
        val fromLocal = localProps.getProperty(name)?.takeIf { it.isNotBlank() }
        if (fromLocal != null) return fromLocal.replace("\\", "\\\\").replace("\"", "\\\"")
        val fromGradleOrEnv = providers.gradleProperty(name)
            .orElse(providers.environmentVariable(name))
            .orNull
            ?.takeIf { it.isNotBlank() }
        if (fromGradleOrEnv != null) return fromGradleOrEnv.replace("\\", "\\\\").replace("\"", "\\\"")
        val fromSysEnv = System.getenv(name)?.takeIf { it.isNotBlank() }
        if (fromSysEnv != null) return fromSysEnv.replace("\\", "\\\\").replace("\"", "\\\"")
    }
    return default.replace("\\", "\\\\").replace("\"", "\\\"")
}

fun quoted(vararg names: String, default: String = ""): String = "\"${secret(*names, default = default)}\""

android {
    namespace = "com.rustyneko.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rustyneko.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 17
        versionName = "2.1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "ANILIST_CLIENT_ID", quoted("ANILIST_CLIENT_ID", "RUSTYNEKO_ANILIST_CLIENT_ID"))
        buildConfigField("String", "ANILIST_CLIENT_SECRET", quoted("ANILIST_CLIENT_SECRET", "RUSTYNEKO_ANILIST_CLIENT_SECRET"))
        buildConfigField(
            "String",
            "ANILIST_REDIRECT_URI",
            quoted("ANILIST_REDIRECT_URI", "RUSTYNEKO_ANILIST_REDIRECT_URI", default = "https://github.com/RustyBEAST1/rustyNEKO"),
        )
        buildConfigField("String", "MAL_CLIENT_ID", quoted("MAL_CLIENT_ID", "RUSTYNEKO_MAL_CLIENT_ID"))
        buildConfigField("String", "MAL_REDIRECT_URI", quoted("MAL_REDIRECT_URI", "RUSTYNEKO_MAL_REDIRECT_URI", default = "rustyneko://mal-callback"))
        buildConfigField("String", "KITSU_CLIENT_ID", quoted("KITSU_CLIENT_ID", "RUSTYNEKO_KITSU_CLIENT_ID"))
        buildConfigField("String", "KITSU_CLIENT_SECRET", quoted("KITSU_CLIENT_SECRET", "RUSTYNEKO_KITSU_CLIENT_SECRET"))
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
            )
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.room.testing)
}

fun registerVersionedApkExport(buildType: String) {
    val capitalized = buildType.replaceFirstChar { it.uppercase() }
    val taskName = "exportVersioned${capitalized}Apk"
    tasks.register<Copy>(taskName) {
        val version = android.defaultConfig.versionName ?: "0.1.0"
        val targetDir = rootProject.layout.projectDirectory.dir("releases/v$version")
        val targetName = "rustyNEKO-$version-$buildType.apk"
        val targetFile = targetDir.file(targetName).asFile
        val sourceDir = layout.buildDirectory.dir("outputs/apk/$buildType")

        doFirst {
            if (targetFile.exists()) {
                throw GradleException(
                    "Release APK already exists at ${targetFile.absolutePath}. " +
                        "Bump versionName and versionCode in app/build.gradle.kts before building a new APK.",
                )
            }
        }

        from(sourceDir) {
            include("*.apk")
        }
        into(targetDir)
        rename { targetName }
    }

    tasks.matching { it.name == "assemble$capitalized" }.configureEach {
        finalizedBy(taskName)
    }
}

registerVersionedApkExport("debug")
registerVersionedApkExport("release")