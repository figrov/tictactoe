import java.awt.Image
import java.awt.image.BufferedImage
import java.util.Properties
import javax.imageio.ImageIO

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi") version "1.3.5"
}

// FEAT-11 S6: релизная подпись из local.properties / env, безопасный fallback на debug.
val releaseProps = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}
fun releaseProp(key: String): String? =
    releaseProps.getProperty(key)?.takeIf { it.isNotBlank() } ?: System.getenv(key)?.takeIf { it.isNotBlank() }

val releaseStoreFile = releaseProp("RELEASE_STORE_FILE")
val releaseKeystore = releaseStoreFile?.let { rootProject.file(it) }

android {
    namespace = "io.github.figrov.tictactoe"
    compileSdk = 35

    signingConfigs {
        create("release") {
            releaseStoreFile?.let {
                storeFile = releaseKeystore
                storePassword = releaseProp("RELEASE_STORE_PASSWORD")
                keyAlias = releaseProp("RELEASE_KEY_ALIAS")
                keyPassword = releaseProp("RELEASE_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "io.github.figrov.tictactoe"
        minSdk = 26
        targetSdk = 35

        val buildNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
            ?: providers.exec {
                commandLine("git", "rev-list", "--count", "HEAD")
            }.standardOutput.asText.get().trim().toIntOrNull()
            ?: 1

        versionCode = buildNum
        versionName = "1.0.$buildNum"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // FEAT-11 S6: подпись release при наличии ключей, иначе debug-fallback (сборка не падает).
            signingConfig = if (releaseKeystore?.exists() == true) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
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
    }

    buildFeatures {
        compose = true
        buildConfig = true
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

    // Unit-тесты (JUnit 5 + JUnit 4 Vintage для Paparazzi @Rule)
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.0")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("app.cash.turbine:turbine:1.1.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    // Compose UI-тесты (для облачного эмулятора)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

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
            // Копируем ключевые скриншоты активной фичи (FEAT-06…FEAT-09 + FEAT-10 hotfix/polish).
            // Регрессионные скриншоты (RegressionSnapshotsTest) в docs/screens/ не попадают.
            inDir.listFiles()
                ?.filter {
                    it.extension == "png" && (
                        it.name.contains("feat06_") ||
                            it.name.contains("feat07_") ||
                            it.name.contains("feat08_") ||
                            it.name.contains("feat09_") ||
                            it.name.contains("feat10_") ||
                            it.name.contains("feat11_")
                        )
                }
                ?.forEach { png ->
                    val src = ImageIO.read(png)
                    if (src != null) {
                        val maxSide = 480
                        val scale = minOf(1.0, maxSide.toDouble() / maxOf(src.width, src.height))
                        val w = (src.width * scale).toInt().coerceAtLeast(1)
                        val h = (src.height * scale).toInt().coerceAtLeast(1)
                        val scaled = src.getScaledInstance(w, h, Image.SCALE_SMOOTH)
                        val outImg = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
                        val g = outImg.createGraphics()
                        g.drawImage(scaled, 0, 0, null)
                        g.dispose()
                        ImageIO.write(outImg, "png", File(outDir, png.name))
                    } else {
                        png.copyTo(File(outDir, png.name), overwrite = true)
                    }
                }
        }
    }
}

tasks.register<UpdateDocsScreensTask>("updateDocsScreens") {
    dependsOn("recordPaparazziDebug")
    snapshotsDir.set(layout.projectDirectory.dir("src/test/snapshots/images"))
    docsScreensDir.set(rootProject.layout.projectDirectory.dir("docs/screens"))
}