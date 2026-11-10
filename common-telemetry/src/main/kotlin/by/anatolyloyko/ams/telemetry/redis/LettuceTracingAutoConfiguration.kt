package by.anatolyloyko.ams.telemetry.redis

import io.lettuce.core.resource.ClientResources
import io.lettuce.core.tracing.MicrometerTracing
import io.micrometer.observation.ObservationRegistry
import org.springframework.boot.actuate.autoconfigure.observation.ObservationAutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.data.redis.ClientResourcesBuilderCustomizer
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration
import org.springframework.context.annotation.Bean

private const val REDIS_SERVICE_NAME = "redis"

/**
 * Enables tracing of Redis commands executed via Lettuce.
 *
 * Spring Boot 3.x auto-configures only Lettuce metrics, so tracing is plugged in here through Lettuce's own
 * Micrometer Observation integration ([MicrometerTracing]). The parent span is resolved by Lettuce itself:
 * - imperative API (e.g. `StringRedisTemplate`) – from the current observation of the calling thread;
 * - reactive API (e.g. `ReactiveStringRedisTemplate`) – from the Reactor context
 *   (`ObservationThreadLocalAccessor.KEY`, populated by WebFlux).
 *
 * Spans are enriched with the command key, see [LettuceKeyObservationFilter]. Command arguments are not included
 * in span tags: they may contain sensitive data (e.g. tokens).
 */
@AutoConfiguration(after = [ObservationAutoConfiguration::class], before = [RedisAutoConfiguration::class])
@ConditionalOnClass(ClientResources::class, MicrometerTracing::class)
@ConditionalOnBean(ObservationRegistry::class)
class LettuceTracingAutoConfiguration {
    @Bean
    fun lettuceTracingCustomizer(observationRegistry: ObservationRegistry) = ClientResourcesBuilderCustomizer {
        it.tracing(MicrometerTracing(observationRegistry, REDIS_SERVICE_NAME, false))
    }

    @Bean
    fun lettuceKeyObservationFilter() = LettuceKeyObservationFilter()
}
