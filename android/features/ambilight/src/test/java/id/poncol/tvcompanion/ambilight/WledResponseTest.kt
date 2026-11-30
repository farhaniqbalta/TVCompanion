package id.poncol.tvcompanion.ambilight

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class WledResponseTest {
    @Test fun readsContentLengthAndStopsAtEndOfResponse() {
        val raw = "HTTP/1.1 200 OK\r\ncontent-length: 2\r\n\r\n{}trailing".byteInputStream()
        assertArrayEquals("{}".toByteArray(), readWledResponse(raw, true))
    }

    @Test fun rejectsRedirectsAndInvalidLengths() {
        for (raw in listOf(
            "HTTP/1.1 302 Found\r\nLocation: http://localhost\r\n\r\n",
            "HTTP/1.1 200 OK\r\nContent-Length: 999999\r\n\r\n",
            "HTTP/1.1 200 OK\r\nContent-Length: 4\r\n\r\n{}",
            "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nContent-Length: 2\r\n\r\n{}",
        )) assertThrows(raw, IOException::class.java) { readWledResponse(raw.byteInputStream(), true) }
    }

    @Test fun stripStateIsReadAsPercent() {
        assertEquals(StripState(true, 50), parseWledState("""{"on":true,"bri":128}""".toByteArray()))
        assertEquals(StripState(false, 100), parseWledState("""{"on":false,"bri":255}""".toByteArray()))
        assertEquals(StripState(true, 1), parseWledState("""{"on":true,"bri":1}""".toByteArray()))   // never 0%
        for (bad in listOf("nope", "{}", """{"on":"true","bri":5}""", """{"on":true}""", """{"on":true,"bri":300}""")) {
            assertNull(bad, parseWledState(bad.toByteArray()))
        }
    }

    @Test fun stripWritesOnlyTheGivenFields() {
        assertEquals("""{"on":false}""", wledBody(false, null))
        assertEquals("""{"bri":153}""", wledBody(null, 60))
        assertEquals("""{"on":true,"bri":255}""", wledBody(true, 100))
    }

    @Test fun everyPercentSurvivesTheRoundTrip() {
        for (percent in 1..100) {
            val bri = org.json.JSONObject(wledBody(true, percent)).getInt("bri")
            assertEquals(percent, parseWledState("""{"on":true,"bri":$bri}""".toByteArray())?.brightness)
        }
    }
}
