package by.anatolyloyko.ams.common.infrastructure.logging

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.zalando.logbook.Correlation
import org.zalando.logbook.HttpMessage
import org.zalando.logbook.HttpRequest
import org.zalando.logbook.HttpResponse
import org.zalando.logbook.Origin
import org.zalando.logbook.Precorrelation
import org.zalando.logbook.StructuredHttpLogFormatter
import java.util.Optional

private const val TRUNCATED_MSG_TAIL = "<TRUNCATED>"

private const val DEFAULT_BODY_SIZE_THRESHOLD = 4096

/**
 * A custom implementation of [StructuredHttpLogFormatter] that formats HTTP logs in a human-readable,
 * pretty-printed JSON structure.
 */
@Component
class PrettyHttpLogFormatter(
    @Value("\${logbook.write.max-body-size}")
    maxBodySize: Int,
) : StructuredHttpLogFormatter {
    private val maxBodySize = if (maxBodySize > 0) {
        maxBodySize
    } else {
        DEFAULT_BODY_SIZE_THRESHOLD
    } - TRUNCATED_MSG_TAIL.length

    private val objectMapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)

    /**
     * Formats an HTTP request before correlation is established.
     *
     * @param precorrelation The precorrelation ID associated with the request.
     * @param request The HTTP request being logged.
     * @return A formatted string representation of the HTTP request.
     */
    override fun format(precorrelation: Precorrelation, request: HttpRequest): String {
        val preparedContent = prepare(precorrelation, request)
        val delegateFormat = format(preparedContent)

        return """
            |${request.direction()} Request: ${request.method} ${request.requestUri}
            |$delegateFormat
        """.trimMargin()
    }

    /**
     * Formats an HTTP response after correlation is established.
     *
     * @param correlation The correlation ID associated with the response.
     * @param response The HTTP response being logged.
     * @return A formatted string representation of the HTTP response.
     */
    override fun format(correlation: Correlation, response: HttpResponse): String {
        val content = prepare(correlation, response)
        val delegateFormat = format(content)

        val duration = correlation.duration.toMillis()
        return """
            |${response.direction()} Response: ${response.status} ${response.reasonPhrase} [$duration ms]
            |$delegateFormat
        """.trimMargin()
    }

    /**
     * Parses the request/response body into a structured JSON format, if applicable.
     *
     * @param message The HTTP message containing the body.
     * @return An optional containing the parsed JSON body as a [Map], or empty if the body is empty.
     * @see StructuredHttpLogFormatter.prepareBody
     */
    @Suppress("UNCHECKED_CAST")
    override fun prepareBody(message: HttpMessage): Optional<Any> = (super.prepareBody(message) as Optional<String>)
        .map {
            val isSizeExceeded = it.length > maxBodySize
            if (message.supportPrettyFormatting() && !isSizeExceeded) {
                objectMapper.readValue(it as String, Map::class.java)
            } else {
                val body = if (isSizeExceeded) {
                    "${it.substring(0, maxBodySize)}$TRUNCATED_MSG_TAIL"
                } else it
                mapOf("RAW_RESPONSE" to body)
            }
        }

    /**
     * Serializes the given structured content into a formatted JSON string.
     *
     * @param content The structured HTTP log content.
     * @return A pretty-printed JSON representation of the content.
     */
    override fun format(content: MutableMap<String, Any>): String = objectMapper.writeValueAsString(content)

    /**
     * Determines whether the HTTP message is an incoming or outgoing request.
     *
     * @return `"Incoming"` if the message originated remotely, `"Outgoing"` otherwise.
     */
    private fun HttpMessage.direction(): String = if (origin == Origin.REMOTE) "Incoming" else "Outgoing"

    /**
     * Determines whether the HTTP message supports formatting as JSON by the content type.
     *
     * @return 'true' if the content type is 'application/json', otherwise 'false'
     */
    private fun HttpMessage.supportPrettyFormatting(): Boolean =
        contentType?.lowercase() == MediaType.APPLICATION_JSON_VALUE
}
