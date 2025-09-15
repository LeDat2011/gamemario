@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.mario2d

import android.graphics.BitmapFactory
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/* ================== CONFIG ================== */
private const val PLAYER_W = 60f
private const val PLAYER_H = 60f
private const val GRAVITY = 2200f
private const val MOVE_SPEED = 260f
private const val JUMP_VELOCITY = -1000f
private const val MAX_DY = 2600f
private const val WORLD_FLOOR_Y_BASE = 480f
private const val DEBUG_OVERLAY = true
private const val EPS = 0.5f
/* ============================================ */

private data class Box(var x: Float, var y: Float, var w: Float, var h: Float) {
    fun intersects(other: Box): Boolean {
        return x < other.x + other.w && x + w > other.x &&
                y < other.y + other.h && y + h > other.y
    }
}

/* ===== Helpers ===== */
private fun loadImageBitmapByName(context: android.content.Context, name: String): ImageBitmap? {
    val id = context.resources.getIdentifier(name, "drawable", context.packageName)
    if (id == 0) return null
    val bmp = android.graphics.BitmapFactory.decodeResource(context.resources, id) ?: return null
    return bmp.asImageBitmap()
}

private fun DrawScope.drawImageScaledCompat(
    image: ImageBitmap, dstLeft: Float, dstTop: Float, dstWidth: Float, dstHeight: Float
) {
    val sx = dstWidth / image.width
    val sy = dstHeight / image.height
    withTransform({ translate(dstLeft, dstTop); scale(sx, sy) }) { drawImage(image) }
}

/* ================== GAME SCREEN ================== */
@Composable
fun GameScreen(
    level: Level,
    onExitToMenu: () -> Unit = {},
    onWin: (Float) -> Unit = {}
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current

    val playerImg: ImageBitmap? = remember { loadImageBitmapByName(ctx, "player") }
    val bgImg: ImageBitmap? = remember { loadImageBitmapByName(ctx, "bg_game") }

    // ====== STATE ======
    var px by remember(level) { mutableStateOf(8f) }
    var py by remember(level) { mutableStateOf(WORLD_FLOOR_Y_BASE - PLAYER_H) }
    var vx by remember { mutableStateOf(0f) }
    var vy by remember { mutableStateOf(0f) }
    var onGround by remember { mutableStateOf(true) }
    var camX by remember { mutableStateOf(0f) }
    var leftPressed by remember { mutableStateOf(false) }
    var rightPressed by remember { mutableStateOf(false) }
    var jumpRequest by remember { mutableStateOf(false) }
    var elapsed by remember(level) { mutableStateOf(0f) }
    var hasWon by remember(level) { mutableStateOf(false) }

    fun resetGame(floorY: Float) {
        px = 8f; py = floorY - PLAYER_H
        vx = 0f; vy = 0f; camX = 0f
        onGround = true
        leftPressed = false; rightPressed = false; jumpRequest = false
        elapsed = 0f; hasWon = false
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0C1018))) {
        val screenH = with(density) { constraints.maxHeight.toFloat() }
        val floorY = remember(screenH) { WORLD_FLOOR_Y_BASE + (screenH - WORLD_FLOOR_Y_BASE) * 0.5f }
        LaunchedEffect(floorY, level) { resetGame(floorY) }

        // Map theo level
        val platforms = remember(floorY, level) {
            when (level) {
                Level.EASY -> buildList {
                    add(Box(0f, floorY, 8000f, 64f))
                    add(Box(360f, floorY - 120f, 200f, 24f))
                    add(Box(720f, floorY - 180f, 200f, 24f))
                    add(Box(1100f, floorY - 180f, 100f, 160f))
                    add(Box(1500f, floorY - 160f, 280f, 24f))
                }
                Level.NORMAL -> buildList {
                    add(Box(0f, floorY, 7000f, 64f))
                    add(Box(360f, floorY - 140f, 140f, 24f))
                    add(Box(620f, floorY - 240f, 140f, 24f))
                    add(Box(900f, floorY - 240f, 80f, 200f))
                    add(Box(1200f, floorY - 160f, 240f, 24f))
                    add(Box(1550f, floorY - 220f, 160f, 24f))
                    add(Box(1850f, floorY - 260f, 120f, 24f))
                }
                Level.HARD -> buildList {
                    add(Box(-200f, floorY, 9000f, 48f))
                    add(Box(420f, floorY - 180f, 110f, 22f))
                    add(Box(720f, floorY - 260f, 100f, 22f))
                    add(Box(1000f, floorY - 320f, 90f, 22f))
                    add(Box(1300f, floorY - 220f, 100f, 22f))
                    add(Box(1600f, floorY - 280f, 100f, 22f))
                    add(Box(1900f, floorY - 260f, 70f, 200f))
                    add(Box(2150f, floorY - 300f, 70f, 240f))
                    add(Box(2450f, floorY - 200f, 80f, 20f))
                    add(Box(2600f, floorY - 230f, 80f, 20f))
                    add(Box(2750f, floorY - 260f, 80f, 20f))
                }
            }
        }

        // Checkpoint/đích (đặt gần cuối)
        val goal = remember(level, floorY) { Box(2200f, floorY - 120f, 40f, 120f) }

        // Game loop
        LaunchedEffect(level) {
            var last = 0L
            while (true) {
                withFrameNanos { t ->
                    if (last == 0L) { last = t; return@withFrameNanos }
                    val dt = min((t - last) / 1_000_000_000f, 1f / 30f); last = t
                    if (!hasWon) elapsed += dt

                    vx = when {
                        hasWon -> 0f
                        leftPressed && !rightPressed -> -MOVE_SPEED
                        rightPressed && !leftPressed -> MOVE_SPEED
                        else -> 0f
                    }
                    if (!hasWon && jumpRequest && onGround) { vy = JUMP_VELOCITY; onGround = false }
                    jumpRequest = false
                    if (!hasWon) vy = min(vy + GRAVITY * dt, MAX_DY)

                    var newPx = px + vx * dt
                    val boundsX = Box(newPx, py, PLAYER_W, PLAYER_H)
                    var collidedX = false
                    var fixX = px
                    if (!hasWon) {
                        for (p in platforms) if (boundsX.intersects(p)) {
                            collidedX = true
                            fixX = if (vx > 0f) p.x - PLAYER_W - EPS else p.x + p.w + EPS
                            break
                        }
                    }
                    px = if (collidedX) fixX else newPx
                    if (collidedX) vx = 0f

                    var newPy = py + vy * dt
                    val boundsY = Box(px, newPy, PLAYER_W, PLAYER_H)
                    var collidedY = false
                    var groundedNow = false
                    var fixY = py
                    var bestPen = Float.MAX_VALUE
                    if (!hasWon) {
                        for (p in platforms) if (boundsY.intersects(p)) {
                            collidedY = true
                            if (vy > 0f) {
                                val pen = abs((newPy + PLAYER_H) - p.y)
                                if (pen < bestPen) { bestPen = pen; fixY = p.y - PLAYER_H - EPS; groundedNow = true }
                            } else if (vy < 0f) {
                                val pen = abs(newPy - (p.y + p.h))
                                if (pen < bestPen) { bestPen = pen; fixY = p.y + p.h + EPS }
                            }
                        }
                    }
                    py = if (collidedY) fixY else newPy
                    if (collidedY) vy = 0f
                    onGround = groundedNow

                    val targetCam = max(0f, px - 320f)
                    camX += (targetCam - camX) * min(1f, dt * 6f)

                    if (!hasWon && Box(px, py, PLAYER_W, PLAYER_H).intersects(goal)) {
                        hasWon = true
                    }
                }
            }
        }

        // Render
        Canvas(Modifier.fillMaxSize()) {
            // Background (parallax + tile)
            bgImg?.let { img ->
                val scale = size.height / img.height
                val tileW = img.width * scale
                val parallaxX = camX * 0.30f
                val startX = -((parallaxX % tileW) + tileW) % tileW
                var x = startX
                while (x < size.width) {
                    drawImageScaledCompat(img, x, 0f, tileW, size.height)
                    x += tileW
                }
            } ?: run { drawRect(Color(0xFF93C5FD)) }

            val grass = Color(0xFF22C55E); val darkGrass = Color(0xFF166534)
            platforms.forEach { p ->
                val left = p.x - camX
                if (left + p.w < 0f || left > size.width) return@forEach
                drawRect(grass, topLeft = Offset(left, p.y), size = Size(p.w, p.h))
                drawRect(darkGrass, topLeft = Offset(left, p.y), size = Size(p.w, 6f))
            }

            val goalLeft = goal.x - camX
            if (goalLeft + goal.w >= 0f && goalLeft <= size.width) {
                drawRect(Color(0xFFFFD700), topLeft = Offset(goalLeft, goal.y), size = Size(goal.w, goal.h))
                drawRect(Color(0xFFFF6B6B), topLeft = Offset(goalLeft + goal.w, goal.y), size = Size(24f, 14f))
            }

            val playerLeft = px - camX
            playerImg?.let { drawImageScaledCompat(it, playerLeft, py, PLAYER_W, PLAYER_H) }
                ?: run { drawRect(Color.Red, topLeft = Offset(playerLeft, py), size = Size(PLAYER_W, PLAYER_H)) }

            drawRect(color = darkGrass, topLeft = Offset(0f, floorY + 80f),
                size = Size(size.width, max(0f, size.height - floorY - 80f)))
        }

        // ====== CONTROLS (nút ← → JUMP) ======
        ControlsOverlay(
            onLeftChanged = { leftPressed = it },
            onRightChanged = { rightPressed = it },
            onJumpPressed = { if (!hasWon) jumpRequest = true } // khóa nhảy nếu đã thắng
        )

        // HUD + Buttons
        Box(Modifier.fillMaxSize()) {
            Text(
                text = "⏱ ${formatTime(elapsed)}",
                color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
            )
            Button(
                onClick = { resetGame(floorY) },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Restart") }
            OutlinedButton(
                onClick = onExitToMenu,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) { Text("Menu") }
        }

        if (hasWon) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🎉 Chiến thắng!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Thời gian: ${formatTime(elapsed)}")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { onWin(elapsed) }) { Text("Lưu & Về Menu") }
                            OutlinedButton(onClick = { resetGame(floorY) }) { Text("Chơi lại") }
                        }
                    }
                }
            }
        }

        if (DEBUG_OVERLAY) {
            val okPlayer = playerImg != null; val okBg = bgImg != null
            Box(Modifier.fillMaxSize()) {
                Text(
                    text = "Level=$level | player=${if (okPlayer) "OK" else "missing"} | bg=${if (okBg) "OK" else "missing"}",
                    color = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            }
        }
    }
}

/* ================== CONTROLS ================== */
@Composable
private fun ControlsOverlay(
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
    onJumpPressed: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                ControlButton("←", onPress = { onLeftChanged(true) }, onRelease = { onLeftChanged(false) })
                Spacer(Modifier.width(8.dp))
                ControlButton("→", onPress = { onRightChanged(true) }, onRelease = { onRightChanged(false) })
            }
            ControlButton("JUMP", onPress = { onJumpPressed() }, onRelease = { })
        }
    }
}

@Composable
private fun ControlButton(label: String, onPress: () -> Unit, onRelease: () -> Unit) {
    Box(
        modifier = Modifier.size(80.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF334155))
            .pointerInteropFilter { e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { onPress(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onRelease(); true }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) { Text(text = label, color = Color.White, fontWeight = FontWeight.Bold) }
}
