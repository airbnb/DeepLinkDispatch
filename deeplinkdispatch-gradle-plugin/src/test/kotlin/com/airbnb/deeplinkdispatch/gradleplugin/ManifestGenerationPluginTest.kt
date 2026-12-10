package com.airbnb.deeplinkdispatch.gradleplugin

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Functional tests for ManifestGenerationPlugin using Gradle TestKit.
 *
 * These tests verify:
 * - Plugin applies correctly to library modules
 * - Plugin rejects application modules
 * - Correct tasks are registered
 * - Task dependencies are wired correctly
 * - Manifest relocation works as expected
 */
class ManifestGenerationPluginTest {

    @get:Rule
    val testProjectDir = TemporaryFolder()

    private lateinit var buildFile: File
    private lateinit var settingsFile: File
    private lateinit var localPropertiesFile: File

    @Before
    fun setup() {
        settingsFile = testProjectDir.newFile("settings.gradle")
        buildFile = testProjectDir.newFile("build.gradle")
        localPropertiesFile = testProjectDir.newFile("local.properties")

        // Create minimal local.properties with SDK location
        val androidHome = System.getenv("ANDROID_HOME")
            ?: System.getenv("ANDROID_SDK_ROOT")
            ?: "${System.getProperty("user.home")}/Library/Android/sdk"
        localPropertiesFile.writeText("sdk.dir=$androidHome\n")

        settingsFile.writeText("""
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "test-project"
        """.trimIndent())

        // Create minimal AndroidManifest.xml
        val mainDir = testProjectDir.newFolder("src", "main")
        File(mainDir, "AndroidManifest.xml").writeText("""
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application />
            </manifest>
        """.trimIndent())
    }

    @Test
    fun `plugin applies successfully to library module`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("tasks", "--group=deeplinkdispatch", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result.output.lowercase()).contains("deeplinkdispatch")
        assertThat(result.output).contains("relocateDeepLinkManifestDebug")
        assertThat(result.output).contains("relocateDeepLinkManifestRelease")
    }

    @Test
    fun `plugin fails on application module with clear error message`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.application'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.app'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    applicationId "com.test.app"
                    minSdk 21
                    targetSdk 34
                    versionCode 1
                    versionName "1.0"
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("tasks", "--stacktrace")
            .withPluginClasspath()
            .buildAndFail()

        assertThat(result.output).contains("cannot be applied to application modules")
        assertThat(result.output).contains("only works with library modules")
    }

    @Test
    fun `relocate task is registered for each variant`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }

                buildTypes {
                    debug {}
                    release {}
                    staging {}
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("tasks", "--all", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result.output).contains("relocateDeepLinkManifestDebug")
        assertThat(result.output).contains("relocateDeepLinkManifestRelease")
        assertThat(result.output).contains("relocateDeepLinkManifestStaging")
    }

    @Test
    fun `manifest merge task is registered for each variant`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("tasks", "--all", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result.output).contains("debugGenerateManifestIntentFiltersForDeepLinkDispatch")
        assertThat(result.output).contains("releaseGenerateManifestIntentFiltersForDeepLinkDispatch")
    }

    @Test
    fun `assembleDebug succeeds without KSP generated manifest`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("assembleDebug", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result.task(":assembleDebug")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
        // Verify message about no manifest found
        assertThat(result.output).contains("No DeepLinkDispatch")
    }

    @Test
    fun `plugin works with product flavors`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }

                flavorDimensions = ["environment"]
                productFlavors {
                    dev {
                        dimension "environment"
                    }
                    prod {
                        dimension "environment"
                    }
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("tasks", "--all", "--stacktrace")
            .withPluginClasspath()
            .build()

        // Should have tasks for each flavor + build type combination
        assertThat(result.output).contains("relocateDeepLinkManifestDevDebug")
        assertThat(result.output).contains("relocateDeepLinkManifestDevRelease")
        assertThat(result.output).contains("relocateDeepLinkManifestProdDebug")
        assertThat(result.output).contains("relocateDeepLinkManifestProdRelease")
    }

    @Test
    fun `relocate task depends on KSP without realizing unrelated tasks`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.google.devtools.ksp'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }

            tasks.register("unrelatedTask") {
                println "unrelatedTask was realized"
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments(
                "relocateDeepLinkManifestDebug",
                "relocateDeepLinkAssetsDebug",
                "debugUnitTestGenerateManifestIntentFiltersForDeepLinkDispatch",
                "--dry-run",
                "--stacktrace"
            )
            .withPluginClasspath()
            .build()

        assertThat(result.output).contains(":kspDebugKotlin SKIPPED")
        assertThat(result.output).contains(":relocateDeepLinkManifestDebug SKIPPED")
        assertThat(result.output).contains(":relocateDeepLinkAssetsDebug SKIPPED")
        assertThat(result.output).contains(":debugUnitTestGenerateManifestIntentFiltersForDeepLinkDispatch SKIPPED")
        assertThat(result.output).doesNotContain("unrelatedTask was realized")
    }

    @Test
    fun `relocate task builds when KSP is applied but has no task for the variant`() {
        // Without Kotlin, KSP registers no kspDebugKotlin task.
        testProjectDir.newFile("gradle.properties").writeText("android.builtInKotlin=false\n")
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.google.devtools.ksp'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments(
                "relocateDeepLinkManifestDebug",
                "relocateDeepLinkAssetsDebug",
                "debugUnitTestGenerateManifestIntentFiltersForDeepLinkDispatch",
                "--dry-run",
                "--stacktrace"
            )
            .withPluginClasspath()
            .build()

        assertThat(result.output).doesNotContain("kspDebugKotlin")
        assertThat(result.output).contains(":relocateDeepLinkManifestDebug SKIPPED")
        assertThat(result.output).contains(":relocateDeepLinkAssetsDebug SKIPPED")
        assertThat(result.output).contains(":debugUnitTestGenerateManifestIntentFiltersForDeepLinkDispatch SKIPPED")
    }

    @Test
    fun `manifest merge task is up-to-date on second run`() {
        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        // First run
        val result1 = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("assembleDebug", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result1.task(":debugGenerateManifestIntentFiltersForDeepLinkDispatch")?.outcome)
            .isEqualTo(TaskOutcome.SUCCESS)

        // Second run without changes - should be up-to-date
        val result2 = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("assembleDebug", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result2.task(":debugGenerateManifestIntentFiltersForDeepLinkDispatch")?.outcome)
            .isEqualTo(TaskOutcome.UP_TO_DATE)
    }

    @Test
    fun `manifest merge task is cacheable`() {
        // Enable build cache via gradle.properties
        val gradleProperties = testProjectDir.newFile("gradle.properties")
        gradleProperties.writeText("org.gradle.caching=true\n")

        buildFile.writeText("""
            plugins {
                id 'com.android.library'
                id 'com.airbnb.deeplinkdispatch.manifest-generation'
            }

            android {
                namespace 'com.test.library'
                compileSdk {
                    version = release(${System.getProperty("test.compileSdk")}) {
                        it.minorApiLevel = ${System.getProperty("test.compileSdkMinor")}
                    }
                }
                buildToolsVersion '${System.getProperty("test.buildTools")}'

                defaultConfig {
                    minSdk 21
                }
            }
        """.trimIndent())

        // First run - populates cache
        GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("assembleDebug", "--build-cache", "--stacktrace")
            .withPluginClasspath()
            .build()

        // Clean and rebuild - should hit cache
        val result = GradleRunner.create()
            .withProjectDir(testProjectDir.root)
            .withArguments("clean", "assembleDebug", "--build-cache", "--stacktrace")
            .withPluginClasspath()
            .build()

        assertThat(result.task(":debugGenerateManifestIntentFiltersForDeepLinkDispatch")?.outcome)
            .isEqualTo(TaskOutcome.FROM_CACHE)
    }
}
