package com.appsync.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFileNamesTest {
    @Test fun versionCodePreventsReusedVersionNameCollisions() {
        assertEquals("com.example.app_v41.apk", AppFileNames.forPackage("com.example.app", 41L, false))
        assertEquals("com.example.app_v42.apk", AppFileNames.forPackage("com.example.app", 42L, false))
    }

    @Test fun splitPackagesUseZipExtension() {
        assertEquals("com.example.app_v42.zip", AppFileNames.forPackage("com.example.app", 42L, true))
    }
}
