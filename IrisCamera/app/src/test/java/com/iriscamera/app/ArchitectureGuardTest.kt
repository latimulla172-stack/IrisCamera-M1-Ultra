package com.iriscamera.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure JVM guards for the hybrid offline-first rules. Gradle runs unit tests with the module
 * directory (app/) as the working directory.
 */
class ArchitectureGuardTest {

    private val moduleDir = File(".").absoluteFile
    private val sourceRoot = File(moduleDir, "src/main/java/com/iriscamera/app")

    private fun kotlinFiles(folder: String): List<File> =
        File(sourceRoot, folder).walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun importsOf(file: File): List<String> =
        file.readLines().map { it.trim() }.filter { it.startsWith("import ") }

    @Test
    fun sourceTreeIsFound() {
        assertTrue("Expected ${sourceRoot.path}", sourceRoot.isDirectory)
        assertTrue(kotlinFiles("engine").isNotEmpty())
        assertTrue(kotlinFiles("state").isNotEmpty())
        assertTrue(kotlinFiles("ui").isNotEmpty())
        assertTrue(kotlinFiles("tracking").isNotEmpty())
    }

    @Test
    fun manifestDeclaresNetworkAccessOnlyForIsolatedOnlineModules() {
        val manifest = File(moduleDir, "src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.permission.INTERNET"))
        assertTrue(manifest.contains("android.permission.ACCESS_NETWORK_STATE"))

        // Online dependencies may live in ads/update packages, but camera and state layers
        // remain independent and do not make network requests themselves.
        val forbiddenCore = listOf("java.net", "okhttp3", "retrofit2", "io.ktor", "android.net.http")
        (kotlinFiles("engine") + kotlinFiles("state")).forEach { file ->
            importsOf(file).forEach { line ->
                forbiddenCore.forEach { prefix ->
                    assertFalse("${file.name} imports network client $prefix: $line", line.contains(" $prefix"))
                }
            }
        }
    }

    @Test
    fun onlineModulesAreSeparatedFromCameraEngine() {
        val onlinePackages = listOf("ads", "updates")
        val corePackages = listOf("engine", "state")
        corePackages.flatMap(::kotlinFiles).forEach { file ->
            importsOf(file).forEach { line ->
                onlinePackages.forEach { module ->
                    assertFalse("${file.name} depends on online module $module: $line", line.contains("com.iriscamera.app.$module"))
                }
            }
        }
    }

    @Test
    fun packageDeclarationsMatchDirectories() {
        val root = File(moduleDir, "src/main/java")
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val declared = file.readLines().first { it.startsWith("package ") }
                .removePrefix("package ").trim()
            val expected = file.parentFile.relativeTo(root).path.replace(File.separatorChar, '.')
            assertEquals("Package mismatch in ${file.name}", expected, declared)
        }
    }

    @Test
    fun uiOnlyImportsPreviewViewFromCameraX() {
        val forbidden = listOf(
            "androidx.camera.core", "androidx.camera.lifecycle", "androidx.camera.video",
            "androidx.camera.camera2", "android.hardware.camera2", "android.provider.MediaStore",
            "com.iriscamera.app.engine"
        )
        kotlinFiles("ui").forEach { file ->
            importsOf(file).forEach { line ->
                forbidden.forEach { prefix ->
                    assertFalse("${file.name} must not import $prefix: $line", line.contains(" $prefix"))
                }
            }
        }
    }

    @Test
    fun cameraCoreDoesNotImportOnlineOrCommercialModules() {
        val forbidden = listOf(
            "com.google.android.gms", "com.google.android.play", "com.android.billingclient",
            "java.net", "okhttp3", "retrofit2", "io.ktor", "android.net.http",
            "com.iriscamera.app.ads", "com.iriscamera.app.update", "com.iriscamera.app.premium",
            "com.iriscamera.app.ui"
        )
        (kotlinFiles("engine") + kotlinFiles("state")).forEach { file ->
            importsOf(file).forEach { line ->
                forbidden.forEach { prefix ->
                    assertFalse("${file.name} must not import $prefix: $line", line.contains(" $prefix"))
                }
            }
        }
    }

    @Test
    fun stateLayerDoesNotDependOnEngine() {
        kotlinFiles("state").forEach { file ->
            importsOf(file).forEach { line ->
                assertFalse("${file.name} imports engine: $line", line.contains("com.iriscamera.app.engine"))
            }
        }
    }
}
