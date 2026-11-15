package com.emberr.presentation.settings.about

import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class OpenSourceLicenseDefinitionsTest {

    private val libraries: List<Library> = Libs.Builder()
        .withJson(File("src/commonMain/composeResources/files/aboutlibraries.json").readText())
        .build()
        .libraries

    private fun libraryWithId(uniqueId: String): Library? = libraries.firstOrNull { it.uniqueId == uniqueId }

    @Test
    fun includesEveryHandAddedEntry() {
        val handAddedIds = listOf(
            "steveruizok:perfect-freehand",
            "font:bricolage-grotesque",
            "font:fuzzy-bubbles",
            "font:inter",
            "font:jetbrains-mono",
            "font:lora",
            "font:merriweather",
            "font:open-sans",
            "font:poppins",
            "font:yuyu-short",
            "ggml-org:llama.cpp",
            "ggml-org:whisper.cpp",
            "leejet:stable-diffusion.cpp",
            "llvm:openmp",
            "jedisct1:libsodium"
        )

        handAddedIds.forEach { uniqueId ->
            assertTrue(libraryWithId(uniqueId) != null, "Missing hand-added entry $uniqueId")
        }
    }

    @Test
    fun sqlCipherCarriesItsLicenseText() {
        val sqlCipher = libraryWithId("net.zetetic:sqlcipher-android")
        assertTrue(sqlCipher != null, "SQLCipher is missing, so Android dependencies were not collected")
        assertTrue(sqlCipher.licenses.any { it.licenseContent?.contains("ZETETIC LLC") == true })
    }

    @Test
    fun includesDesktopOnlyDependencies() {
        assertTrue(libraries.any { it.uniqueId.startsWith("io.netty:") }, "Netty is missing, so desktop dependencies were not collected")
    }
}
