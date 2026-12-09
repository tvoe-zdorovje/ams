package by.anatolyloyko.ams.common.infrastructure.logging

import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import org.assertj.core.api.WithAssertions
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.zalando.logbook.Correlation
import org.zalando.logbook.HttpMessage
import org.zalando.logbook.HttpRequest
import org.zalando.logbook.HttpResponse
import org.zalando.logbook.Origin
import org.zalando.logbook.Precorrelation
import java.time.Duration

private const val MAX_BODY_SIZE = -1

private const val TRUNCATED_MSG_TAIL = "<TRUNCATED>"

private const val METHOD = "GET"

private const val URI = "/restapi/resource"

private const val CONTENT = "{content}"

private val PREPARED = mutableMapOf<String, Any>()

private val STATUS = HttpStatus.OK.value()

private const val REASON_PHRASE = "reasonPhrase"

class PrettyHttpLogFormatterTest : WithAssertions {
    private val formatter = PrettyHttpLogFormatter(MAX_BODY_SIZE)

    @Test
    fun `format - must format request`() {
        val precorrelation = mockk<Precorrelation>()
        val request = mockk<HttpRequest> {
            every { origin } returns Origin.REMOTE
            every { method } returns METHOD
            every { requestUri } returns URI
        }
        val formatterSpy = spyk(formatter) {
            every { format(any()) } returns CONTENT
            every { prepare(precorrelation, request) } returns PREPARED
        }

        val result = formatterSpy.format(precorrelation, request)

        val expectedResult = """
            |Incoming Request: $METHOD $URI
            |$CONTENT
        """.trimMargin()

        assertThat(result).isEqualTo(expectedResult)
        verify(exactly = 1) {
            formatterSpy.prepare(precorrelation, request)
            formatterSpy.format(PREPARED)
        }
    }

    @Test
    fun `format - must format JSON response`() {
        val corelation = mockk<Correlation> {
            every { duration } returns Duration.ZERO
        }

        val response = mockk<HttpResponse> {
            every { origin } returns Origin.LOCAL
            every { status } returns STATUS
            every { reasonPhrase } returns REASON_PHRASE
            every { contentType } returns MediaType.APPLICATION_JSON_VALUE
        }
        val formatterSpy = spyk(formatter) {
            every { format(any()) } returns CONTENT
            every { prepare(corelation, response) } returns PREPARED
        }

        val result = formatterSpy.format(corelation, response)

        val expectedResult = """
            |Outgoing Response: $STATUS $REASON_PHRASE [0 ms]
            |$CONTENT
        """.trimMargin()

        assertThat(result).isEqualTo(expectedResult)
        verify(exactly = 1) {
            formatterSpy.prepare(corelation, response)
            formatterSpy.format(PREPARED)
        }
    }

    @Test
    fun `format - must format response with unknown body type`() {
        val corelation = mockk<Correlation> {
            every { duration } returns Duration.ZERO
        }

        val response = mockk<HttpResponse> {
            every { origin } returns Origin.LOCAL
            every { status } returns STATUS
            every { reasonPhrase } returns REASON_PHRASE
            every { contentType } returns null
        }
        val formatterSpy = spyk(formatter) {
            every { format(any()) } returns CONTENT
            every { prepare(corelation, response) } returns PREPARED
        }

        val result = formatterSpy.format(corelation, response)

        val expectedResult = """
            |Outgoing Response: $STATUS $REASON_PHRASE [0 ms]
            |$CONTENT
        """.trimMargin()

        assertThat(result).isEqualTo(expectedResult)
        verify(exactly = 1) {
            formatterSpy.prepare(corelation, response)
            formatterSpy.format(PREPARED)
        }
    }

    @Test
    fun `format - must format content`() {
        val content: MutableMap<String, Any> = mutableMapOf(
            "param1" to "value1",
            "param2" to "value2"
        )
        val expectedResult = """{
            |  "param1" : "value1",
            |  "param2" : "value2"
        |}""".trimMargin()

        val result = formatter.format(content)

        assertThat(result).isEqualTo(expectedResult)
    }

    @Test
    fun `prepareBody - must parse JSON message to map`() {
        val message = "{\"parameter\": \"value\"}"
        val expectedResult = mapOf("parameter" to "value")

        formatter.testPrepareBody(message, MediaType.APPLICATION_JSON, expectedResult)
    }

    @Test
    fun `prepareBody - must parse TEXT message to map`() {
        val message = "# some plain text data"
        val expectedResult = mapOf("RAW_RESPONSE" to message)

        formatter.testPrepareBody(message, MediaType.TEXT_PLAIN, expectedResult)
    }

    @Test
    fun `prepareBody - must parse WEIRD message to map`() {
        val message = "'1337'; DROP TABLE PASSWORDS;"
        val expectedResult = mapOf("RAW_RESPONSE" to message)

        formatter.testPrepareBody(message, null, expectedResult)
    }

    @Test
    fun `prepareBody - must truncate long message`() {
        val maxBodySize = 24
        val formatter = PrettyHttpLogFormatter(maxBodySize)
        val message = "{msg}".repeat(maxBodySize)
        val expectedMessage = message.substring(0, maxBodySize - TRUNCATED_MSG_TAIL.length) + TRUNCATED_MSG_TAIL
        val expectedResult = mapOf("RAW_RESPONSE" to expectedMessage)

        formatter.testPrepareBody(message, null, expectedResult)

        formatter.testPrepareBody(message, MediaType.TEXT_PLAIN, expectedResult)

        formatter.testPrepareBody(message, MediaType.APPLICATION_JSON, expectedResult)
    }

    private fun PrettyHttpLogFormatter.testPrepareBody(
        message: String,
        bodyContentType: MediaType?,
        expectedResult: Map<String, Any>,
    ) {
        val httpMessage = mockk<HttpMessage> {
            every { bodyAsString } returns message
            every { contentType } returns bodyContentType?.toString()
        }

        val result = prepareBody(httpMessage)

        assertThat(result.get()).isEqualTo(expectedResult)
    }
}
