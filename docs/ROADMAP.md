# Lộ trình: đang làm, đang chờ, sắp làm

Cập nhật lần cuối: 29/11/2026. Chi tiết số đo xem `docs/BOT_GUIDE.md` mục 13.

## Đang làm

- Đợt đo gộp g28 + g29 trên GitHub Actions (run 46213572085, tag `g28-retune-all`): Cờ cối xay, cờ vây, cờ tướng đấu Pikafish 1k-3k nút, Wall Go, Lục giác, Công thức cao thấp, Lãnh địa đồng cỏ. Tiến độ lúc kiểm tra gần nhất: 96/100 job xong, 4 job cờ vây cấp cao đang chạy.

## Đang chờ

- Kết quả đợt g28 + g29 ở `tools/bot-bench/results/g28-retune-all.txt`.

## Sắp làm

1. Đọc kết quả g28 + g29 và ghi vào BOT_GUIDE 13.1, 13.2, 13.3, 13.6.
2. Cờ vây: nếu bảng chỉnh đạt thì ghi vào `KataLevels.base`, cập nhật BOT_GUIDE 8.3a.
3. Cờ tướng: tìm mức nút Pikafish ngang sức, rồi làm Siêu việt mạnh hơn.
4. Wall Go: nếu thang mới đạt thì đưa vào `BotLevels`.
5. Cờ cối xay, Công thức cao thấp, Lãnh địa đồng cỏ: chỉnh các cặp cấp còn trượt, đẩy đợt đo tiếp.
6. Build trên CI, push.

## Không gấp

- Đo tốc độ bot trên điện thoại.
- Chơi thử các game mới trên máy thật.

## Đã xong gần đây

- Khối chữ: bỏ hộp "Cách chơi" trong ván chơi.
- Công thức cao thấp, giao diện: mỗi dấu một màu và to hơn, mặt sau lá bài úp, chip casino, 4 màu quân số dễ phân biệt.
- Chuẩn riêng cho game may rủi và cho Lục giác trí nhớ (BOT_GUIDE 13.6).

## Trạng thái từng game (Siêu việt ngang Siêu việt cờ vua)

| Game | Trạng thái | Việc tiếp |
|---|---|---|
| Cờ vua | Đạt | — |
| Cờ caro (và caro mù) | Đạt: tổng 1770, gấp 8 thời gian 32,4% | — |
| Quoridor | Gần đạt: tổng 2031 (vượt chuẩn 4 Elo), gấp 8 thời gian 35,2% | Có thể đo lại cho chắc |
| Cờ tướng | Thang 7 cấp đạt (1878). Đấu Pikafish: chỉ được 20–30% | Chờ g28, tìm mức nút ngang sức |
| Cờ vây | g27: 2 cặp cấp kề còn trượt | Chờ g28 (bảng đã chỉnh) |
| Wall Go | Tổng 2184 (rộng quá), gấp 8 thời gian 27,8% (cần ≥ 30%) | Chờ g28 (thang mới, 200 ván) |
| Cờ cối xay | Thang cũ 2651 (rộng quá) | Chờ g28 (cấu hình mới) |
| Lục giác trí nhớ | Trên máy 1759; đấu bot tham chiếu 35% | Chờ g28 xác nhận |
| Công thức cao thấp | Chuẩn game may rủi; gấp 8 thời gian đạt | Chờ g28 (thang nhiễu rộng) |
| Lãnh địa đồng cỏ | Như trên | Như trên |
