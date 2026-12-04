package com.benbales.snake

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs

private val Bg = Color(0xFF0E1A12)
private val Board = Color(0xFF15261B)
private val GridDot = Color(0xFF1D3325)
private val SnakeHead = Color(0xFF86EFAC)
private val SnakeBody = Color(0xFF4ADE80)
private val Food = Color(0xFFF87171)
private val TextMain = Color(0xFFE7F5EC)
private val TextDim = Color(0xFF8FB39C)

class MainActivity : ComponentActivity() {
    private val game = SnakeGame()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SnakeScreen(game) }
    }

    override fun onPause() {
        super.onPause()
        game.pause()
    }
}

@Composable
fun SnakeScreen(game: SnakeGame) {
    val prefs = LocalContext.current.getSharedPreferences("snake", Context.MODE_PRIVATE)
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    // Bumped after every change to the game so Compose redraws.
    var frame by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(game.phase) }

    fun refresh() {
        phase = game.phase
        if (game.score > best) {
            best = game.score
            prefs.edit().putInt("best", best).apply()
        }
        frame++
    }

    LaunchedEffect(phase) {
        while (game.phase == Phase.Playing) {
            delay(game.tickMillis)
            game.step()
            refresh()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("SNAKE", color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            Column(horizontalAlignment = Alignment.End) {
                Text("SCORE ${game.score}", color = TextMain, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                Text("BEST $best", color = TextDim, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(game.cols.toFloat() / game.rows)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Board)
                    .pointerInput(Unit) {
                        // One turn per swipe, decided as soon as the finger has moved far enough.
                        var total = Offset.Zero
                        var used = false
                        detectDragGestures(
                            onDragStart = { total = Offset.Zero; used = false },
                            onDrag = { change, amount ->
                                change.consume()
                                if (used) return@detectDragGestures
                                total += amount
                                if (total.getDistance() > 40f) {
                                    val dir = if (abs(total.x) > abs(total.y)) {
                                        if (total.x > 0) Direction.Right else Direction.Left
                                    } else {
                                        if (total.y > 0) Direction.Down else Direction.Up
                                    }
                                    game.turn(dir)
                                    used = true
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            when (game.phase) {
                                Phase.Ready, Phase.GameOver -> game.start()
                                Phase.Playing, Phase.Paused -> game.togglePause()
                            }
                            refresh()
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (frame < 0) return@Canvas // reading frame makes the canvas redraw after each step
                    val cell = size.width / game.cols
                    val pad = cell * 0.08f
                    for (y in 0 until game.rows) for (x in 0 until game.cols) {
                        drawCircle(GridDot, radius = cell * 0.06f, center = Offset((x + 0.5f) * cell, (y + 0.5f) * cell))
                    }
                    drawCircle(
                        Food,
                        radius = cell * 0.42f,
                        center = Offset((game.food.x + 0.5f) * cell, (game.food.y + 0.5f) * cell),
                    )
                    game.snake.forEachIndexed { i, c ->
                        drawRoundRect(
                            color = if (i == 0) SnakeHead else SnakeBody,
                            topLeft = Offset(c.x * cell + pad, c.y * cell + pad),
                            size = Size(cell - 2 * pad, cell - 2 * pad),
                            cornerRadius = CornerRadius(cell * 0.3f),
                        )
                    }
                }

                val overlay = when (phase) {
                    Phase.Ready -> "Tap to start\nSwipe to steer"
                    Phase.Paused -> "Paused\nTap to resume"
                    Phase.GameOver -> "Game over\nScore ${game.score}\n\nTap to play again"
                    Phase.Playing -> null
                }
                if (overlay != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xAA0E1A12)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            overlay,
                            color = TextMain,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Text(
            "Tap the board to pause",
            color = TextDim,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
