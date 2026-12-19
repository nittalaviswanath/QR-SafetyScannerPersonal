package com.example.qrsafetyscanner

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlSafetyCheckerTest {

    @Test
    fun explainThreatType_socialEngineering_returnsExpectedNameAndDescription() {
        val result = explainThreatType("SOCIAL_ENGINEERING")
        assertEquals("Social engineering / phishing", result.title)
        assertEquals(
            "This page may pretend to be a trusted person or organization to trick you into sharing information, such as a password or payment details.",
            result.description
        )
    }

    @Test
    fun explainThreatType_malware_returnsExpectedNameAndDescription() {
        val result = explainThreatType("MALWARE")
        assertEquals("Malware", result.title)
        assertEquals(
            "This site may try to deliver software designed to harm your device, data, or the people using it.",
            result.description
        )
    }

    @Test
    fun explainThreatType_unwantedSoftware_returnsExpectedNameAndDescription() {
        val result = explainThreatType("UNWANTED_SOFTWARE")
        assertEquals("Unwanted software", result.title)
        assertEquals(
            "This site may offer software that Google considers unwanted. It isn’t classified as malware, but it may behave in ways you don’t want.",
            result.description
        )
    }

    @Test
    fun explainThreatType_potentiallyHarmfulApplication_returnsExpectedNameAndDescription() {
        val result = explainThreatType("POTENTIALLY_HARMFUL_APPLICATION")
        assertEquals("Potentially harmful application", result.title)
        assertEquals(
            "An Android app from this source may be flagged by Google Play Protect as potentially harmful. Don’t install it unless you can verify the source.",
            result.description
        )
    }

    @Test
    fun explainThreatType_handlesWhitespaceAndCaseInsensitivity() {
        val result = explainThreatType("  social_engineering  ")
        assertEquals("Social engineering / phishing", result.title)
    }

    @Test
    fun explainThreatType_unknownThreat_formatsNameAndReturnsFallbackDescription() {
        val result = explainThreatType("SOME_FUTURE_THREAT")
        assertEquals("Some future threat", result.title)
        assertEquals(
            "Google Safe Browsing flagged this URL as a potential security threat.",
            result.description
        )
    }
}
