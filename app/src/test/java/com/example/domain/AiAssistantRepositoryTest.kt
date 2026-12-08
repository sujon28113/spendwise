package com.example.domain

import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AiAssistantRepositoryTest {

    @Test
    fun streamingIgnoresEmptyChunksAndCompletesNormally() = runTest {
        val events = channelFlow {
            withTimeout(1_000) {
                val response = collectAiTextChunks(
                    chunks = flowOf("A response", "", null),
                    onAccumulatedText = { send(AiStreamEvent.Streaming(it)) }
                )
                send(AiStreamEvent.Success(response))
            }
        }.toList()

        assertEquals(
            listOf(
                AiStreamEvent.Streaming("A response"),
                AiStreamEvent.Success("A response")
            ),
            events
        )
    }
}
