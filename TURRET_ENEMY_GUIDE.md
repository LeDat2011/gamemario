# Hướng Dẫn Turret Enemy - Mario 2D Game

## Tổng Quan
Game đã được cập nhật với loại quái mới: **Turret Enemy** - những tháp pháo đứng yên có thể bắn đạn bay vòng tròn về phía nhân vật.

## Đặc Điểm Turret Enemy

### 🏗️ **Hình Dạng & Vị Trí**
- **Kích thước**: 40x40 pixels
- **Màu sắc**: Xám đậm với viền đen
- **Mắt**: 2 chấm đỏ sáng
- **Vị trí**: Đứng yên một chỗ trên nền

### ⚔️ **Khả Năng Tấn Công**
- **Tần suất bắn**: Mỗi 2 giây
- **Loại đạn**: Đạn bay vòng tròn
- **Màu đạn**: Đỏ sáng với viền trắng
- **Tracking**: Đạn bay vòng tròn tới vị trí nhân vật

## Cơ Chế Hoạt Động

### 🎯 **Hệ Thống Bắn Đạn**
1. **Tracking**: Turret luôn theo dõi vị trí nhân vật
2. **Tính toán quỹ đạo**: Tạo vòng tròn với bán kính = 1/3 khoảng cách tới target
3. **Bay vòng tròn**: Đạn di chuyển theo đường tròn với tốc độ cố định
4. **Thời gian tồn tại**: Đạn biến mất sau 5 giây

### 📍 **Vị Trí Theo Level**

#### Level EASY
- **1 Turret**: Vị trí x=800f (giữa map)

#### Level NORMAL  
- **2 Turrets**: 
  - Turret 1: x=700f
  - Turret 2: x=1500f

#### Level HARD
- **3 Turrets**:
  - Turret 1: x=900f
  - Turret 2: x=1700f  
  - Turret 3: x=2800f

## Thử Thách Gameplay

### ⚠️ **Mối Nguy Hiểm**
- **Đạn vòng tròn**: Khó dự đoán quỹ đạo
- **Tần suất cao**: Bắn liên tục mỗi 2 giây
- **Không thể tiêu diệt**: Turret không thể bị bắn chết
- **Nhiều đạn cùng lúc**: Có thể có nhiều đạn bay cùng lúc

### 🛡️ **Chiến Lược Đối Phó**
1. **Di chuyển liên tục**: Không đứng yên gần turret
2. **Timing**: Chờ khoảng trống giữa các lần bắn
3. **Sử dụng buff**: Speed boost giúp tránh đạn dễ hơn
4. **Quan sát**: Theo dõi quỹ đạo đạn để tránh

## Cấu Hình Kỹ Thuật

### Constants
```kotlin
TURRET_W = 40f                    // Chiều rộng turret
TURRET_H = 40f                    // Chiều cao turret
TURRET_BULLET_W = 8f              // Chiều rộng đạn
TURRET_BULLET_H = 8f              // Chiều cao đạn
TURRET_BULLET_SPEED = 200f        // Tốc độ bay của đạn
TURRET_SHOOT_INTERVAL = 2f        // Khoảng cách giữa các lần bắn
TURRET_BULLET_LIFETIME = 5f       // Thời gian tồn tại của đạn
```

### Code Structure
- `TurretEnemy`: Class chính cho turret
- `TurretBullet`: Class cho đạn bay vòng tròn
- Collision detection với player
- Visual rendering với màu sắc đặc trưng

## Visual Effects

### 🎨 **Turret Design**
- **Thân**: Màu xám đậm (#2C2C2C)
- **Viền**: Màu đen đậm (#1A1A1A)
- **Mắt**: Màu đỏ sáng (#CC0000)

### 🔴 **Bullet Design**
- **Core**: Màu đỏ sáng (#FF0000)
- **Viền**: Màu trắng với alpha 0.8
- **Center**: Màu đỏ đậm (#CC0000)
- **Hiệu ứng**: Nổi bật trên nền game

## Kết Luận
Turret Enemy đã thêm một thử thách mới cho game, yêu cầu người chơi phải:
- **Phản ứng nhanh** với đạn bay vòng tròn
- **Lập kế hoạch** đường đi để tránh turret
- **Sử dụng buff** hiệu quả để vượt qua
- **Tăng cường tập trung** để quan sát nhiều mối nguy cùng lúc

Hệ thống này làm cho game trở nên thú vị và thử thách hơn, đặc biệt ở level HARD với 3 turrets cùng hoạt động.



