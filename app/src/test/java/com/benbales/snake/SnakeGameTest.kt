package com.benbales.snake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SnakeGameTest {
    private fun newGame() = SnakeGame(cols = 10, rows = 10, random = Random(1)).apply {
        placeFood(Cell(0, 0))
        start()
    }

    @Test fun movesRight() {
        val g = newGame()
        g.step()
        assertEquals(Cell(5, 5), g.snake.first())
        assertEquals(3, g.snake.size)
    }

    @Test fun eatsAndGrows() {
        val g = newGame()
        g.placeFood(Cell(5, 5))
        assertTrue(g.step())
        assertEquals(1, g.score)
        assertEquals(4, g.snake.size)
    }

    @Test fun ignoresReverse() {
        val g = newGame()
        g.turn(Direction.Left)
        g.step()
        assertEquals(Cell(5, 5), g.snake.first())
    }

    @Test fun wallEndsGame() {
        val g = newGame()
        repeat(10) { g.step() }
        assertEquals(Phase.GameOver, g.phase)
    }

    @Test fun queuedTurnsBothApply() {
        val g = newGame()
        g.turn(Direction.Up)
        g.turn(Direction.Left)
        g.step(); g.step()
        assertEquals(Cell(3, 4), g.snake.first())
    }
}
