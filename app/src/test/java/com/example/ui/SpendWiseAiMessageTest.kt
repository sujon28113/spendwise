package com.example.ui

import com.example.domain.AiStreamEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendWiseAiMessageTest {

    @Test
    fun interruptedResponseKeepsPartialAnswerAndAddsOnlyOneError() {
        val partial = AiChatMessage(id = 1, isUser = false, text = "Current answer", isStreaming = true)
        val error = AiStreamEvent.Error(
            message = "The response was interrupted.",
            partialResponse = "Current answer"
        )

        val result = applyAiStreamError(listOf(partial), 1, 2, error)
        val repeatedResult = applyAiStreamError(result, 1, 2, error)

        assertEquals(2, repeatedResult.size)
        assertEquals("Current answer", repeatedResult[0].text)
        assertFalse(repeatedResult[0].isStreaming)
        assertFalse(repeatedResult[0].isError)
        assertEquals(1, repeatedResult.count { it.isError })
        assertTrue(repeatedResult.last().isError)
    }
}
