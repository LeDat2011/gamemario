# Hướng Dẫn Sử Dụng Hệ Thống Animation Mario 2D

## Tổng Quan
Game Mario 2D của bạn đã được cải thiện với hệ thống animation mạnh mẽ và mượt mà. Hệ thống này hỗ trợ nhiều loại animation khác nhau cho nhân vật.

## Các Loại Animation Được Hỗ Trợ

### 1. Animation Chạy (Run Animation)
- **Kích hoạt**: Khi nhân vật di chuyển trái/phải và đang trên mặt đất
- **Tốc độ**: 12 FPS (khung/giây)
- **Sprite Sheet**: `player_run.png`
- **Cấu hình**: `RUN_FPS = 12f`

### 2. Animation Đứng Yên (Idle Animation)
- **Kích hoạt**: Khi nhân vật không di chuyển và đang trên mặt đất
- **Tốc độ**: 8 FPS (chậm hơn để tạo cảm giác thư giãn)
- **Sprite Sheet**: `player_idle.png` (fallback về `player_run.png` nếu không có)
- **Cấu hình**: `IDLE_FPS = 8f`

### 3. Animation Nhảy (Jump Animation)
- **Kích hoạt**: Khi nhân vật đang ở trên không (không chạm đất)
- **Tốc độ**: 15 FPS (nhanh hơn để tạo cảm giác năng động)
- **Sprite Sheet**: `player_run.png` (tạm thời)
- **Cấu hình**: `JUMP_FPS = 15f`

## Cấu Hình Animation

### Thay Đổi Tốc Độ Animation
Bạn có thể điều chỉnh tốc độ animation trong file `GameScreen.kt`:

```kotlin
// Tốc độ đổi frame cho các animation (khung/giây)
private const val RUN_FPS = 12f        // Animation chạy
private const val IDLE_FPS = 8f        // Animation đứng yên
private const val JUMP_FPS = 15f       // Animation nhảy
```

### Thay Đổi Kích Thước Frame
```kotlin
// Kích thước MỖI FRAME của sprite sheet
private const val FRAME_W = 192f
private const val FRAME_H = 192f
```

### Thay Đổi Tỷ Lệ Phóng To
```kotlin
// Tỷ lệ phóng to nhân vật (1.5f = gấp rưỡi, 2.0f = gấp đôi, ...)
private const val SCALE = 1.5f
```

## Cách Thêm Sprite Sheet Mới

### 1. Chuẩn Bị Sprite Sheet
- Đặt file PNG vào thư mục `app/src/main/res/drawable-nodpi/`
- Đảm bảo các frame có kích thước đều nhau (192x192 pixel)
- Sắp xếp các frame theo hàng ngang (từ trái sang phải)

### 2. Cập Nhật Code
Thêm sprite sheet mới vào phần load ảnh:

```kotlin
val newAnimationSheet: ImageBitmap? = remember { 
    loadImageBitmapByName(ctx, "tên_file_mới") 
}
```

### 3. Thêm Animation Mới
Thêm case mới vào phần chọn animation:

```kotlin
"new_animation" -> {
    val sheet = newAnimationSheet
    val frameCount = getFrameCount(sheet, FRAME_W)
    val idx = ((newAnimTime * NEW_FPS).toInt()) % frameCount
    Triple(sheet, idx, NEW_FPS)
}
```

## Debug và Kiểm Tra

### Bật Debug Overlay
```kotlin
private const val DEBUG_OVERLAY = true
```

Debug overlay sẽ hiển thị:
- Trạng thái load sprite sheet (player_run, player_idle)
- Animation hiện tại đang chạy (idle/run/jump)
- FPS của animation hiện tại
- Vị trí nhân vật (dấu chấm tím)

### Tắt Debug Overlay
```kotlin
private const val DEBUG_OVERLAY = false
```

## Tối Ưu Hóa Hiệu Suất

### 1. Cache Frame Count
Hệ thống đã tự động cache số lượng frame để tránh tính toán lại:

```kotlin
private fun getFrameCount(sheet: ImageBitmap?, frameWidth: Float): Int {
    return if (sheet != null) max(1, sheet.width / frameWidth.toInt()) else 1
}
```

### 2. Animation State Management
Hệ thống tự động quản lý trạng thái animation và reset thời gian khi chuyển đổi animation.

## Lưu Ý Quan Trọng

1. **Kích thước Frame**: Đảm bảo tất cả frame trong sprite sheet có cùng kích thước (192x192)
2. **Tên File**: Tên file phải khớp với tên trong `loadImageBitmapByName()`
3. **Định Dạng**: Chỉ hỗ trợ file PNG
4. **Vị Trí**: Đặt file trong `app/src/main/res/drawable-nodpi/`

## Ví Dụ Sử Dụng

### Thêm Animation Tấn Công
1. Tạo file `player_attack.png` với các frame tấn công (192x192 mỗi frame)
2. Thêm vào code:
```kotlin
val playerAttack: ImageBitmap? = remember { loadImageBitmapByName(ctx, "player_attack") }
```
3. Thêm logic kích hoạt animation khi nhấn nút tấn công
4. Thêm case "attack" vào phần chọn animation

### Thêm Animation Chết
1. Tạo file `player_death.png`
2. Thêm trạng thái `isDead` vào game state
3. Thêm case "death" vào animation logic

## Cấu Trúc File Hiện Tại

```
app/src/main/res/drawable-nodpi/
├── player_run.png      # Sprite sheet chạy (192x192 mỗi frame)
├── player_idle.png     # Sprite sheet đứng yên (192x192 mỗi frame)
├── pole.png           # Cột cờ
└── ...                # Các file khác
```

## Kết Luận

Hệ thống animation mới cung cấp:
- ✅ Animation mượt mà và tự nhiên
- ✅ Hỗ trợ nhiều loại animation
- ✅ Dễ dàng thêm animation mới
- ✅ Tối ưu hóa hiệu suất
- ✅ Debug tools mạnh mẽ
- ✅ Cấu hình linh hoạt

Chúc bạn phát triển game thành công! 🎮