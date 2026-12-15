package by.anatolyloyko.ams.telemetry.redis

import io.lettuce.core.codec.StringCodec
import io.lettuce.core.protocol.CommandArgs
import io.lettuce.core.protocol.RedisCommand
import io.lettuce.core.tracing.LettuceObservationContext
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class LettuceKeyObservationFilterTest {
    private val filter = LettuceKeyObservationFilter()

    @Test
    fun `must add first redis key as high cardinality key value`() {
        val args = CommandArgs(StringCodec.UTF8)
            .addKey("session:123")
            .addKey("session:456")
        val command = mockk<RedisCommand<String, String, String>>()
        every { command.args } returns args

        val context = LettuceObservationContext("test")
        context.setCommand(command)

        val result = filter.map(context)

        assertThat(result).isSameAs(context)
        assertThat(context.getHighCardinalityKeyValue(DB_REDIS_KEY)?.value)
            .isEqualTo("session:123")
    }

    @Test
    fun `must not add key value when lettuce context has no command`() {
        val context = LettuceObservationContext("test")

        val result = filter.map(context)

        assertThat(result).isSameAs(context)
        assertThat(context.getHighCardinalityKeyValue(DB_REDIS_KEY)).isNull()
    }

    @Test
    fun `must not add key value when lettuce context command has no args`() {
        val command = mockk<RedisCommand<String, String, String>>()
        every { command.args } returns CommandArgs(StringCodec.UTF8)

        val context = LettuceObservationContext("test")
        context.setCommand(command)

        val result = filter.map(context)

        assertThat(result).isSameAs(context)
        assertThat(context.getHighCardinalityKeyValue(DB_REDIS_KEY)).isNull()
    }

    @Test
    fun `must not add key value when lettuce context command args has no keys`() {
        val command = mockk<RedisCommand<String, String, String>>()
        every { command.args } returns null

        val context = LettuceObservationContext("test")
        context.setCommand(command)

        val result = filter.map(context)

        assertThat(result).isSameAs(context)
        assertThat(context.getHighCardinalityKeyValue(DB_REDIS_KEY)).isNull()
    }

    @Test
    fun `must not add key value when context is not lettuce observation context`() {
        val context = io.micrometer.observation.Observation.Context()

        val result = filter.map(context)

        assertThat(result).isSameAs(context)
        assertThat(context.getHighCardinalityKeyValue(DB_REDIS_KEY)).isNull()
    }
}
