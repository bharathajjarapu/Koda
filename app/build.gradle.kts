import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries.android)
}

// Release signing credentials: CI supplies them as env vars, local builds read
// them from local.properties (gitignored). Env wins so CI never picks up a
// stray local file.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingCredential(envName: String, propName: String): String? =
    System.getenv(envName) ?: localProps.getProperty(propName)

android {
    namespace = "com.ivor.ivormusic"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ivor.ivormusic.local"
        minSdk = 26
        targetSdk = 36
        versionCode = 32
        versionName = "5.4"
        manifestPlaceholders["appLabel"] = "Koda Local"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        // Keep transitive libraries from packaging every translation they
        // publish. Koda exposes exactly these locales in locales_config.xml;
        // unsupported library-only locales otherwise inflate resources.arsc
        // and can make Android imply that the whole app supports them.
        localeFilters += listOf(
            "en",
            "pt-rBR",
            "es",
            "fr",
            "de",
            "it",
            "nl",
            "sv",
            "cs",
            "ro",
            "el",
            "ru",
            "uk",
            "pl",
            "tr",
            "ar",
            "he",
            "fa",
            "hi",
            "th",
            "vi",
            "id",
            "ja",
            "ko",
            "zh-rCN",
            "zh-rTW",
        )
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
    signingConfigs {
        create("release") {
            storeFile = file("${project.rootDir}/keystore/ivormusic.jks")
            storePassword = signingCredential("KEYSTORE_PASSWORD", "keystore.storePassword")
            keyAlias = signingCredential("KEY_ALIAS", "keystore.keyAlias")
            keyPassword = signingCredential("KEY_PASSWORD", "keystore.keyPassword")
        }
    }

    buildTypes {
        debug {
            // Install beside the release app instead of replacing its data,
            // widgets and media session during testing.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "Koda Local Debug"
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // android.util.Log is a stub in JVM unit tests and throws
            // "not mocked" on every call, so anything that logs through KLog -
            // which is most of data/ - could not be unit tested at all. Return
            // defaults instead of throwing.
            isReturnDefaultValues = true
        }
    }

}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        // Direct-distribution APKs are the product here, so compress their DEX
        // payload instead of using AGP's minSdk-28+ mmap-oriented default.
        // Keep debug DEX uncompressed for the faster local install cycle.
        variant.packaging.dex.useLegacyPackaging.set(true)
    }
}

// AGP 9 removed the android.kotlinOptions {} block; Kotlin compiler settings live here now.
// The two opt-ins are load-bearing: the M3 Expressive APIs used across the UI layer
// (MaterialShapes, LoadingIndicator) are still experimental and will not compile without them.
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
        )
    }
}

// Bundled fonts are not Gradle dependencies, so their OFL entries are declared here.
aboutLibraries {
    collect {
        configPath = file("aboutlibraries")
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs.nio)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    // HCT scheme generation; UI remains Compose Material 3 Expressive.
    implementation(libs.material.color.utilities)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.coil.compose)
    // The home screen widget. Compose-shaped (Glance), which is why the
    // widget can share the app's design language without RemoteViews XML.
    implementation(libs.androidx.glance.appwidget)
    // Bridges a Material 3 ColorScheme into Glance, so the widgets follow the
    // palette chosen in Settings instead of raw system dynamic color.
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.palette)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kotlinx.coroutines.guava)
    // Local files may carry lyrics in ID3, Vorbis/FLAC, MP4 and other tag
    // formats. Keep that container-specific parsing out of the player.
    implementation(libs.jaudiotagger)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    // A real org.json on the unit-test classpath, shadowing the Android stub.
    // `isReturnDefaultValues` makes every stubbed android.jar method return a
    // default rather than throw, which is what lets KLog run in JVM tests - but
    // org.json is stubbed the same way, so JSONObject/JSONArray silently parse
    // to nothing. Any parser in data/ is untestable without this.
    testImplementation(libs.json.unit.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
