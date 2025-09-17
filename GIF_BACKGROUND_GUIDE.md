# Hướng dẫn thêm GIF Background cho Mario 2D

## 🎬 Background GIF đã được thêm vào game!

### ✅ Tính năng đã hoàn thành:
- **Coil library**: Thư viện load ảnh và GIF đã được thêm vào `build.gradle.kts`
- **AsyncImage**: Component hiển thị GIF chuyển động
- **Multi-level backgrounds**: Mỗi level có GIF background khác nhau
- **Auto-scaling**: GIF sẽ tự động scale để fill màn hình

### 🌟 Background hiện tại:
- **Level EASY**: Sky animation (bầu trời yên bình)
- **Level NORMAL**: Moving clouds (mây di chuyển)
- **Level HARD**: Storm/lightning (bão tố)

### 🔧 Cách thay đổi GIF:

#### 1. Sử dụng GIF online:
Thay đổi URL trong `GameScreen.kt`:
```kotlin
model = when (level) {
    Level.EASY -> "YOUR_GIF_URL_HERE"
    Level.NORMAL -> "YOUR_GIF_URL_HERE"
    Level.HARD -> "YOUR_GIF_URL_HERE"
}
```

#### 2. Sử dụng GIF local:
1. Đặt file GIF vào `app/src/main/res/raw/`
2. Thay đổi model:
```kotlin
model = when (level) {
    Level.EASY -> android.net.Uri.parse("android.resource://com.example.mario2d/${R.raw.your_gif_name}")
    // ...
}
```

#### 3. Sử dụng GIF từ assets:
1. Đặt file GIF vào `app/src/main/assets/`
2. Thay đổi model:
```kotlin
model = "file:///android_asset/your_gif_name.gif"
```

### 🎨 Gợi ý GIF phù hợp:
- **Pixel art backgrounds**: Phù hợp với style Mario
- **Sky/cloud animations**: Tạo cảm giác bay bổng
- **Parallax landscapes**: Tạo độ sâu cho game
- **Animated patterns**: Tạo hiệu ứng thị giác

### 🔍 Tìm GIF miễn phí:
- **Giphy.com**: Kho GIF lớn nhất
- **Tenor.com**: GIF chất lượng cao
- **Pixabay.com**: GIF miễn phí bản quyền
- **Unsplash.com**: GIF chuyên nghiệp

### ⚠️ Lưu ý:
- GIF quá lớn có thể làm lag game
- Nên chọn GIF có loop mượt mà
- Kiểm tra kết nối internet cho GIF online
- GIF local sẽ tải nhanh hơn

### 🚀 Nâng cao:
Bạn có thể thêm:
- Loading placeholder khi GIF đang tải
- Error fallback khi GIF không load được
- Cache GIF để tối ưu hiệu suất
- Parallax effect cho GIF background
