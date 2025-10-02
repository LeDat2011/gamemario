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
import kotlin.random.Random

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

// Turret Enemy config
private const val TURRET_W = 40f
private const val TURRET_H = 40f
private const val TURRET_BULLET_W = 32f  // Đạn to gấp đôi
private const val TURRET_BULLET_H = 32f  // Đạn to gấp đôi
private const val TURRET_BULLET_SPEED = 600f  // Bay nhanh gấp đôi
private const val TURRET_SHOOT_INTERVAL = 3.0f // Bắn chậm hơn - giảm tần suất xuống một nửa
private const val TURRET_BULLET_LIFETIME = 6f // Đạn tồn tại lâu hơn
private const val TURRET_BULLET_GRAVITY = 300f // Trọng lực cho đạn parabol
private const val TURRET_DETECTION_RANGE = 800f // Tầm phát hiện và bắn của turret

// Buff/Debuff config
private const val ITEM_SPAWN_INTERVAL = 3f  // Spawn item mỗi 3 giây
private const val ITEM_SIZE = 30f
private const val BUFF_DURATION = 10f       // Hiệu ứng kéo dài 10 giây
private const val SIZE_MULTIPLIER = 1.5f    // Hệ số tăng/giảm kích thước
private const val SPEED_MULTIPLIER = 1.3f   // Hệ số tăng/giảm tốc độ
private const val JUMP_MULTIPLIER = 1.4f    // Hệ số tăng sức nhảy

// Ammo system config
private const val AMMO_EASY = 5     // 5 viên đạn cho độ khó EASY
private const val AMMO_NORMAL = 10  // 10 viên đạn cho độ khó NORMAL  
private const val AMMO_HARD = 15    // 15 viên đạn cho độ khó HARD

// Lives system config
private const val MAX_LIVES = 3     // 3 trái tim cho mỗi màn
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

// Turret Bullet class - đạn bay parabol với tracking
private class TurretBullet(
    var x: Float,
    var y: Float,
    val turretId: Int, // ID của turret tạo ra đạn này
    var active: Boolean = true,
    var lifetime: Float = TURRET_BULLET_LIFETIME
) {
    private var vx: Float = 0f
    private var vy: Float = 0f
    private var hasInitialVelocity = false
    
    fun initializeVelocity(targetX: Float, targetY: Float) {
        if (hasInitialVelocity) return
        
        // Tính toán vận tốc ban đầu cho đường parabol
        val dx = targetX - x
        val dy = targetY - y
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
        
        // Tính góc bắn để đạn bay parabol
        val angle = kotlin.math.atan2(dy, dx) + kotlin.math.PI / 6 // Góc 30 độ lên trên
        
        // Vận tốc ban đầu
        val speed = TURRET_BULLET_SPEED
        vx = (kotlin.math.cos(angle) * speed).toFloat()
        vy = (kotlin.math.sin(angle) * speed).toFloat()
        hasInitialVelocity = true
    }
    
    fun update(dt: Float, playerX: Float, playerY: Float) {
        if (!active) return
        
        lifetime -= dt
        if (lifetime <= 0f) {
            active = false
            return
        }
        
        // Nếu chưa có vận tốc ban đầu, khởi tạo
        if (!hasInitialVelocity) {
            initializeVelocity(playerX, playerY)
        }
        
        // Tracking nhẹ nhàng - điều chỉnh hướng bay theo nhân vật
        val dx = playerX - x
        val dy = playerY - y
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
        
        if (distance > 0f) {
            // Tính toán hướng mới
            val targetVx = (dx / distance) * TURRET_BULLET_SPEED * 0.3f // 30% tracking
            val targetVy = (dy / distance) * TURRET_BULLET_SPEED * 0.3f
            
            // Điều chỉnh vận tốc từ từ
            vx += (targetVx - vx) * dt * 2f
            vy += (targetVy - vy) * dt * 2f
        }
        
        // Cập nhật vị trí
        x += vx * dt
        y += vy * dt
        
        // Áp dụng trọng lực nhẹ
        vy += TURRET_BULLET_GRAVITY * dt * 0.5f
    }
    
    fun getBox() = Box(x - TURRET_BULLET_W/2f, y - TURRET_BULLET_H/2f, TURRET_BULLET_W, TURRET_BULLET_H)
}

// Turret Enemy class - quái bắn đạn đứng yên, có thể bị tiêu diệt
private class TurretEnemy(
    var x: Float,
    var y: Float,
    val id: Int, // ID duy nhất cho mỗi turret
    var alive: Boolean = true,
    var lastShootTime: Float = 0f
) {
    fun update(dt: Float, playerX: Float, playerY: Float, turretBullets: MutableList<TurretBullet>) {
        if (!alive) return
        
        lastShootTime += dt
        
        // Tính khoảng cách đến nhân vật
        val turretCenterX = x + TURRET_W / 2f
        val turretCenterY = y + TURRET_H / 2f
        val playerCenterX = playerX + PLAYER_W / 2f
        val playerCenterY = playerY + PLAYER_H / 2f
        
        val distance = kotlin.math.sqrt(
            (playerCenterX - turretCenterX) * (playerCenterX - turretCenterX) + 
            (playerCenterY - turretCenterY) * (playerCenterY - turretCenterY)
        )
        
        // Chỉ bắn khi nhân vật ở trong tầm và đã đủ thời gian
        if (distance <= TURRET_DETECTION_RANGE && lastShootTime >= TURRET_SHOOT_INTERVAL) {
            lastShootTime = 0f
            
            // Tạo đạn bay parabol với tracking
            turretBullets.add(TurretBullet(turretCenterX, turretCenterY, id))
        }
    }
    
    fun getBox() = Box(x, y, TURRET_W, TURRET_H)
}

// Buff/Debuff Item class
private enum class ItemType {
    SIZE_UP,      // Tăng kích thước nhân vật
    SIZE_DOWN,    // Giảm kích thước nhân vật  
    JUMP_BOOST,   // Tăng sức nhảy
    SPEED_BOOST,  // Tăng tốc độ di chuyển
    SPEED_DEBUFF, // Giảm tốc độ di chuyển
    AMMO_BOOST,   // Tăng 5 đạn
    HEART         // Hồi phục 1 trái tim
}

private data class GameItem(
    var x: Float,
    var y: Float,
    val type: ItemType,
    var active: Boolean = true,
    var spawnTime: Float = 0f,
    var animationTime: Float = 0f
) {
    fun update(dt: Float) {
        if (!active) return
        spawnTime += dt
        animationTime += dt
        
        // Items cố định không tự biến mất, chỉ biến mất khi player ăn
    }
    
    fun getBox() = Box(x - 15f, y - 15f, 30f, 30f)
    
    fun getColor(): Color {
        return when (type) {
            ItemType.SIZE_UP -> Color(0xFF4CAF50)      // Xanh lá - buff tăng kích thước
            ItemType.SIZE_DOWN -> Color(0xFFF44336)    // Đỏ - debuff giảm kích thước
            ItemType.JUMP_BOOST -> Color(0xFF2196F3)   // Xanh dương - buff tăng nhảy
            ItemType.SPEED_BOOST -> Color(0xFF4CAF50)  // Xanh lá - buff tăng tốc độ
            ItemType.SPEED_DEBUFF -> Color(0xFFFFEB3B) // Vàng - debuff giảm tốc độ
            ItemType.AMMO_BOOST -> Color(0xFFFF9800)   // Cam - buff tăng đạn
            ItemType.HEART -> Color(0xFFE91E63)        // Hồng - hồi phục trái tim
        }
    }
    
    fun getIcon(): String {
        return when (type) {
            ItemType.SIZE_UP -> "📈"
            ItemType.SIZE_DOWN -> "📉" 
            ItemType.JUMP_BOOST -> "⬆️"
            ItemType.SPEED_BOOST -> "⚡"
            ItemType.SPEED_DEBUFF -> "🐌"
            ItemType.AMMO_BOOST -> "🔫"
            ItemType.HEART -> "❤️"
        }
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
    var shootRequest by remember { mutableStateOf(false) }
    var facingRight by remember { mutableStateOf(true) }
    var elapsed by remember(level) { mutableStateOf(0f) }
    var hasWon by remember(level) { mutableStateOf(false) }
    var isDead by remember(level) { mutableStateOf(false) }
    
    // Game objects
    var monsters by remember(level) { mutableStateOf(listOf<Monster>()) }
    var bullets by remember(level) { mutableStateOf(listOf<Bullet>()) }
    var turretEnemies by remember(level) { mutableStateOf(listOf<TurretEnemy>()) }
    var turretBullets by remember(level) { mutableStateOf(listOf<TurretBullet>()) }
    var gameItems by remember(level) { mutableStateOf(listOf<GameItem>()) }
    var gameFrame by remember { mutableStateOf(0L) }
    var bgScrollOffset by remember { mutableFloatStateOf(0f) }
    var isHittingWall by remember { mutableStateOf(false) }
    var lastWallHitTime by remember { mutableFloatStateOf(0f) }
    var musicStarted by remember { mutableStateOf(false) }
    var musicMuted by remember { mutableStateOf(false) }
    var allSoundsMuted by remember { mutableStateOf(false) }
    var gameOverSoundPlayed by remember { mutableStateOf(false) }
    
    // Buff/Debuff states
    var playerSizeMultiplier by remember { mutableFloatStateOf(1f) }
    var playerSpeedMultiplier by remember { mutableFloatStateOf(1f) }
    var playerJumpMultiplier by remember { mutableFloatStateOf(1f) }
    var lastItemSpawnTime by remember { mutableFloatStateOf(0f) }
    var activeBuffs by remember { mutableStateOf(mapOf<ItemType, Float>()) }
    
    // Ammo system
    var currentAmmo by remember(level) { mutableStateOf(0) }
    var maxAmmo by remember(level) { mutableStateOf(0) }
    
    // Lives system
    var currentLives by remember(level) { mutableStateOf(MAX_LIVES) }
    var isInvulnerable by remember { mutableStateOf(false) }
    var invulnerabilityTime by remember { mutableFloatStateOf(0f) }

    // Hàm tạo items cố định cho từng level
    fun createFixedItems(floorY: Float) {
        val items = when (level) {
            Level.EASY -> listOf(
                GameItem(200f, floorY - 80f, ItemType.SIZE_UP),
                GameItem(400f, floorY - 120f, ItemType.JUMP_BOOST),
                GameItem(900f, floorY - 100f, ItemType.SPEED_BOOST),
                GameItem(1300f, floorY - 140f, ItemType.SIZE_DOWN),
                GameItem(1700f, floorY - 90f, ItemType.SPEED_DEBUFF),
                // Ammo boost trên thanh nhảy
                GameItem(360f + 100f, floorY - 120f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy đầu
                GameItem(720f + 100f, floorY - 180f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy giữa
                // Heart items trên thanh nhảy
                GameItem(360f + 50f, floorY - 120f - 30f, ItemType.HEART), // Trái tim trên thanh nhảy đầu
                GameItem(720f + 50f, floorY - 180f - 30f, ItemType.HEART)  // Trái tim trên thanh nhảy giữa
            )
            Level.NORMAL -> listOf(
                GameItem(300f, floorY - 100f, ItemType.SIZE_UP),
                GameItem(600f, floorY - 180f, ItemType.JUMP_BOOST),
                GameItem(950f, floorY - 120f, ItemType.SPEED_BOOST),
                GameItem(1400f, floorY - 160f, ItemType.SIZE_DOWN),
                GameItem(1800f, floorY - 200f, ItemType.SPEED_DEBUFF),
                GameItem(2200f, floorY - 110f, ItemType.JUMP_BOOST),
                // Ammo boost trên thanh nhảy
                GameItem(360f + 70f, floorY - 140f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy đầu
                GameItem(620f + 70f, floorY - 240f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy cao
                // Heart items trên thanh nhảy
                GameItem(360f + 35f, floorY - 140f - 30f, ItemType.HEART), // Trái tim trên thanh nhảy đầu
                GameItem(620f + 35f, floorY - 240f - 30f, ItemType.HEART)  // Trái tim trên thanh nhảy cao
            )
            Level.HARD -> listOf(
                GameItem(500f, floorY - 120f, ItemType.SIZE_UP),
                GameItem(800f, floorY - 200f, ItemType.JUMP_BOOST),
                GameItem(1200f, floorY - 150f, ItemType.SPEED_BOOST),
                GameItem(1600f, floorY - 220f, ItemType.SIZE_DOWN),
                GameItem(2000f, floorY - 180f, ItemType.SPEED_DEBUFF),
                GameItem(2500f, floorY - 130f, ItemType.JUMP_BOOST),
                GameItem(3000f, floorY - 160f, ItemType.SIZE_UP),
                GameItem(3400f, floorY - 140f, ItemType.SPEED_BOOST),
                // Ammo boost trên thanh nhảy
                GameItem(420f + 55f, floorY - 180f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy đầu
                GameItem(1000f + 45f, floorY - 320f - 30f, ItemType.AMMO_BOOST), // Thanh nhảy cao nhất
                // Heart items trên thanh nhảy
                GameItem(420f + 27f, floorY - 180f - 30f, ItemType.HEART), // Trái tim trên thanh nhảy đầu
                GameItem(1000f + 22f, floorY - 320f - 30f, ItemType.HEART)  // Trái tim trên thanh nhảy cao nhất
            )
        }
        gameItems = items
    }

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
        gameOverSoundPlayed = false
        bullets = emptyList()
        turretBullets = emptyList()
        gameItems = emptyList()
        
        // Reset buff/debuff states
        playerSizeMultiplier = 1f
        playerSpeedMultiplier = 1f
        playerJumpMultiplier = 1f
        lastItemSpawnTime = 0f
        activeBuffs = emptyMap()
        
        // Initialize ammo based on difficulty
        maxAmmo = when (level) {
            Level.EASY -> AMMO_EASY
            Level.NORMAL -> AMMO_NORMAL
            Level.HARD -> AMMO_HARD
        }
        currentAmmo = maxAmmo
        
        // Initialize lives
        currentLives = MAX_LIVES
        isInvulnerable = false
        invulnerabilityTime = 0f
        
        // Create fixed items for this level
        createFixedItems(floorY)
        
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
        
        // Initialize turret enemies
        turretEnemies = when (level) {
            Level.EASY -> listOf(
                TurretEnemy(800f, floorY - TURRET_H, id = 1) // Một turret ở giữa
            )
            Level.NORMAL -> listOf(
                TurretEnemy(700f, floorY - TURRET_H, id = 1),
                TurretEnemy(1500f, floorY - TURRET_H, id = 2)
            )
            Level.HARD -> listOf(
                TurretEnemy(900f, floorY - TURRET_H, id = 1),
                TurretEnemy(1700f, floorY - TURRET_H, id = 2),
                TurretEnemy(2800f, floorY - TURRET_H, id = 3)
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
        
        val gameOverSound = remember {
            MediaPlayer().apply {
                try {
                    val afd = context.assets.openFd("game_over_soundtrack.mp3")
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    prepare()
                    setVolume(0.5f, 0.5f) // Âm lượng vừa phải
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
                    gameOverSound.release()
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
        
        // Function to play game over sound
        fun playGameOverSound() {
            if (allSoundsMuted) return
            try {
                if (gameOverSound.isPlaying) {
                    gameOverSound.seekTo(0) // Reset to beginning if already playing
                } else {
                    gameOverSound.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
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
                    
                    // Update game items (không spawn mới, chỉ update existing)
                    gameItems.forEach { item ->
                        item.update(dt)
                    }
                    gameItems = gameItems.filter { it.active }
                    
                    // Update active buffs (giảm thời gian)
                    activeBuffs = activeBuffs.mapValues { (_, timeLeft) -> timeLeft - dt }
                        .filter { (_, timeLeft) -> timeLeft > 0f }
                    
                    // Reset multipliers nếu buff hết hạn
                    if (activeBuffs.isEmpty()) {
                        playerSizeMultiplier = 1f
                        playerSpeedMultiplier = 1f
                        playerJumpMultiplier = 1f
                    }
                    
                    // Update invulnerability
                    if (isInvulnerable) {
                        invulnerabilityTime -= dt
                        if (invulnerabilityTime <= 0f) {
                            isInvulnerable = false
                        }
                    }
                    
                    // Start background music when game starts
                    if (!musicStarted && !isDead && !hasWon) {
                        musicStarted = true
                        startBackgroundMusic()
                    }

                    // Player movement and actions (với speed multiplier)
                    val currentMoveSpeed = MOVE_SPEED * playerSpeedMultiplier
                    vx = when {
                        hasWon || isDead -> 0f
                        leftPressed && !rightPressed -> { facingRight = false; -currentMoveSpeed }
                        rightPressed && !leftPressed -> { facingRight = true; currentMoveSpeed }
                        else -> 0f
                    }
                    
                    if (!hasWon && !isDead && jumpRequest && onGround) { 
                        vy = JUMP_VELOCITY * playerJumpMultiplier; onGround = false 
                    }
                    jumpRequest = false
                    
                    // Shooting
                    if (!hasWon && !isDead && shootRequest && currentAmmo > 0) {
                        val bulletVx = if (facingRight) BULLET_SPEED else -BULLET_SPEED
                        val bulletX = px + if (facingRight) PLAYER_W else 0f
                        val bulletY = py + PLAYER_H / 2f
                        bullets = bullets + Bullet(bulletX, bulletY, bulletVx)
                        currentAmmo-- // Giảm số đạn
                    }
                    shootRequest = false
                    if (!hasWon) vy = min(vy + GRAVITY * dt, MAX_DY)

                    var newPx = px + vx * dt
                    var collidedX = false
                    var hitWallThisFrame = false
                    var fixX = px
                    if (!hasWon && abs(vx) > 0.01f) { // Only check collision if actually moving
                        val boundsX = Box(newPx, py, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier)
                        for (p in platforms) if (boundsX.intersects(p)) {
                            collidedX = true
                            fixX = if (vx > 0f) p.x - PLAYER_W * playerSizeMultiplier - EPS else p.x + p.w + EPS
                            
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
                        val boundsY = Box(px, newPy, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier)
                        for (p in platforms) if (boundsY.intersects(p)) {
                            collidedY = true
                            if (vy > 0f) {
                                val pen = abs((newPy + PLAYER_H * playerSizeMultiplier) - p.y)
                                if (pen < bestPen) { bestPen = pen; fixY = p.y - PLAYER_H * playerSizeMultiplier - EPS; groundedNow = true }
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
                    
                    // Update turret enemies - bắn đạn tracking player
                    val mutableTurretBullets = turretBullets.toMutableList()
                    turretEnemies.forEach { turret ->
                        if (!hasWon && turret.alive) {
                            turret.update(dt, px, py, mutableTurretBullets)
                        }
                    }
                    turretBullets = mutableTurretBullets
                    
                    
                    // Update turret bullets với tracking nhân vật
                    turretBullets.forEach { bullet ->
                        if (bullet.active) {
                            bullet.update(dt, px + PLAYER_W/2f, py + PLAYER_H/2f)
                        }
                    }
                    turretBullets = turretBullets.filter { it.active }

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
                        
                        // Bullet vs Turret Enemy collision
                        if (!hasWon && !isDead) {
                            val aliveTurretsList = turretEnemies.filter { it.alive }
                            for (bullet in bullets.filter { it.active }) {
                                for (turret in aliveTurretsList) {
                                    if (bullet.getBox().intersects(turret.getBox())) {
                                        bullet.active = false
                                        turret.alive = false
                                        // Xóa tất cả đạn của turret này
                                        turretBullets = turretBullets.filter { it.turretId != turret.id }
                                        break
                                    }
                                }
                            }
                        }
                        
                        // Bullet vs Turret Bullet collision (đạn nhân vật bắn phá đạn quái)
                        if (!hasWon && !isDead) {
                            val activePlayerBullets = bullets.filter { it.active }
                            val activeTurretBullets = turretBullets.filter { it.active }
                            
                            for (playerBullet in activePlayerBullets) {
                                for (turretBullet in activeTurretBullets) {
                                    if (playerBullet.getBox().intersects(turretBullet.getBox())) {
                                        // Cả hai đạn đều bị tiêu diệt
                                        playerBullet.active = false
                                        turretBullet.active = false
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

                    // Player vs Monster collision (lose life)
                    if (!hasWon && !isDead && !isInvulnerable) {
                        val playerBox = Box(px, py, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier)
                        for (monster in monsters) {
                            if (monster.alive && playerBox.intersects(monster.getBox())) {
                                currentLives--
                                if (currentLives <= 0) {
                                    isDead = true
                                } else {
                                    // Bật invulnerability trong 2 giây
                                    isInvulnerable = true
                                    invulnerabilityTime = 2f
                                }
                                break
                            }
                        }
                    }
                    
                    // Player vs Turret Bullet collision (lose life)
                    if (!hasWon && !isDead && !isInvulnerable) {
                        val playerBox = Box(px, py, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier)
                        for (bullet in turretBullets) {
                            if (bullet.active && playerBox.intersects(bullet.getBox())) {
                                currentLives--
                                bullet.active = false // Xóa đạn sau khi hit
                                if (currentLives <= 0) {
                                    isDead = true
                                } else {
                                    // Bật invulnerability trong 2 giây
                                    isInvulnerable = true
                                    invulnerabilityTime = 2f
                                }
                                break
                            }
                        }
                    }
                    
                    // Player vs Items collision (buff/debuff)
                    if (!hasWon && !isDead) {
                        val playerBox = Box(px, py, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier)
                        for (item in gameItems) {
                            if (item.active && playerBox.intersects(item.getBox())) {
                                item.active = false // Thu thập item
                                
                                // Áp dụng hiệu ứng
                                when (item.type) {
                                    ItemType.SIZE_UP -> {
                                        // Điều chỉnh vị trí Y khi to ra để không che nền
                                        val oldBottom = py + PLAYER_H * playerSizeMultiplier
                                        playerSizeMultiplier = SIZE_MULTIPLIER
                                        val newBottom = py + PLAYER_H * playerSizeMultiplier
                                        py -= (newBottom - oldBottom) // Điều chỉnh để giữ vị trí chân
                                        activeBuffs = activeBuffs + (item.type to BUFF_DURATION)
                                    }
                                    ItemType.SIZE_DOWN -> {
                                        // Điều chỉnh vị trí Y khi nhỏ lại để chạm nền đúng cách
                                        val oldBottom = py + PLAYER_H * playerSizeMultiplier
                                        playerSizeMultiplier = 1f / SIZE_MULTIPLIER
                                        val newBottom = py + PLAYER_H * playerSizeMultiplier
                                        py += (oldBottom - newBottom) // Điều chỉnh để giữ vị trí chân
                                        activeBuffs = activeBuffs + (item.type to BUFF_DURATION)
                                    }
                                    ItemType.JUMP_BOOST -> {
                                        playerJumpMultiplier = JUMP_MULTIPLIER
                                        activeBuffs = activeBuffs + (item.type to BUFF_DURATION)
                                    }
                                    ItemType.SPEED_BOOST -> {
                                        playerSpeedMultiplier = SPEED_MULTIPLIER
                                        activeBuffs = activeBuffs + (item.type to BUFF_DURATION)
                                    }
                                    ItemType.SPEED_DEBUFF -> {
                                        playerSpeedMultiplier = 1f / SPEED_MULTIPLIER
                                        activeBuffs = activeBuffs + (item.type to BUFF_DURATION)
                                    }
                                    ItemType.AMMO_BOOST -> {
                                        // Tăng 5 đạn
                                        currentAmmo = minOf(currentAmmo + 5, maxAmmo + 10) // Tối đa maxAmmo + 10
                                    }
                                    ItemType.HEART -> {
                                        // Hồi phục 1 trái tim (tối đa MAX_LIVES)
                                        currentLives = minOf(currentLives + 1, MAX_LIVES)
                                    }
                                }
                            }
                        }
                    }

                    // Check if player fell into pit (below floor level)
                    if (!hasWon && !isDead && py + PLAYER_H * playerSizeMultiplier > floorY + 100f) {
                        isDead = true
                    }

                    if (!hasWon && !isDead && Box(px, py, PLAYER_W * playerSizeMultiplier, PLAYER_H * playerSizeMultiplier).intersects(goal)) {
                        hasWon = true
                        stopBackgroundMusic() // Stop music when winning
                    }
                    
                    // Stop music and play game over sound when dead
                    if (isDead && musicStarted && !gameOverSoundPlayed) {
                        stopBackgroundMusic()
                        musicStarted = false
                        playGameOverSound() // Phát âm thanh game over
                        gameOverSoundPlayed = true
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
            
            // Draw turret enemies
            val visibleTurrets = turretEnemies.filter { turret ->
                turret.alive && (turret.x - camX + TURRET_W >= 0f) && (turret.x - camX <= size.width)
            }
            visibleTurrets.forEach { turret ->
                val turretLeft = turret.x - camX
                // Vẽ turret với màu xám đậm
                drawRect(
                    Color(0xFF2C2C2C), // Xám đậm
                    topLeft = Offset(turretLeft, turret.y),
                    size = Size(TURRET_W, TURRET_H)
                )
                // Vẽ viền
                drawRect(
                    Color(0xFF1A1A1A),
                    topLeft = Offset(turretLeft, turret.y),
                    size = Size(TURRET_W, 4f)
                )
                drawRect(
                    Color(0xFF1A1A1A),
                    topLeft = Offset(turretLeft, turret.y),
                    size = Size(4f, TURRET_H)
                )
                // Vẽ "mắt" đỏ
                drawRect(Color(0xFFCC0000), topLeft = Offset(turretLeft + 8f, turret.y + 8f), size = Size(6f, 6f))
                drawRect(Color(0xFFCC0000), topLeft = Offset(turretLeft + 26f, turret.y + 8f), size = Size(6f, 6f))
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
            
            // Draw turret bullets (đạn đỏ bay parabol - to hơn)
            val visibleTurretBullets = turretBullets.filter { bullet ->
                bullet.active && (bullet.x - camX + TURRET_BULLET_W >= 0f) && (bullet.x - camX <= size.width)
            }
            visibleTurretBullets.forEach { bullet ->
                val bulletLeft = bullet.x - camX - TURRET_BULLET_W/2f
                val bulletTop = bullet.y - TURRET_BULLET_H/2f
                
                // Vẽ đạn turret màu đỏ với hiệu ứng sáng (to hơn)
                drawRect(
                    Color(0xFFFF0000), // Đỏ sáng
                    topLeft = Offset(bulletLeft, bulletTop),
                    size = Size(TURRET_BULLET_W, TURRET_BULLET_H)
                )
                // Vẽ viền trắng để nổi bật (dày hơn cho đạn to)
                drawRect(
                    Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(bulletLeft - 2f, bulletTop - 2f),
                    size = Size(TURRET_BULLET_W + 4f, TURRET_BULLET_H + 4f)
                )
                // Vẽ core đỏ đậm
                drawRect(
                    Color(0xFFCC0000),
                    topLeft = Offset(bulletLeft + 2f, bulletTop + 2f),
                    size = Size(TURRET_BULLET_W - 4f, TURRET_BULLET_H - 4f)
                )
                // Vẽ điểm sáng ở giữa
                drawRect(
                    Color.White,
                    topLeft = Offset(bulletLeft + TURRET_BULLET_W/2f - 2f, bulletTop + TURRET_BULLET_H/2f - 2f),
                    size = Size(4f, 4f)
                )
            }

            // Draw game items (buff/debuff)
            val visibleItems = gameItems.filter { item ->
                item.active && (item.x - camX + ITEM_SIZE >= 0f) && (item.x - camX <= size.width)
            }
            visibleItems.forEach { item ->
                val itemLeft = item.x - camX
                val itemTop = item.y
                
                // Animation: nhấp nháy và di chuyển lên xuống nhẹ
                val pulseAlpha = (kotlin.math.sin(item.animationTime * 8f) * 0.3f + 0.7f).coerceIn(0.3f, 1f)
                val bounceY = kotlin.math.sin(item.animationTime * 4f) * 3f
                
                // Vẽ item với hiệu ứng
                val itemColor = item.getColor().copy(alpha = pulseAlpha)
                val finalY = itemTop + bounceY
                
                // Vẽ viền sáng
                drawRect(
                    Color.White.copy(alpha = pulseAlpha * 0.8f),
                    topLeft = Offset(itemLeft - 18f, finalY - 18f),
                    size = Size(ITEM_SIZE + 6f, ITEM_SIZE + 6f)
                )
                
                // Vẽ item chính
                drawRect(
                    itemColor,
                    topLeft = Offset(itemLeft - 15f, finalY - 15f),
                    size = Size(ITEM_SIZE, ITEM_SIZE)
                )
                
                // Vẽ icon (text) - đơn giản là màu trắng
                drawRect(
                    Color.White.copy(alpha = pulseAlpha),
                    topLeft = Offset(itemLeft - 8f, finalY - 8f),
                    size = Size(16f, 16f)
                )
            }

            // Draw player (với size multiplier)
            val playerLeft = px - camX
            val playerWidth = PLAYER_W * playerSizeMultiplier
            val playerHeight = PLAYER_H * playerSizeMultiplier
            
            if (!isDead) {
                // Hiệu ứng nhấp nháy khi bất tử
                val shouldShow = !isInvulnerable || (invulnerabilityTime * 10f).toInt() % 2 == 0
                
                if (shouldShow) {
                    // Hiệu ứng màu sắc khi có buff/debuff
                    val playerColor = when {
                        activeBuffs.containsKey(ItemType.SIZE_UP) -> Color(0xFF4CAF50).copy(alpha = 0.8f) // Xanh lá khi to ra
                        activeBuffs.containsKey(ItemType.SIZE_DOWN) -> Color(0xFFF44336).copy(alpha = 0.8f) // Đỏ khi nhỏ lại
                        activeBuffs.containsKey(ItemType.JUMP_BOOST) -> Color(0xFF2196F3).copy(alpha = 0.8f) // Xanh dương khi nhảy cao
                        activeBuffs.containsKey(ItemType.SPEED_BOOST) -> Color(0xFF4CAF50).copy(alpha = 0.8f) // Xanh lá khi nhanh
                        activeBuffs.containsKey(ItemType.SPEED_DEBUFF) -> Color(0xFFFFEB3B).copy(alpha = 0.8f) // Vàng khi chậm
                        else -> Color.Transparent
                    }
                    
                    // Vẽ hiệu ứng màu nếu có buff
                    if (playerColor != Color.Transparent) {
                        drawRect(playerColor, topLeft = Offset(playerLeft, py), size = Size(playerWidth, playerHeight))
                    }
                    
                    playerImg?.let { drawImageScaledCompat(it, playerLeft, py, playerWidth, playerHeight) }
                        ?: run { drawRect(Color.Red, topLeft = Offset(playerLeft, py), size = Size(playerWidth, playerHeight)) }
                }
            } else {
                // Dead player (gray)
                drawRect(Color.Gray, topLeft = Offset(playerLeft, py), size = Size(playerWidth, playerHeight))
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
            
            // Lives display - góc trái trên
            Card(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp, 60.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Black.copy(alpha = 0.7f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(MAX_LIVES) { index ->
                        Text(
                            text = if (index < currentLives) "❤️" else "🤍",
                            fontSize = 16.sp
                        )
                    }
                }
            }
            
            // Ammo display - góc phải trên
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Black.copy(alpha = 0.7f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🔫", fontSize = 16.sp)
                    Text(
                        text = "$currentAmmo/$maxAmmo",
                        color = if (currentAmmo <= 2) Color.Red else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
            
            Button(
                onClick = { resetGame(floorY) },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp, 60.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Restart") }
            OutlinedButton(
                onClick = onExitToMenu,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) { Text("Menu") }
            
            // Hiển thị active buffs/debuffs
            if (activeBuffs.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp, top = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeBuffs.forEach { (type, timeLeft) ->
                        Card(
                            modifier = Modifier.padding(4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.Black.copy(alpha = 0.7f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when (type) {
                                        ItemType.SIZE_UP -> "📈"
                                        ItemType.SIZE_DOWN -> "📉"
                                        ItemType.JUMP_BOOST -> "⬆️"
                                        ItemType.SPEED_BOOST -> "⚡"
                                        ItemType.SPEED_DEBUFF -> "🐌"
                                        ItemType.AMMO_BOOST -> "🔫"
                                        ItemType.HEART -> "❤️"
                                    },
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = when (type) {
                                        ItemType.SIZE_UP -> "To ra"
                                        ItemType.SIZE_DOWN -> "Nhỏ lại"
                                        ItemType.JUMP_BOOST -> "Nhảy cao"
                                        ItemType.SPEED_BOOST -> "Nhanh hơn"
                                        ItemType.SPEED_DEBUFF -> "Chậm lại"
                                        ItemType.AMMO_BOOST -> "Tăng đạn"
                                        ItemType.HEART -> "Hồi tim"
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${timeLeft.toInt()}s",
                                    color = Color.Yellow,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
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
                        Text("Bạn đã hết trái tim!")
                        Text("Trái tim còn lại: $currentLives/$MAX_LIVES")
                        Text("Thời gian sống: ${formatTime(elapsed)}")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { resetGame(floorY) }) { Text("Chơi lại") }
                            OutlinedButton(onClick = onExitToMenu) { Text("Về Menu") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { 
                                    // Thoát game hoàn toàn
                                    android.os.Process.killProcess(android.os.Process.myPid())
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)
                            ) { 
                                Text("Thoát Game") 
                            }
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
