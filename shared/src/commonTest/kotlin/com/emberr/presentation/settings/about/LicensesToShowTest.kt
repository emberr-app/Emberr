package com.emberr.presentation.settings.about

import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import kotlin.test.Test
import kotlin.test.assertEquals

class LicensesToShowTest {

    private val genericMitTemplate = License(
        name = "MIT License",
        url = "https://spdx.org/licenses/MIT.html",
        spdxId = "MIT",
        licenseContent = "Copyright (c) <year> <copyright holders>",
        hash = "MIT"
    )

    private val realMitLicense = License(
        name = "MIT License",
        url = "https://github.com/jhy/jsoup/blob/master/LICENSE",
        spdxId = "MIT",
        licenseContent = "Copyright (c) 2009-2026 Jonathan Hedley",
        hash = "jsoup-mit"
    )

    private fun libraryWith(vararg licenses: License) = Library(
        uniqueId = "example:library",
        artifactVersion = null,
        name = "Example",
        description = null,
        website = null,
        developers = emptyList(),
        organization = null,
        scm = null,
        licenses = licenses.toSet()
    )

    @Test
    fun genericTemplateIsHiddenWhenRealCopyOfSameLicenseExists() {
        val shown = libraryWith(genericMitTemplate, realMitLicense).licensesToShow()

        assertEquals(listOf("jsoup-mit"), shown.map { it.hash })
    }

    @Test
    fun genericTemplateIsKeptWhenItIsTheOnlyCopy() {
        val shown = libraryWith(genericMitTemplate).licensesToShow()

        assertEquals(listOf("MIT"), shown.map { it.hash })
    }
}
