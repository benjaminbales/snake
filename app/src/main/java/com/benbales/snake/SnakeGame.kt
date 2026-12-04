package com.benbales.snake

import kotlin.random.Random

data class Cell(val x: Int, val y: Int)

enum class Direction(val dx: Int, val dy: Int) {
    Up(0, -1), Down(0, 1), Left(-1, 0), Right(1, 0);

    fun isOpposite(other: Direction) = dx + other.dx == 0 && dy + other.dy == 0
}

enum class Phase { Ready, Playing, Paused, GameOver }

/**
 * Pure game rules, no Android code, so it can be unit tested.
 * The snake moves one cell per [step]. Hitting a wall or itself ends the game.
 */
class SnakeGame(
    val cols: Int = 18,
    val rows: Int = 24,
    private val random: Random = Random.Default,
) {
    var snake: List<Cell> = emptyList(); private set
    var food: Cell = Cell(0, 0); private set
    var direction: Direction = Direction.Right; private set
    var score: Int = 0; private set
    var phase: Phase = Phase.Ready; private set

    // Turns queued between steps, so two quick swipes (e.g. up then left) both register.
    private val pendingTurns = ArrayDeque<Direction>()

    init { reset() }

    fun reset() {
        val midY = rows / 2
        snake = listOf(Cell(4, midY), Cell(3, midY), Cell(2, midY))
        direction = Direction.Right
        pendingTurns.clear()
        score = 0
        food = randomFreeCell()
        phase = Phase.Ready
    }

    fun start() {
        if (phase == Phase.GameOver) reset()
        phase = Phase.Playing
    }

    fun togglePause() {
        phase = when (phase) {
            Phase.Playing -> Phase.Paused
            Phase.Paused -> Phase.Playing
            else -> phase
        }
    }

    fun pause() { if (phase == Phase.Playing) phase = Phase.Paused }

    fun turn(newDirection: Direction) {
        if (phase != Phase.Playing) return
        val last = pendingTurns.lastOrNull() ?: direction
        if (newDirection == last || newDirection.isOpposite(last)) return
        if (pendingTurns.size < 2) pendingTurns.addLast(newDirection)
    }

    /** Milliseconds between steps: starts relaxed and speeds up as you eat. */
    val tickMillis: Long get() = ((160 - score * 3).coerceAtLeast(70) / speed).toLong()

    /** Speed multiplier from settings: 0.6 = relaxed, 1.0 = normal, 1.6 = fast. */
    var speed: Float = 1f

    /** Advances one cell. Returns true if food was eaten this step. */
    fun step(): Boolean {
        if (phase != Phase.Playing) return false
        pendingTurns.removeFirstOrNull()?.let { direction = it }

        val head = snake.first()
        val next = Cell(head.x + direction.dx, head.y + direction.dy)
        val eats = next == food
        // The tail moves out of the way this step unless we're growing.
        val body = if (eats) snake else snake.dropLast(1)

        val hitsWall = next.x !in 0 until cols || next.y !in 0 until rows
        if (hitsWall || next in body) {
            phase = Phase.GameOver
            return false
        }

        snake = listOf(next) + body
        if (eats) {
            score++
            if (snake.size == cols * rows) {
                phase = Phase.GameOver // board full: you won
            } else {
                food = randomFreeCell()
            }
        }
        return eats
    }

    private fun randomFreeCell(): Cell {
        val occupied = snake.toHashSet()
        val free = ArrayList<Cell>(cols * rows - occupied.size)
        for (y in 0 until rows) for (x in 0 until cols) {
            val c = Cell(x, y)
            if (c !in occupied) free.add(c)
        }
        return free[random.nextInt(free.size)]
    }

    /** For tests: place food at a specific cell. */
    internal fun placeFood(cell: Cell) { food = cell }
}
