@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.example.mario2d

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import coil.decode.GifDecoder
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
import androidx.compose.ui.unit.sp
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
private const val DEBUG_OVERLAY = false
private const val EPS = 0.5f

// Monster & Bullet config
private const val MONSTER_W = 50f
private const val MONSTER_H = 50f
private const val MONSTER_SPEED = 100f
private const val BULLET_W = 12f
private const val BULLET_H = 12f
private const val BULLET_SPEED = 400f
/* ============================================ */

private data class Box(var x: Float, var y: Float, var w: Float, var h: Float) {
    fun intersects(other: Box): Boolean {
        return x < other.x + other.w && x + w > other.x &&
                y < other.y + other.h && y + h > other.y
    }
}

// Monster class with wall collision detection
private class Monster(
    var x: Float,
    var y: Float,
    var vx: Float = MONSTER_SPEED,
    var alive: Boolean = true,
    val startX: Float = x,
    val endX: Float = x + 200f
) {
    fun update(dt: Float, platforms: List<Box>, floorY: Float) {
        if (!alive) return
        
        // Calculate next position
        val nextX = x + vx * dt
        val nextBox = Box(nextX, y, MONSTER_W, MONSTER_H)
        
        // Check if monster will fall into pit (no platform below next position)
        var hasFloorSupport = false
        val checkBox = Box(nextX, y + MONSTER_H, MONSTER_W, 10f) // Check area below monster
        
        for (platform in platforms) {
            if (checkBox.intersects(platform) && platform.y >= floorY - 10f) {
                // There's a floor platform below next position
                hasFloorSupport = true
                break
            }
        }
        
        // If no floor support, monster will die (fall into pit)
        if (!hasFloorSupport) {
            alive = false
            return
        }
        
        // Check collision with platforms (walls)
        var hitWall = false
        for (platform in platforms) {
            if (nextBox.intersects(platform)) {
                // Check if this is a side collision (wall), not floor collision
                val currentBox = Box(x, y, MONSTER_W, MONSTER_H)
                val isCurrentlyOnPlatform = currentBox.intersects(platform) && 
                    (y + MONSTER_H - platform.y) < 10f // Currently standing on this platform
                
                if (!isCurrentlyOnPlatform) {
                    // This is a wall collision, not a floor collision
                    hitWall = true
                    break
                }
            }
        }
        
        // Check boundary limits as backup
        val atBoundary = nextX <= startX || nextX >= endX - MONSTER_W
        
        if (hitWall || atBoundary) {
            vx = -vx // Reverse direction
        } else {
            x = nextX // Move to next position
        }
    }
    
    fun getBox() = Box(x, y, MONSTER_W, MONSTER_H)
}

// Simple Bullet class  
private class Bullet(
    var x: Float,
    var y: Float,
    val vx: Float,
    var active: Boolean = true
) {
    fun update(dt: Float) {
        if (!active) return
        x += vx * dt
    }
    fun getBox() = Box(x, y, BULLET_W, BULLET_H)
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
    var shootRequest by remember { mutableStateOf(false) }
    var facingRight by remember { mutableStateOf(true) }
    var elapsed by remember(level) { mutableStateOf(0f) }
    var hasWon by remember(level) { mutableStateOf(false) }
    var isDead by remember(level) { mutableStateOf(false) }
    
    // Game objects
    var monsters by remember(level) { mutableStateOf(listOf<Monster>()) }
    var bullets by remember(level) { mutableStateOf(listOf<Bullet>()) }
    var gameFrame by remember { mutableStateOf(0L) }
    var bgScrollOffset by remember { mutableFloatStateOf(0f) }
    var isHittingWall by remember { mutableStateOf(false) }
    var lastWallHitTime by remember { mutableFloatStateOf(0f) }
    var musicStarted by remember { mutableStateOf(false) }
    var musicMuted by remember { mutableStateOf(false) }
    var allSoundsMuted by remember { mutableStateOf(false) }

    fun resetGame(floorY: Float) {
        px = 8f; py = floorY - PLAYER_H
        vx = 0f; vy = 0f; camX = 0f
        onGround = true
        leftPressed = false; rightPressed = false; jumpRequest = false; shootRequest = false
        facingRight = true
        elapsed = 0f; hasWon = false; isDead = false
        isHittingWall = false; lastWallHitTime = 0f
        musicStarted = false
        musicMuted = false; allSoundsMuted = false
        bullets = emptyList()
        
        // Initialize monsters
        monsters = when (level) {
            Level.EASY -> listOf(
                Monster(500f, floorY - MONSTER_H, MONSTER_SPEED, true, 400f, 700f),
                Monster(1000f, floorY - MONSTER_H, -MONSTER_SPEED, true, 900f, 1200f)
            )
            Level.NORMAL -> listOf(
                // Monsters trên sàn
                Monster(400f, floorY - MONSTER_H, MONSTER_SPEED, true, 300f, 500f),
                Monster(1000f, floorY - MONSTER_H, MONSTER_SPEED, true, 800f, 1200f),
                Monster(1800f, floorY - MONSTER_H, -MONSTER_SPEED, true, 1700f, 2000f),
                // Monsters trên thanh nhảy (chỉ 2 con)
                Monster(640f, floorY - 240f - MONSTER_H, -MONSTER_SPEED, true, 620f, 620f + 140f - MONSTER_W), // Thanh cao (620f, floorY - 240f, 140f, 24f)
                Monster(1870f, floorY - 260f - MONSTER_H, MONSTER_SPEED, true, 1850f, 1850f + 120f - MONSTER_W) // Thanh cuối (1850f, floorY - 260f, 120f, 24f)
            )
            Level.HARD -> listOf(
                // Monsters trên sàn
                Monster(600f, floorY - MONSTER_H, MONSTER_SPEED, true, 500f, 800f),
                Monster(1400f, floorY - MONSTER_H, MONSTER_SPEED, true, 1300f, 1700f),
                Monster(2500f, floorY - MONSTER_H, -MONSTER_SPEED, true, 2400f, 2800f),
                // Monsters trên thanh nhảy (chỉ 2 con khó nhất)
                Monster(1020f, floorY - 320f - MONSTER_H, MONSTER_SPEED, true, 1000f, 1000f + 90f - MONSTER_W), // Thanh cao nhất (1000f, floorY - 320f, 90f, 22f)
                Monster(1620f, floorY - 280f - MONSTER_H, MONSTER_SPEED, true, 1600f, 1600f + 100f - MONSTER_W) // Thanh khó (1600f, floorY - 280f, 100f, 22f)
            )
        }
    }

        // Sử dụng toàn bộ màn hình - không có padding cho system bars
        Box(Modifier.fillMaxSize()) {
        // Animated GIF Background - Sử dụng file GIF từ assets
        val context = LocalContext.current
        
        // Sound effects setup
        val shootSound = remember {
            MediaPlayer().apply {
                try {
                    val afd = context.assets.openFd("shoot_sound.mp3")
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        val jumpSound = remember {
            MediaPlayer().apply {
                try {
                    val afd = context.assets.openFd("jump_sound.mp3")
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        val wallHitSound = remember {
            MediaPlayer().apply {
                try {
                    val afd = context.assets.openFd("hit_the_wall.mp3")
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        val backgroundMusic = remember {
            MediaPlayer().apply {
                try {
                    val afd = context.assets.openFd("bg_soundtrack.mp3")
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                    isLooping = true // Lặp lại nhạc nền
                    setVolume(0.3f, 0.3f) // Âm lượng vừa phải để không át sound effects
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        // Cleanup MediaPlayer when composable is disposed
        DisposableEffect(Unit) {
            onDispose {
                try {
                    shootSound.release()
                    jumpSound.release()
                    wallHitSound.release()
                    backgroundMusic.release()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        // Function to play shoot sound
        fun playShootSound() {
            if (allSoundsMuted) return
            try {
                if (shootSound.isPlaying) {
                    shootSound.seekTo(0) // Reset to beginning if already playing
                } else {
                    shootSound.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Function to play jump sound
        fun playJumpSound() {
            if (allSoundsMuted) return
            try {
                if (jumpSound.isPlaying) {
                    jumpSound.seekTo(0) // Reset to beginning if already playing
                } else {
                    jumpSound.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Function to play wall hit sound
        fun playWallHitSound() {
            if (allSoundsMuted) return
            try {
                if (wallHitSound.isPlaying) {
                    wallHitSound.seekTo(0) // Reset to beginning if already playing
                } else {
                    wallHitSound.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Function to start background music
        fun startBackgroundMusic() {
            if (musicMuted || allSoundsMuted) return
            try {
                if (!backgroundMusic.isPlaying) {
                    backgroundMusic.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Function to stop background music
        fun stopBackgroundMusic() {
            try {
                if (backgroundMusic.isPlaying) {
                    backgroundMusic.pause()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // Function to toggle background music
        fun toggleBackgroundMusic() {
            musicMuted = !musicMuted
            if (musicMuted) {
                stopBackgroundMusic()
            } else if (!allSoundsMuted && musicStarted) {
                startBackgroundMusic()
            }
        }
        
        // Function to toggle all sounds
        fun toggleAllSounds() {
            allSoundsMuted = !allSoundsMuted
            if (allSoundsMuted) {
                stopBackgroundMusic()
            } else if (!musicMuted && musicStarted) {
                startBackgroundMusic()
            }
        }
        
        // Background Auto-Scrolling - PNG Image seamless theo chiều rộng màn hình
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val densityLocal = LocalDensity.current
            val screenWidthDp = maxWidth
            val screenWidthPx = with(densityLocal) { screenWidthDp.toPx() }
            val loopWidthPx = screenWidthPx // dùng đúng bề rộng màn hình để tránh chồng/đè
            // đảm bảo offset luôn dương trong [0, loopWidth)
            val rawOffset = bgScrollOffset % loopWidthPx
            val offsetPx = if (rawOffset < 0f) rawOffset + loopWidthPx else rawOffset

            // Vẽ 2 tấm nền kề nhau: vị trí -offset và -offset + width
            fun pxToDp(value: Float) = with(densityLocal) { value.toDp() }

            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.bg_img)
                    .crossfade(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = "Looping Background 0",
                modifier = Modifier
                    .width(screenWidthDp)
                    .fillMaxHeight()
                    .offset(x = pxToDp(-offsetPx)),
                contentScale = ContentScale.FillBounds
            )
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.bg_img)
                    .crossfade(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = "Looping Background 1",
                modifier = Modifier
                    .width(screenWidthDp)
                    .fillMaxHeight()
                    .offset(x = pxToDp(-offsetPx + loopWidthPx)),
                contentScale = ContentScale.FillBounds
            )
        }
        
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = with(density) { constraints.maxHeight.toFloat() }
        val floorY = remember(screenH) { WORLD_FLOOR_Y_BASE + (screenH - WORLD_FLOOR_Y_BASE) * 0.5f }
        LaunchedEffect(floorY, level) { resetGame(floorY) }

        // Map theo level (cached for performance)
        val platforms = remember(floorY, level) {
            when (level) {
                Level.EASY -> buildList {
                    // Tường biên (mở rộng)
                    add(Box(-50f, 0f, 50f, floorY + 100f)) // Tường trái
                    add(Box(2200f, 0f, 50f, floorY + 100f)) // Tường phải - mở rộng thêm 400f
                    // Sàn với 1 hố to
                    add(Box(0f, floorY, 600f, 64f)) // Sàn đầu
                    // HỐ DUY NHẤT: từ 600f đến 800f (rộng 200f - to hơn)
                    add(Box(800f, floorY, 1400f, 64f)) // Sàn cuối kéo dài thêm (từ 800f đến 2200f)
                    // Platforms
                    add(Box(360f, floorY - 120f, 200f, 24f)) // Thanh nhảy - giữ nguyên
                    add(Box(720f, floorY - 180f, 200f, 24f)) // Thanh nhảy - giữ nguyên (giúp nhảy qua hố)
                    add(Box(1100f, floorY - 180f, 100f, 180f + 64f)) // Cột dày - kéo dài
                    add(Box(1500f, floorY - 160f, 280f, 160f + 64f)) // Cột dày - kéo dài
                    add(Box(1900f, floorY - 140f, 150f, 24f)) // Thanh nhảy mới
                }
                Level.NORMAL -> buildList {
                    // Tường biên (mở rộng)
                    add(Box(-50f, 0f, 50f, floorY + 100f)) // Tường trái
                    add(Box(2600f, 0f, 50f, floorY + 100f)) // Tường phải - mở rộng thêm 500f
                    // Sàn với 2 hố to
                    add(Box(0f, floorY, 500f, 64f)) // Sàn đầu
                    // HỐ 1: từ 500f đến 750f (rộng 250f - to hơn)
                    add(Box(750f, floorY, 550f, 64f)) // Sàn giữa
                    // HỐ 2: từ 1300f đến 1600f (rộng 300f - rất to)
                    add(Box(1600f, floorY, 1000f, 64f)) // Sàn cuối kéo dài thêm (từ 1600f đến 2600f)
                    // Platforms
                    add(Box(360f, floorY - 140f, 140f, 24f)) // Thanh nhảy - giữ nguyên
                    add(Box(620f, floorY - 240f, 140f, 24f)) // Thanh nhảy - giúp qua hố 1
                    add(Box(900f, floorY - 240f, 80f, 240f + 64f)) // Cột dày - kéo dài
                    add(Box(1200f, floorY - 160f, 240f, 160f + 64f)) // Cột dày - kéo dài
                    add(Box(1550f, floorY - 220f, 160f, 24f)) // Thanh nhảy - giúp qua hố 2
                    add(Box(1850f, floorY - 260f, 120f, 24f)) // Thanh nhảy - giữ nguyên
                    add(Box(2200f, floorY - 180f, 120f, 24f)) // Thanh nhảy mới
                    add(Box(2400f, floorY - 200f, 100f, 24f)) // Thanh nhảy mới
                }
                Level.HARD -> buildList {
                    // Tường biên (mở rộng)
                    add(Box(-50f, 0f, 50f, floorY + 100f)) // Tường trái
                    add(Box(3800f, 0f, 50f, floorY + 100f)) // Tường phải - mở rộng thêm 800f
                    // Sàn với 2 hố cực to và nguy hiểm
                    add(Box(0f, floorY, 800f, 48f)) // Sàn đầu dài
                    // HỐ 1: từ 800f đến 1200f (rộng 400f - cực to)
                    add(Box(1200f, floorY, 600f, 48f)) // Sàn giữa
                    // HỐ 2: từ 1800f đến 2300f (rộng 500f - khổng lồ)
                    add(Box(2300f, floorY, 1500f, 48f)) // Sàn cuối kéo dài thêm (từ 2300f đến 3800f)
                    // Platforms
                    add(Box(420f, floorY - 180f, 110f, 22f)) // Thanh nhảy - giữ nguyên
                    add(Box(720f, floorY - 260f, 100f, 22f)) // Thanh nhảy - giữ nguyên
                    add(Box(1000f, floorY - 320f, 90f, 22f)) // Thanh nhảy - giúp qua hố 1
                    add(Box(1300f, floorY - 220f, 100f, 22f)) // Thanh nhảy - giữ nguyên
                    add(Box(1600f, floorY - 280f, 100f, 22f)) // Thanh nhảy - giữ nguyên
                    add(Box(1900f, floorY - 260f, 70f, 260f + 48f)) // Cột dày - kéo dài
                    add(Box(2150f, floorY - 300f, 70f, 300f + 48f)) // Cột dày - giúp qua hố 2
                    add(Box(2450f, floorY - 200f, 80f, 20f)) // Thanh nhảy - giữ nguyên
                    add(Box(2600f, floorY - 230f, 80f, 20f)) // Thanh nhảy - giữ nguyên
                    add(Box(2750f, floorY - 260f, 80f, 20f)) // Thanh nhảy - giữ nguyên
                    add(Box(3000f, floorY - 180f, 120f, 22f)) // Thanh nhảy mới
                    add(Box(3200f, floorY - 220f, 100f, 22f)) // Thanh nhảy mới
                    add(Box(3400f, floorY - 160f, 140f, 22f)) // Thanh nhảy mới
                }
            }
        }

        // Checkpoint/đích (đặt ở cuối sàn mở rộng, xa hơn)
        val goal = remember(level, floorY) { 
            when (level) {
                Level.EASY -> Box(2100f, floorY - 64f, 40f, 64f)      // Xa hơn trên sàn cuối mở rộng
                Level.NORMAL -> Box(2500f, floorY - 64f, 40f, 64f)    // Xa hơn trên sàn cuối mở rộng
                Level.HARD -> Box(3700f, floorY - 48f, 40f, 48f)      // Xa hơn trên sàn cuối mở rộng
            }
        }

        // Game loop - continuous animation
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { t ->
                    if (last == 0L) { last = t; return@withFrameNanos }
                    val dt = min((t - last) / 1_000_000_000f, 1f / 30f); last = t
                    if (!hasWon && !isDead) elapsed += dt
                    // Optimized: Only update gameFrame when needed for debugging
                    if (isDead || hasWon) gameFrame++

                    // Background auto-scroll - faster speed
                    bgScrollOffset += 80f * dt // 80 pixels per second (faster)
                    
                    // Start background music when game starts
                    if (!musicStarted && !isDead && !hasWon) {
                        musicStarted = true
                        startBackgroundMusic()
                    }

                    // Player movement and actions
                    vx = when {
                        hasWon || isDead -> 0f
                        leftPressed && !rightPressed -> { facingRight = false; -MOVE_SPEED }
                        rightPressed && !leftPressed -> { facingRight = true; MOVE_SPEED }
                        else -> 0f
                    }
                    
                    if (!hasWon && !isDead && jumpRequest && onGround) { vy = JUMP_VELOCITY; onGround = false }
                    jumpRequest = false
                    
                    // Shooting
                    if (!hasWon && !isDead && shootRequest) {
                        val bulletVx = if (facingRight) BULLET_SPEED else -BULLET_SPEED
                        val bulletX = px + if (facingRight) PLAYER_W else 0f
                        val bulletY = py + PLAYER_H / 2f
                        bullets = bullets + Bullet(bulletX, bulletY, bulletVx)
                    }
                    shootRequest = false
                    if (!hasWon) vy = min(vy + GRAVITY * dt, MAX_DY)

                    var newPx = px + vx * dt
                    var collidedX = false
                    var hitWallThisFrame = false
                    var fixX = px
                    if (!hasWon && abs(vx) > 0.01f) { // Only check collision if actually moving
                        val boundsX = Box(newPx, py, PLAYER_W, PLAYER_H)
                        for (p in platforms) if (boundsX.intersects(p)) {
                            collidedX = true
                            fixX = if (vx > 0f) p.x - PLAYER_W - EPS else p.x + p.w + EPS
                            
                            // Check if this is a wall (high and narrow)
                            if (p.h > 100f && p.w <= 50f) {
                                hitWallThisFrame = true
                            }
                            break
                        }
                    }
                    px = if (collidedX) fixX else newPx
                    if (collidedX) vx = 0f
                    
                    // Handle continuous wall hit sound
                    if (hitWallThisFrame) {
                        if (!isHittingWall) {
                            // First time hitting wall
                            isHittingWall = true
                            lastWallHitTime = elapsed
                            playWallHitSound()
                        } else {
                            // Continue hitting wall - play sound every 0.3 seconds
                            if (elapsed - lastWallHitTime >= 0.3f) {
                                lastWallHitTime = elapsed
                                playWallHitSound()
                            }
                        }
                    } else {
                        // Not hitting wall anymore
                        isHittingWall = false
                    }

                    var newPy = py + vy * dt
                    var collidedY = false
                    var groundedNow = false
                    var fixY = py
                    var bestPen = Float.MAX_VALUE
                    if (!hasWon && abs(vy) > 0.01f) { // Only check collision if actually moving vertically
                        val boundsY = Box(px, newPy, PLAYER_W, PLAYER_H)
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

                    // Camera limits based on extended level walls
                    val maxCamX = when (level) {
                        Level.EASY -> 2200f - 640f    // Tường phải mở rộng - screen width
                        Level.NORMAL -> 2600f - 640f  // Tường phải mở rộng - screen width
                        Level.HARD -> 3800f - 640f    // Tường phải mở rộng - screen width
                    }
                    val targetCam = max(0f, min(px - 320f, maxCamX))
                    camX += (targetCam - camX) * min(1f, dt * 6f)

                    // Update monsters - always move regardless of user input
                    monsters.forEach { monster ->
                        if (!hasWon && monster.alive) {
                            monster.update(dt, platforms, floorY)
                        }
                    }

                    // Update bullets (optimized)
                    if (bullets.isNotEmpty()) {
                        bullets.forEach { bullet ->
                            if (bullet.active) {
                                bullet.update(dt)
                                
                                // Check bullet collision with walls/platforms
                                val bulletBox = bullet.getBox()
                                for (platform in platforms) {
                                    if (bulletBox.intersects(platform)) {
                                        // Check if it's a wall collision (not floor collision)
                                        val isWallCollision = platform.h > 100f && platform.w <= 50f
                                        if (isWallCollision) {
                                            bullet.active = false
                                            break
                                        }
                                    }
                                }
                                
                                // Remove bullets that go off screen
                                if (bullet.x < -100f || bullet.x > 3000f) {
                                    bullet.active = false
                                }
                            }
                        }
                        
                        // Bullet vs Monster collision and cleanup in single pass
                        if (!hasWon && !isDead) {
                            val aliveMonstersList = monsters.filter { it.alive }
                            for (bullet in bullets.filter { it.active }) {
                                for (monster in aliveMonstersList) {
                                    if (bullet.getBox().intersects(monster.getBox())) {
                                        bullet.active = false
                                        monster.alive = false
                                        break
                                    }
                                }
                            }
                        }
                        
                        // Filter bullets (screen bounds + active check)
                        bullets = bullets.filter { bullet ->
                            bullet.active && bullet.x > camX - 100f && bullet.x < camX + 1000f
                        }
                    }

                    // Player vs Monster collision (death)
                    if (!hasWon && !isDead) {
                        val playerBox = Box(px, py, PLAYER_W, PLAYER_H)
                        for (monster in monsters) {
                            if (monster.alive && playerBox.intersects(monster.getBox())) {
                                isDead = true
                                break
                            }
                        }
                    }

                    // Check if player fell into pit (below floor level)
                    if (!hasWon && !isDead && py + PLAYER_H > floorY + 100f) {
                        isDead = true
                    }

                    if (!hasWon && !isDead && Box(px, py, PLAYER_W, PLAYER_H).intersects(goal)) {
                        hasWon = true
                        stopBackgroundMusic() // Stop music when winning
                    }
                    
                    // Stop music when dead
                    if (isDead && musicStarted) {
                        stopBackgroundMusic()
                        musicStarted = false
                    }
                }
            }
        }

        // Render
        Canvas(Modifier.fillMaxSize()) {
            // Background is now handled by AsyncImage (GIF)

            val grass = Color(0xFF22C55E); val darkGrass = Color(0xFF166534)
            val wallColor = Color(0xFF64748B); val wallDark = Color(0xFF334155)
            
            platforms.forEach { p ->
                val left = p.x - camX
                if (left + p.w < 0f || left > size.width) return@forEach
                
                // Kiểm tra xem có phải là tường không (tường có chiều cao lớn hơn 100f)
                if (p.h > 100f && p.w <= 50f) {
                    // Vẽ tường
                    drawRect(wallColor, topLeft = Offset(left, p.y), size = Size(p.w, p.h))
                    drawRect(wallDark, topLeft = Offset(left, p.y), size = Size(6f, p.h))
                    drawRect(wallDark, topLeft = Offset(left + p.w - 6f, p.y), size = Size(6f, p.h))
                } else {
                    // Vẽ platform thường
                drawRect(grass, topLeft = Offset(left, p.y), size = Size(p.w, p.h))
                drawRect(darkGrass, topLeft = Offset(left, p.y), size = Size(p.w, 6f))
                }
            }

            // Draw death pits (hố tử thần)
            val pitColor = Color(0xFF1A1A1A) // Màu đen đậm cho hố
            val pitEdgeColor = Color(0xFF8B0000) // Viền đỏ đậm
            val pitDepth = 200f
            
            // Tìm các khoảng trống giữa platforms để vẽ hố
            val floorPlatforms = platforms.filter { it.y >= floorY - 10f && it.h < 100f } // Chỉ lấy sàn, không lấy tường
            val sortedPlatforms = floorPlatforms.sortedBy { it.x }
            
            for (i in 0 until sortedPlatforms.size - 1) {
                val currentPlatform = sortedPlatforms[i]
                val nextPlatform = sortedPlatforms[i + 1]
                val gapStart = currentPlatform.x + currentPlatform.w
                val gapEnd = nextPlatform.x
                val gapWidth = gapEnd - gapStart
                
                if (gapWidth > 50f) { // Chỉ vẽ hố nếu khoảng trống đủ lớn
                    val pitLeft = gapStart - camX
                    if (pitLeft + gapWidth >= 0f && pitLeft <= size.width) {
                        // Vẽ hố
                        drawRect(pitColor, topLeft = Offset(pitLeft, floorY), size = Size(gapWidth, pitDepth))
                        // Vẽ viền hố
                        drawRect(pitEdgeColor, topLeft = Offset(pitLeft, floorY), size = Size(gapWidth, 4f))
                    }
                }
            }

            val goalLeft = goal.x - camX
            if (goalLeft + goal.w >= 0f && goalLeft <= size.width) {
                drawRect(Color(0xFFFFD700), topLeft = Offset(goalLeft, goal.y), size = Size(goal.w, goal.h))
                drawRect(Color(0xFFFF6B6B), topLeft = Offset(goalLeft + goal.w, goal.y), size = Size(24f, 14f))
            }

            // Draw monsters (optimized with pre-filtering)
            val visibleMonsters = monsters.filter { monster ->
                monster.alive && (monster.x - camX + MONSTER_W >= 0f) && (monster.x - camX <= size.width)
            }
            visibleMonsters.forEach { monster ->
                val monsterLeft = monster.x - camX
                drawRect(
                    Color(0xFF8B0000), // Dark red for monsters
                    topLeft = Offset(monsterLeft, monster.y),
                    size = Size(MONSTER_W, MONSTER_H)
                )
                // Simple eyes
                drawRect(Color.White, topLeft = Offset(monsterLeft + 10f, monster.y + 10f), size = Size(8f, 8f))
                drawRect(Color.White, topLeft = Offset(monsterLeft + 32f, monster.y + 10f), size = Size(8f, 8f))
            }

            // Draw bullets (optimized with pre-filtering)
            val visibleBullets = bullets.filter { bullet ->
                bullet.active && (bullet.x - camX + BULLET_W >= 0f) && (bullet.x - camX <= size.width)
            }
            visibleBullets.forEach { bullet ->
                val bulletLeft = bullet.x - camX
                // Vẽ đạn với viền để rõ nét hơn
                drawRect(Color(0xFFFFD700), topLeft = Offset(bulletLeft, bullet.y), size = Size(BULLET_W, BULLET_H)) // Vàng sáng
                drawRect(Color(0xFFFFA500), topLeft = Offset(bulletLeft + 1f, bullet.y + 1f), size = Size(BULLET_W - 2f, BULLET_H - 2f)) // Cam trong
                drawRect(Color.White, topLeft = Offset(bulletLeft + 2f, bullet.y + 2f), size = Size(BULLET_W - 4f, BULLET_H - 4f)) // Trắng giữa
            }

            // Draw player
            val playerLeft = px - camX
            if (!isDead) {
            playerImg?.let { drawImageScaledCompat(it, playerLeft, py, PLAYER_W, PLAYER_H) }
                ?: run { drawRect(Color.Red, topLeft = Offset(playerLeft, py), size = Size(PLAYER_W, PLAYER_H)) }
            } else {
                // Dead player (gray)
                drawRect(Color.Gray, topLeft = Offset(playerLeft, py), size = Size(PLAYER_W, PLAYER_H))
            }

            drawRect(color = darkGrass, topLeft = Offset(0f, floorY + 80f),
                size = Size(size.width, max(0f, size.height - floorY - 80f)))
        }

        // ====== SOUND CONTROL ICONS ======
        // Sound Control Icons - Left Center (Góc giữa bên trái)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(
                modifier = Modifier.padding(start = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Background Music Toggle
                Button(
                    onClick = { toggleBackgroundMusic() },
                    modifier = Modifier
                        .size(60.dp, 40.dp)
                        .background(
                            if (musicMuted) Color.Red.copy(alpha = 0.8f) else Color.Green.copy(alpha = 0.8f),
                            CircleShape
                        ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent
                    )
                ) {
                    Text(
                        text = if (musicMuted) "🔇" else "🎵",
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
                
                // All Sounds Toggle
                Button(
                    onClick = { toggleAllSounds() },
                    modifier = Modifier
                        .size(60.dp, 40.dp)
                        .background(
                            if (allSoundsMuted) Color.Red.copy(alpha = 0.8f) else Color.Blue.copy(alpha = 0.8f),
                            CircleShape
                        ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent
                    )
                ) {
                    Text(
                        text = if (allSoundsMuted) "🔇" else "🔊",
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
            }
        }

        // ====== CONTROLS (nút ← → JUMP SHOOT) ======
        ControlsOverlay(
            onLeftChanged = { leftPressed = it },
            onRightChanged = { rightPressed = it },
            onJumpPressed = { 
                if (!hasWon && !isDead) {
                    jumpRequest = true
                    playJumpSound() // Play sound when jumping
                }
            },
            onShootPressed = { 
                if (!hasWon && !isDead) {
                    shootRequest = true
                    playShootSound() // Play sound when shooting
                }
            }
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

        if (isDead) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("💀 Game Over!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.Red)
                        Text("Bạn đã bị quái vật tiêu diệt!")
                        Text("Thời gian sống: ${formatTime(elapsed)}")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { resetGame(floorY) }) { Text("Chơi lại") }
                            OutlinedButton(onClick = onExitToMenu) { Text("Về Menu") }
                        }
                    }
                }
            }
        }

        if (DEBUG_OVERLAY) {
            // Optimized: Cache expensive operations and only update when game state changes
            val debugInfo = remember(monsters.size, bullets.size, level, isDead, hasWon) {
            val okPlayer = playerImg != null; val okBg = bgImg != null
                val aliveMonsters = monsters.count { it.alive }
                val activeBullets = bullets.count { it.active }
                "Level=$level | player=${if (okPlayer) "OK" else "missing"} | bg=${if (okBg) "OK" else "missing"}\n" +
                "Monsters: $aliveMonsters | Bullets: $activeBullets | Frame: $gameFrame"
            }
            Box(Modifier.fillMaxSize()) {
                Text(
                    text = debugInfo,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            }
        }
        } // Đóng Box wrapper cho toàn màn hình
    }
}

/* ================== CONTROLS ================== */
@Composable
private fun ControlsOverlay(
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
    onJumpPressed: () -> Unit,
    onShootPressed: () -> Unit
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
            Row {
            ControlButton("JUMP", onPress = { onJumpPressed() }, onRelease = { })
                Spacer(Modifier.width(8.dp))
                ControlButton("🔫", onPress = { onShootPressed() }, onRelease = { })
            }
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
