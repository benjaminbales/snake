package com.benbales.snake

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val Bg = Color(0xFF0E1A12)
private val Board = Color(0xFF15261B)
private val GridDot = Color(0xFF1D3325)
private val SnakeHead = Color(0xFF86EFAC)
private val SnakeBody = Color(0xFF4ADE80)
private val Food = Color(0xFFF87171)
private val TextMain = Color(0xFFE7F5EC)
private val TextDim = Color(0xFF8FB39C)
private val Button = Color(0xFF213A2A)
private val ButtonDown = Color(0xFF2F5A3E)

class MainActivity : ComponentActivity() {
    private val game = SnakeGame()
    private val sound = Chiptune()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SnakeScreen(game, sound) }
    }

    override fun onResume() {
        super.onResume()
        sound.start()
    }

    override fun onPause() {
        super.onPause()
        game.pause()
        sound.playing = false
        sound.stop()
    }
}

@Composable
fun SnakeScreen(game: SnakeGame, sound: Chiptune) {
    val prefs = LocalContext.current.getSharedPreferences("snake", Context.MODE_PRIVATE)
    val haptics = LocalHapticFeedback.current
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    var sfxOn by remember { mutableStateOf(prefs.getBoolean("sfx", true)) }
    var musicOn by remember { mutableStateOf(prefs.getBoolean("music", true)) }
    var hapticsOn by remember { mutableStateOf(prefs.getBoolean("haptics", true)) }
    var showSettings by remember { mutableStateOf(false) }
    var buttonSize by remember { mutableStateOf(prefs.getFloat("buttonSize", 72f)) }
    var speed by remember { mutableStateOf(prefs.getFloat("speed", 1f)) }
    var holdMs by remember { mutableStateOf(prefs.getFloat("holdMs", 0f)) }
    game.speed = speed
    sound.sfxOn = sfxOn
    sound.musicOn = musicOn

    fun buzz(strong: Boolean = false) {
        if (hapticsOn) {
            haptics.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        }
    }
    // Bumped after every change to the game so Compose redraws.
    var frame by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(game.phase) }

    fun refresh() {
        phase = game.phase
        sound.playing = game.phase == Phase.Playing
        if (game.score > best) {
            best = game.score
            prefs.edit().putInt("best", best).apply()
        }
        frame++
    }

    fun startOrToggle() {
        when (game.phase) {
            Phase.Ready, Phase.GameOver -> { game.start(); sound.begin() }
            Phase.Playing, Phase.Paused -> game.togglePause()
        }
        refresh()
    }

    // An arrow press also starts (or restarts) the game, heading that way if it can.
    fun press(dir: Direction) {
        buzz()
        if (game.phase == Phase.Ready || game.phase == Phase.GameOver) { game.start(); sound.begin() }
        else if (game.phase == Phase.Paused) game.togglePause()
        game.turn(dir)
        refresh()
    }

    LaunchedEffect(phase) {
        while (game.phase == Phase.Playing) {
            delay(game.tickMillis)
            val ate = game.step()
            if (ate) { sound.eat(); buzz() }
            if (game.phase == Phase.GameOver) { sound.gameOver(); buzz(strong = true) }
            refresh()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("SCORE ${game.score}", color = TextMain, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                    Text("BEST $best", color = TextDim, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.size(12.dp))
                PadButton("⚙", 48.dp, small = true) {
                    game.pause()
                    refresh()
                    showSettings = true
                }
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
                    .pointerInput(Unit) { detectTapGestures { startOrToggle() } },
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
                    Phase.Ready -> "Press an arrow\nto start"
                    Phase.Paused -> "Paused"
                    Phase.GameOver -> "Game over\nScore ${game.score}\n\nPress an arrow\nto play again"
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

        // D-pad: up on top, left/pause/right in the middle, down below.
        val btn = buttonSize.dp
        Column(
            modifier = Modifier.padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PadButton("▲", btn, holdMs = holdMs.toLong()) { press(Direction.Up) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PadButton("◀", btn, holdMs = holdMs.toLong()) { press(Direction.Left) }
                PadButton(if (phase == Phase.Playing) "❚❚" else "▶", btn, small = true) {
                    buzz()
                    startOrToggle()
                }
                PadButton("▶", btn, holdMs = holdMs.toLong()) { press(Direction.Right) }
            }
            PadButton("▼", btn, holdMs = holdMs.toLong()) { press(Direction.Down) }
        }
        Spacer(Modifier.size(4.dp))
    }

    if (showSettings) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .pointerInput(Unit) { detectTapGestures { showSettings = false } },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Board)
                    .pointerInput(Unit) { detectTapGestures { } } // taps inside don't close it
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("SETTINGS", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                SettingRow("Sound effects", sfxOn) { sfxOn = it; prefs.edit().putBoolean("sfx", it).apply() }
                SettingRow("Music", musicOn) { musicOn = it; prefs.edit().putBoolean("music", it).apply() }
                SettingRow("Haptics", hapticsOn) { hapticsOn = it; prefs.edit().putBoolean("haptics", it).apply() }
                SliderRow(
                    label = "Button size",
                    valueLabel = "${buttonSize.toInt()}",
                    value = buttonSize,
                    range = 56f..104f,
                ) { buttonSize = it; prefs.edit().putFloat("buttonSize", it).apply() }
                SliderRow(
                    label = "Press delay",
                    valueLabel = if (holdMs < 5f) "Instant" else "${holdMs.toInt()} ms",
                    value = holdMs,
                    range = 0f..150f,
                ) { holdMs = it; prefs.edit().putFloat("holdMs", it).apply() }
                SliderRow(
                    label = "Snake speed",
                    valueLabel = when {
                        speed < 0.85f -> "Chill"
                        speed < 1.2f -> "Normal"
                        else -> "Fast"
                    },
                    value = speed,
                    range = 0.6f..1.6f,
                ) { speed = it; prefs.edit().putFloat("speed", it).apply() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Button)
                        .pointerInput(Unit) { detectTapGestures { showSettings = false } }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("DONE", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextMain, fontSize = 18.sp)
            Text(valueLabel, color = TextDim, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = SnakeHead,
                activeTrackColor = SnakeBody,
                inactiveTrackColor = Button,
            ),
        )
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextMain, fontSize = 18.sp, modifier = Modifier.padding(end = 24.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Bg,
                checkedTrackColor = SnakeBody,
                uncheckedThumbColor = TextDim,
                uncheckedTrackColor = Button,
            ),
        )
    }
}

/**
 * Fires on touch-down, not on release. With [holdMs] > 0 the finger has to stay on the button
 * that long before it counts, so quick accidental brushes are ignored.
 */
@Composable
private fun PadButton(label: String, size: Dp, small: Boolean = false, holdMs: Long = 0, onPress: () -> Unit) {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(if (down) ButtonDown else Button)
            .pointerInput(holdMs) {
                detectTapGestures(onPress = {
                    down = true
                    if (holdMs <= 0) {
                        onPress()
                        tryAwaitRelease()
                    } else {
                        // null = still held when the delay ran out, so it counts.
                        val releasedEarly = withTimeoutOrNull(holdMs) { tryAwaitRelease() }
                        if (releasedEarly == null) {
                            onPress()
                            tryAwaitRelease()
                        }
                    }
                    down = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = TextMain, fontSize = if (small) 18.sp else 28.sp, fontWeight = FontWeight.Bold)
    }
}
