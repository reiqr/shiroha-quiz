import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val latexComparison = providers.gradleProperty("latexComparison").orNull
val noRatex = providers.gradleProperty("noRatex").isPresent
require(latexComparison == null || latexComparison in setOf("ratex", "katex")) {
    "latexComparison must be ratex or katex"
}
require(latexComparison == null || !noRatex) { "Do not combine latexComparison and noRatex" }
val latexSource = latexComparison ?: if (noRatex) "lite" else "katex"

android {
    namespace = "com.yiqiu.shirohaquiz"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        targetSdk = 34
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "variant"

    productFlavors {
        create("web") {
            dimension = "variant"
            applicationId = "com.yiqiu.shirohaquiz"
            versionCode = 64
            versionName = "0.8.15.1-alpha"
        }
        create("native") {
            dimension = "variant"
            testInstrumentationRunner = "com.yiqiu.shirohaquiz.state.QuizRepositoryCloudRestoreSafetyInstrumentation"
            applicationId = "com.reqir.shirohaquiz"
            buildConfigField("String", "UNIFIED_VERSION", "\"2.8.18-beta\"")
            versionCode = if (latexComparison != null) 229 else 228
            buildConfigField("boolean", "MATH_RENDERING_ENABLED", (latexSource != "lite").toString())
            buildConfigField("boolean", "LATEX_COMPARISON_ENABLED", (latexComparison != null).toString())
            buildConfigField("boolean", "PRACTICE_SAMPLE_ENABLED", (providers.gradleProperty("practiceTrial").orNull == "true").toString())
            versionName = when {
                latexComparison != null -> "0.9.25-$latexComparison-test-builtin"
                noRatex -> "0.9.25-lite"
                else -> "0.9.25"
            }
            if (latexComparison != null) {
                applicationIdSuffix = ".$latexComparison.test"
            }
        }
    }

    signingConfigs {
        create("release") {
            val props = Properties()
            val propsFile = rootProject.file(
                providers.gradleProperty("releaseSigningProperties").getOrElse("keystore.properties")
            )
            if (propsFile.exists()) {
                props.load(propsFile.inputStream())
                storeFile = propsFile.parentFile.resolve(props["storeFile"] as String)
                storePassword = props["storePassword"] as String
                keyAlias = props["keyAlias"] as String
                keyPassword = props["keyPassword"] as String
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName(if (latexComparison != null) "debug" else "release")
            isMinifyEnabled = true
            isShrinkResources = true
            // Only the RaTeX comparison package contains an Android native library.
            if (latexSource == "ratex") {
                ndk {
                    abiFilters += listOf("arm64-v8a")
                }
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-XXLanguage:+BreakContinueInInlineLambdas"
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    sourceSets.getByName("native").apply {
        java.srcDir("src/$latexSource/java")
        if (latexSource == "katex") assets.srcDir("src/katex/assets")
        if (latexComparison != null) {
            res.srcDir("src/$latexSource/res")
            assets.srcDir("src/latexComparison/assets")
        }
    }
    sourceSets.getByName("testNative").apply {
        java.srcDir("src/androidTestNative/java")
        if (latexSource == "katex") java.srcDir("src/testKatex/java")
    }
    testOptions.unitTests.isIncludeAndroidResources = true

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

androidComponents {
    if (latexComparison != null) {
        beforeVariants(selector().withFlavor("variant" to "web")) {
            it.enable = false
        }
    }
}

val exportWebReleaseApk by tasks.registering(Copy::class) {
    val webVersionName = android.productFlavors.getByName("web").versionName
    from(layout.buildDirectory.file("outputs/apk/web/release/app-web-release.apk"))
    into(layout.buildDirectory.dir("outputs/shiroha-quiz"))
    rename { "Shiroha-Quiz-v$webVersionName-web-release.apk" }
}

val exportNativeReleaseApk by tasks.registering(Copy::class) {
    val nativeVersionName = android.productFlavors.getByName("native").versionName
    from(layout.buildDirectory.file("outputs/apk/native/release/app-native-release.apk"))
    into(layout.buildDirectory.dir("outputs/shiroha-quiz"))
    rename { "Shiroha-Quiz-v$nativeVersionName-native-release.apk" }
}

afterEvaluate {
    if (latexComparison == null) {
        tasks.named("assembleWebRelease") {
            finalizedBy(exportWebReleaseApk)
        }
    }
    tasks.named("assembleNativeRelease") {
        finalizedBy(exportNativeReleaseApk)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    add("nativeImplementation", "androidx.work:work-runtime-ktx:2.9.1")
    if (latexSource == "ratex") {
        add("nativeImplementation", "io.github.erweixin:ratex-android:0.1.15")
    }
    testImplementation("junit:junit:4.13.2")
    add("testNativeImplementation", "net.sf.kxml:kxml2:2.3.0")
    add("testNativeImplementation", "org.robolectric:robolectric:4.12.2")
    add("testNativeImplementation", "org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
