# Hướng Dẫn Turret Enemy Cập Nhật - Mario 2D Game

## Tổng Quan
Turret Enemy đã được cập nhật với nhiều thay đổi quan trọng để tạo trải nghiệm gameplay tốt hơn và thử thách cân bằng hơn.

## 🆕 **Các Thay Đổi Mới**

### 🎯 **Đạn Parabol**
- **Thay đổi từ**: Đạn bay vòng tròn
- **Thành**: Đạn bay theo đường parabol từ trên xuống
- **Lợi ích**: Dễ dự đoán quỹ đạo hơn, tạo gameplay thú vị

### 📏 **Kích Thước Đạn**
- **Trước**: 8x8 pixels
- **Sau**: 16x16 pixels (to gấp đôi)
- **Lý do**: Dễ nhìn thấy và tránh hơn

### ⚡ **Tốc Độ & Tần Suất**
- **Tốc độ đạn**: Giảm từ 200f xuống 120f (chậm hơn 40%)
- **Tần suất bắn**: Tăng từ 2s lên 2.5s (bắn chậm hơn)
- **Thời gian tồn tại**: Tăng từ 5s lên 6s

### ⚔️ **Có Thể Tiêu Diệt**
- **Trước**: Turret không thể bị bắn chết
- **Sau**: Player có thể bắn chết turret bằng đạn
- **Khi chết**: Tất cả đạn của turret đó biến mất ngay lập tức

## 🔧 **Cơ Chế Kỹ Thuật**

### 📐 **Thuật Toán Parabol**
```kotlin
// Tính góc bắn với 30 độ lên trên
val angle = atan2(dy, dx) + PI/6

// Vận tốc ban đầu
vx = cos(angle) * speed
vy = sin(angle) * speed

// Áp dụng trọng lực
vy += GRAVITY * dt
```

### 🎯 **Hệ Thống ID Tracking**
- Mỗi turret có ID duy nhất
- Khi turret chết, tất cả đạn có cùng ID bị xóa
- Tránh đạn "ma" bay sau khi turret đã chết

### 💥 **Collision Detection**
- **Player Bullet vs Turret**: Turret chết, đạn biến mất
- **Turret Bullet vs Player**: Player chết
- **Turret Bullet vs Platform**: Đạn bị phá hủy

## 🎮 **Gameplay Impact**

### ✅ **Cải Thiện**
1. **Cân bằng hơn**: Player có thể tiêu diệt turret
2. **Dễ tránh hơn**: Đạn to hơn, chậm hơn, bay parabol
3. **Chiến thuật mới**: Có thể bắn turret từ xa
4. **Visual tốt hơn**: Đạn to và rõ ràng hơn

### 🎯 **Chiến Lược Mới**
1. **Tấn công từ xa**: Bắn turret trước khi đến gần
2. **Timing**: Chờ turret bắn xong rồi tấn công
3. **Di chuyển**: Tránh đạn parabol bằng cách di chuyển
4. **Ưu tiên**: Tiêu diệt turret trước khi xử lý monster

## 📊 **So Sánh Trước & Sau**

| Tính năng | Trước | Sau |
|-----------|-------|-----|
| Quỹ đạo đạn | Vòng tròn | Parabol |
| Kích thước đạn | 8x8px | 16x16px |
| Tốc độ đạn | 200f | 120f |
| Tần suất bắn | 2s | 2.5s |
| Có thể tiêu diệt | ❌ | ✅ |
| Xóa đạn khi chết | ❌ | ✅ |

## 🎨 **Visual Updates**

### 🔴 **Đạn Mới**
- **Kích thước**: 16x16 pixels
- **Màu sắc**: Đỏ sáng với viền trắng dày
- **Hiệu ứng**: Điểm sáng trắng ở giữa
- **Độ trong suốt**: Viền trắng alpha 0.9

### 🏗️ **Turret Unchanged**
- Vẫn giữ thiết kế cũ (xám đậm, mắt đỏ)
- Không thay đổi kích thước hoặc màu sắc

## 🏆 **Kết Luận**

Turret Enemy cập nhật đã:
- **Tăng tính cân bằng**: Player có thể đối phó hiệu quả
- **Cải thiện UX**: Đạn dễ nhìn và tránh hơn
- **Thêm chiều sâu**: Chiến thuật mới với việc tiêu diệt turret
- **Giữ thử thách**: Vẫn tạo khó khăn nhưng không quá khó

Hệ thống này tạo ra gameplay cân bằng và thú vị hơn, cho phép người chơi có nhiều lựa chọn chiến thuật khi đối mặt với turret enemies.



