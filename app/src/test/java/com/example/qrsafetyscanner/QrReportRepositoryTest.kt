package com.example.qrsafetyscanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class QrReportRepositoryTest {
    @Test
    fun normalizeQrContent_treatsCaseAndTrailingSlashAsEquivalent() {
        val a = normalizeQrContent("  HTTPS://Example.COM/  ")
        val b = normalizeQrContent("https://example.com")
        assertEquals("https://example.com", a)
        assertEquals(a, b)
        assertEquals(hashNormalizedQrContent(a), hashNormalizedQrContent(b))
    }

    @Test
    fun normalizeQrContent_stripsTrailingSlashOnSubpathsAndDefaultPorts() {
        val a = normalizeQrContent("HTTP://Example.COM:80/Login/")
        val b = normalizeQrContent("http://example.com/Login")
        assertEquals("http://example.com/Login", a)
        assertEquals(a, b)
    }

    @Test
    fun normalizeQrContent_preservesQueryParametersAndNonUrlText() {
        val url1 = normalizeQrContent("https://example.com/path/?token=AbC")
        val url2 = normalizeQrContent("https://example.com/path?token=AbC")
        assertEquals(url1, url2)
        assertNotEquals(
            normalizeQrContent("https://example.com/path?token=AbC"),
            normalizeQrContent("https://example.com/path?token=xyz")
        )
        assertEquals("WIFI:T:WPA;S:MyNet;;", normalizeQrContent("  WIFI:T:WPA;S:MyNet;; "))
    }

    @Test
    fun sanitizeQrNote_trimsAndCapsLength() {
        assertEquals(null, sanitizeQrNote("   "))
        assertEquals("menu", sanitizeQrNote("  menu  "))
        val longNote = "a".repeat(MAX_QR_NOTE_LENGTH + 25)
        assertEquals(MAX_QR_NOTE_LENGTH, sanitizeQrNote(longNote)?.length)
    }
}
