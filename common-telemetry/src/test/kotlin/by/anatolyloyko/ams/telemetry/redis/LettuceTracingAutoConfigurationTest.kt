package by.anatolyloyko.ams.telemetry.redis

import io.lettuce.core.resource.ClientResources
import io.lettuce.core.tracing.MicrometerTracing
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.getBean
import org.springframework.boot.actuate.autoconfigure.observation.ObservationAutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class LettuceTracingAutoConfigurationTest {
    private val contextRunner = ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                ObservationAutoConfiguration::class.java,
                LettuceTracingAutoConfiguration::class.java,
                RedisAutoConfiguration::class.java
            )
        )

    @Test
    fun `must enable micrometer tracing for lettuce client resources`() {
        contextRunner.run { context ->
            val tracing = context.getBean<ClientResources>().tracing()

            assertThat(tracing).isInstanceOf(MicrometerTracing::class.java)
            assertThat(tracing.isEnabled).isTrue()
            assertThat(tracing.includeCommandArgsInSpanTags()).isFalse()
        }
    }

    @Test
    fun `must back off when lettuce is not on the classpath`() {
        contextRunner
            .withClassLoader(FilteredClassLoader(ClientResources::class.java))
            .run { context -> assertThat(context).doesNotHaveBean(LettuceTracingAutoConfiguration::class.java) }
    }
}
