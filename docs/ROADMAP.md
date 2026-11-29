# Lộ trình: đang làm, đang chờ, sắp làm

Cập nhật lần cuối: 29/11/2026. Chi tiết số đo xem `docs/BOT_GUIDE.md` mục 13.

## Đang làm

- Đợt đo g30 trên GitHub Actions (tag `g30-morris-wallgo-meadow`, 53 dòng):
  - Cờ cối xay: 2 phương án thu hẹp thang.
  - Wall Go: 2 phương án dồn thang; Siêu việt ×8 ở 4 s.
  - Cờ vây: thử Trung bình 24 lượt, Khá 55 lượt.
  - Lãnh địa đồng cỏ: đo lại 300 ván, thử thang nhiễu mới.

## Đang chờ

- Kết quả g30 ở `tools/bot-bench/results/g30-morris-wallgo-meadow.txt`.

## Sắp làm

1. Đọc kết quả g30, chọn phương án đạt, ghi vào `BotLevels` / `KataLevels`, cập nhật BOT_GUIDE và file này.
2. Cờ tướng: Siêu việt ≈ Pikafish 2000 nút. Tìm cách quy mức nút ra Elo (2800), rồi làm Siêu việt mạnh hơn nếu cần.
3. Wall Go: nếu Siêu việt ×8 ở 4 s đạt ≥ 30% thì tăng thời gian Siêu việt của Wall Go trong app.
4. Quoridor: đo lại cho chắc (tổng vượt chuẩn 4 Elo).
5. Build trên CI, push.

## Không gấp

- Đo tốc độ bot trên điện thoại.
- Chơi thử các game mới trên máy thật.

## Đã xong gần đây

- g28 + g29 (29/11): Lục giác trí nhớ đạt; Công thức cao thấp đạt chuẩn game may rủi; bảng 7 cấp cờ vây chốt vào `KataLevels.base`; cờ tướng tìm được điểm ngang sức với Pikafish (2000 nút).
- Khối chữ: bỏ hộp "Cách chơi" trong ván chơi.
- Công thức cao thấp, giao diện: mỗi dấu một màu và to hơn, mặt sau lá bài úp, chip casino, 4 màu quân số dễ phân biệt.
- Chuẩn riêng cho game may rủi và cho Lục giác trí nhớ (BOT_GUIDE 13.6).

## Trạng thái từng game (Siêu việt ngang Siêu việt cờ vua)

| Game | Trạng thái | Việc tiếp |
|---|---|---|
| Cờ vua | Đạt | — |
| Cờ caro (và caro mù) | Đạt: tổng 1770, gấp 8 thời gian 32,4% | — |
| Lục giác trí nhớ | **Đạt** (g28): tổng 1894, đấu bot tham chiếu 36,3% | — |
| Công thức cao thấp | **Đạt** chuẩn game may rủi (g28): 6 cặp kề đều > 50% có ý nghĩa | — |
| Quoridor | Gần đạt: tổng 2031 (vượt chuẩn 4 Elo), gấp 8 thời gian 35,2% | Có thể đo lại cho chắc |
| Cờ tướng | Thang 7 cấp đạt (1878). Siêu việt ≈ Pikafish 2000 nút (51%) | Quy mức nút ra Elo |
| Cờ vây | Bảng đã chốt (g28): 5/6 cặp kề đạt, tổng 2253 (rộng) | Chờ g30 (TB, Khá) |
| Wall Go | Thang mới vẫn rộng; gấp 8 thời gian 29,4% (cần ≥ 30%) | Chờ g30 |
| Cờ cối xay | Cấu hình mới: tổng 2281 (rộng; chuẩn 1877 ± 150) | Chờ g30 |
| Lãnh địa đồng cỏ | 3 cặp kề > 50% nhưng chưa có ý nghĩa thống kê | Chờ g30 |
