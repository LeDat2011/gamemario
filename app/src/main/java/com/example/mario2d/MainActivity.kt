package com.example.mario2d

import android.os.Bundle
import android.content.pm.ActivityInfo
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Cài đặt toàn màn hình - ẩn thanh trạng thái và thanh điều hướng
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        // Ẩn thanh trạng thái và thanh điều hướng
        val windowInsetsController = WindowInsetsControllerCompat(window, window.decorView)
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        
        // Giữ màn hình luôn sáng khi chơi game
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        // Cài đặt chế độ toàn màn hình
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )
        
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        setContent {
            MaterialTheme {
                var screen by remember { mutableStateOf<Screen>(Screen.Menu) }
                when (val s = screen) {
                    Screen.Menu -> StartMenu(
                        onStart = { lvl -> screen = Screen.Play(lvl) }
                    )
                    is Screen.Play -> {
                        BackHandler { screen = Screen.Menu }
                        GameScreen(
                            level = s.level,
                            onExitToMenu = { screen = Screen.Menu },
                            onWin = { timeSec ->
                                ScoreStore.addTime(this, s.level, timeSec)
                                screen = Screen.Menu
                            }
                        )
                    }
                }
            }
        }
    }
}

private sealed class Screen {
    data object Menu : Screen()
    data class Play(val level: Level) : Screen()
}

@Composable
private fun StartMenu(
    onStart: (Level) -> Unit
) {
    val ctx = LocalContext.current

    // Đọc trực tiếp mỗi lần compose để luôn “fresh”
    val topAll = ScoreStore.getAllTimes(ctx).sorted().take(3)
    val topEasy = ScoreStore.getTopTimes(ctx, Level.EASY)
    val topNormal = ScoreStore.getTopTimes(ctx, Level.NORMAL)
    val topHard = ScoreStore.getTopTimes(ctx, Level.HARD)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF22C55E)))),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("MARIO 2D", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Color.White)
            Text("Chọn độ khó & phá kỷ lục thời gian!", color = Color.White)

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LevelButton("🍃 Easy", Color(0xFF10B981)) { onStart(Level.EASY) }
                LevelButton("⚔️ Normal", Color(0xFFF59E0B)) { onStart(Level.NORMAL) }
                LevelButton("🔥 Hard", Color(0xFFEF4444)) { onStart(Level.HARD) }
            }

            Spacer(Modifier.height(24.dp))
            Card(
                modifier = Modifier.widthIn(max = 520.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1220).copy(alpha = 0.6f))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("🏆 Top 3 nhanh nhất (All levels)", color = Color.White, fontWeight = FontWeight.SemiBold)
                    if (topAll.isEmpty()) {
                        Text("Chưa có kỷ lục nào. Chơi ngay nào!", color = Color.White)
                    } else {
                        topAll.forEachIndexed { i, t -> Text("${i + 1}. ${formatTime(t)}", color = Color.White) }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallBoard("🍃 Easy", topEasy)
                SmallBoard("⚔️ Normal", topNormal)
                SmallBoard("🔥 Hard", topHard)
            }
        }
    }
}

@Composable
private fun LevelButton(text: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
        modifier = Modifier.height(56.dp).width(140.dp)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SmallBoard(title: String, times: List<Float>) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1220).copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(12.dp).widthIn(min = 160.dp), horizontalAlignment = Alignment.Start) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            if (times.isEmpty()) Text("—", color = Color.White)
            else times.take(3).forEachIndexed { i, t -> Text("${i + 1}. ${formatTime(t)}", color = Color.White) }
        }
    }
}
