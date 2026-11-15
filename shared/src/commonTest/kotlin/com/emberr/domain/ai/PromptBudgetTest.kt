package com.emberr.domain.ai

import com.emberr.domain.ai.chat.ChatTurn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromptBudgetTest {

    private fun textOfTokenSize(tokens: Int): String = "x".repeat(tokens * 4)

    private fun turnOfTokenSize(tokens: Int, label: String): ChatTurn {
        val halfTokens = tokens / 2
        return ChatTurn(
            userMessage = label + "u".repeat(halfTokens * 4 - label.length),
            assistantMessage = "a".repeat(halfTokens * 4)
        )
    }

    @Test
    fun theOutputReservationCanNeverEatMoreThanHalfTheContextWindow() {
        val plan = PromptBudgetPlanner.plan(
            totalContextTokens = 100,
            outputReservationTokens = 10_000,
            systemPrompt = "",
            userQuestion = "",
            candidateHistory = emptyList(),
            candidateChunks = listOf(textOfTokenSize(50), textOfTokenSize(10))
        )

        assertEquals(listOf(textOfTokenSize(50)), plan.contextChunks)
    }

    @Test
    fun anOversizedChunkIsSkippedButSmallerOnesAfterItStillFit() {
        val oversizedChunk = textOfTokenSize(1_000)
        val smallChunk = textOfTokenSize(5)

        val plan = PromptBudgetPlanner.plan(
            totalContextTokens = 100,
            outputReservationTokens = 0,
            systemPrompt = "",
            userQuestion = "",
            candidateHistory = emptyList(),
            candidateChunks = listOf(oversizedChunk, smallChunk)
        )

        assertEquals(listOf(smallChunk), plan.contextChunks)
    }

    @Test
    fun historyStopsAtTheFirstTurnThatWillNotFitInsteadOfSkippingIt() {
        val oldestAndOversized = turnOfTokenSize(200, "oldest")
        val middle = turnOfTokenSize(10, "middle")
        val newest = turnOfTokenSize(10, "newest")

        val plan = PromptBudgetPlanner.plan(
            totalContextTokens = 100,
            outputReservationTokens = 0,
            systemPrompt = "",
            userQuestion = "",
            candidateHistory = listOf(oldestAndOversized, middle, newest),
            candidateChunks = emptyList()
        )

        assertEquals(listOf(middle, newest), plan.history)
    }

    @Test
    fun theNewestTurnsAreKeptAndHandedBackInTheOrderTheyHappened() {
        val oldest = turnOfTokenSize(10, "oldest")
        val middle = turnOfTokenSize(10, "middle")
        val newest = turnOfTokenSize(10, "newest")

        val plan = PromptBudgetPlanner.plan(
            totalContextTokens = 25,
            outputReservationTokens = 0,
            systemPrompt = "",
            userQuestion = "",
            candidateHistory = listOf(oldest, middle, newest),
            candidateChunks = emptyList()
        )

        assertEquals(listOf(middle, newest), plan.history)
    }

    @Test
    fun contextChunksAreOfferedTheBudgetBeforeTheChatHistory() {
        val chunk = textOfTokenSize(20)
        val turn = turnOfTokenSize(20, "turn")

        val plan = PromptBudgetPlanner.plan(
            totalContextTokens = 30,
            outputReservationTokens = 0,
            systemPrompt = "",
            userQuestion = "",
            candidateHistory = listOf(turn),
            candidateChunks = listOf(chunk)
        )

        assertEquals(listOf(chunk), plan.contextChunks)
        assertTrue(plan.history.isEmpty())
    }
}
