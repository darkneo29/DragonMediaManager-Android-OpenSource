package com.example.mediamanager.util

import org.junit.Assert.*
import org.junit.Test

class NetworkLogRedactionTest {
    @Test fun `request and response logs hide credential query values`() {
        for (prefix in listOf("--> GET ", "<-- 200 ")) {
            val output = redactApiCredentials(prefix +
                "https://example.test/api?mode=queue&apikey=secret%20key&token=other (15ms)")
            assertFalse(output.contains("secret"))
            assertFalse(output.contains("other"))
            assertTrue(output.contains("mode=queue"))
            assertTrue(output.contains("(15ms)"))
        }
    }
}
