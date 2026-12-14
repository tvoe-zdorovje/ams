package by.anatolyloyko.ams.telemetry.redis

import io.lettuce.core.tracing.LettuceObservationContext
import io.micrometer.common.KeyValue
import io.micrometer.observation.Observation
import io.micrometer.observation.ObservationFilter
import java.nio.charset.StandardCharsets

const val DB_REDIS_KEY = "db.redis.key"

/**
 * Attaches the key of a Redis command to Lettuce observations (as [DB_REDIS_KEY] tag).
 *
 * The tag is high cardinality, so it is added to spans only and does not affect metrics.
 * Only the key is captured (the first one for multi-key commands) – values and other arguments are intentionally
 * skipped, since they may contain sensitive data (e.g. tokens).
 */
class LettuceKeyObservationFilter : ObservationFilter {
    override fun map(context: Observation.Context): Observation.Context {
        if (context is LettuceObservationContext && context.hasCommand()) {
            context
                .requiredCommand
                .args
                ?.firstEncodedKey
                ?.let {
                    context.addHighCardinalityKeyValue(
                        KeyValue.of(
                            DB_REDIS_KEY,
                            StandardCharsets.UTF_8.decode(it.duplicate()).toString()
                        )
                    )
                }
        }

        return context
    }
}
