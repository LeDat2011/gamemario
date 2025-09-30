# Hướng Dẫn Hệ Thống Buff/Debuff - Mario 2D Game

## Tổng Quan
Game đã được cập nhật với hệ thống buff/debuff ngẫu nhiên, tạo thêm yếu tố thử thách và thú vị cho người chơi.

## Các Loại Items

### 🟢 Buff Items (Có Lợi)

#### 📈 SIZE_UP - Tăng Kích Thước
- **Hiệu ứng**: Nhân vật to ra 1.5 lần
- **Màu sắc**: Xanh lá (#4CAF50)
- **Thời gian**: 10 giây
- **Lợi ích**: Dễ va chạm với quái vật nhưng có thể nhảy qua một số chướng ngại vật

#### ⬆️ JUMP_BOOST - Tăng Sức Nhảy  
- **Hiệu ứng**: Sức nhảy tăng 1.4 lần
- **Màu sắc**: Xanh dương (#2196F3)
- **Thời gian**: 10 giây
- **Lợi ích**: Nhảy cao hơn, dễ vượt qua hố và chướng ngại vật

#### ⚡ SPEED_BOOST - Tăng Tốc Độ
- **Hiệu ứng**: Tốc độ di chuyển tăng 1.3 lần  
- **Màu sắc**: Cam (#FF9800)
- **Thời gian**: 10 giây
- **Lợi ích**: Di chuyển nhanh hơn, dễ thoát khỏi nguy hiểm

### 🔴 Debuff Items (Bất Lợi)

#### 📉 SIZE_DOWN - Giảm Kích Thước
- **Hiệu ứng**: Nhân vật nhỏ lại 0.67 lần (1/1.5)
- **Màu sắc**: Tím (#9C27B0) 
- **Thời gian**: 10 giây
- **Bất lợi**: Khó nhảy qua hố nhưng khó bị quái vật phát hiện

#### 🐌 SPEED_DEBUFF - Giảm Tốc Độ
- **Hiệu ứng**: Tốc độ di chuyển giảm 0.77 lần (1/1.3)
- **Màu sắc**: Đỏ (#F44336)
- **Thời gian**: 10 giây  
- **Bất lợi**: Di chuyển chậm hơn, khó thoát khỏi nguy hiểm

## Cơ Chế Hoạt Động

### Spawn System
- **Tần suất**: Items xuất hiện mỗi 3 giây
- **Số lượng tối đa**: 5 items cùng lúc trên map
- **Vị trí**: Ngẫu nhiên trong không gian an toàn (không va chạm với platform)
- **Thời gian tồn tại**: 15 giây (tự động biến mất)

### Visual Effects
- **Animation**: Items nhấp nháy và di chuyển lên xuống nhẹ
- **Viền sáng**: Màu trắng để dễ nhận biết
- **Player effect**: Nhân vật có màu sắc tương ứng khi đang có buff/debuff

### UI Indicators
- **Active Buffs Panel**: Hiển thị ở góc trái màn hình
- **Thông tin**: Icon, tên hiệu ứng, thời gian còn lại
- **Màu sắc**: Phân biệt rõ ràng giữa buff và debuff

## Chiến Lược Gameplay

### Tips cho Người Chơi
1. **Ưu tiên Buff**: Tìm kiếm SIZE_UP, JUMP_BOOST, SPEED_BOOST
2. **Tránh Debuff**: Cẩn thận với SIZE_DOWN và SPEED_DEBUFF  
3. **Timing**: Sử dụng buff đúng lúc để vượt qua thử thách
4. **Combo**: Kết hợp nhiều buff để tạo hiệu ứng mạnh

### Thử Thách Mới
- **Risk/Reward**: Items xuất hiện ở vị trí nguy hiểm
- **Timing**: Phải cân nhắc thời gian và vị trí để thu thập
- **Adaptation**: Thích ứng với các hiệu ứng bất ngờ

## Cấu Hình Kỹ Thuật

### Constants
```kotlin
ITEM_SPAWN_INTERVAL = 3f      // 3 giây spawn 1 item
BUFF_DURATION = 10f           // Hiệu ứng kéo dài 10 giây  
SIZE_MULTIPLIER = 1.5f        // Hệ số tăng/giảm kích thước
SPEED_MULTIPLIER = 1.3f       // Hệ số tăng/giảm tốc độ
JUMP_MULTIPLIER = 1.4f        // Hệ số tăng sức nhảy
```

### Code Structure
- `ItemType`: Enum định nghĩa các loại items
- `GameItem`: Data class cho items với animation
- `spawnRandomItem()`: Hàm spawn items ngẫu nhiên
- Collision detection với player
- Visual rendering với effects

## Kết Luận
Hệ thống buff/debuff đã làm cho game trở nên thú vị và thử thách hơn. Người chơi cần phải thích ứng nhanh với các thay đổi và sử dụng chiến lược phù hợp để hoàn thành màn chơi.
