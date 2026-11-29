plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi") version "1.3.5"
}

android {
    namespace = "com.example.game"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.game"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    applicationVariants.all {
        val variant = this
        variant.outputs
            .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
            .forEach { output ->
                val projectName = rootProject.name.lowercase()
                val version = variant.versionName
                val buildType = variant.buildType.name
                output.outputFileName = "$projectName-$version-$buildType.apk"
            }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.2")

    // Unit-тесты (JUnit 5 + JUnit 4 Vintage для Paparazzi @Rule)
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.0")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("app.cash.turbine:turbine:1.1.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    testImplementation("androidx.lifecycle:lifecycle-viewmodel:2.8.6")

    // Compose UI-тесты (для облачного эмулятора)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Автоматическая очистка docs/screens и копирование свежих скриншотов (100% совместимо с Configuration Cache)
abstract class UpdateDocsScreensTask : DefaultTask() {
    @get:InputDirectory
    @get:Optional
    abstract val snapshotsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val docsScreensDir: DirectoryProperty

    @TaskAction
    fun copyScreens() {
        val outDir = docsScreensDir.get().asFile
        if (outDir.exists()) {
            outDir.listFiles()?.forEach { it.delete() }
        } else {
            outDir.mkdirs()
        }
        val inDir = snapshotsDir.orNull?.asFile
        if (inDir != null && inDir.exists()) {
            inDir.listFiles()?.filter { it.extension == "png" }?.forEach { png ->
                png.copyTo(File(outDir, png.name), overwrite = true)
            }
        }
    }
}

tasks.register<UpdateDocsScreensTask>("updateDocsScreens") {
    dependsOn("recordPaparazziDebug")
    snapshotsDir.set(layout.projectDirectory.dir("src/test/snapshots/images"))
    docsScreensDir.set(rootProject.layout.projectDirectory.dir("docs/screens"))
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy("updateDocsScreens")
}