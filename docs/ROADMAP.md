# Lộ trình: đang làm, đang chờ, sắp làm

Cập nhật lần cuối: 29/11/2026. Chi tiết số đo xem `docs/BOT_GUIDE.md` mục 13.

## Đang làm

- Đợt đo g30 trên GitHub Actions (tag `g30-morris-wallgo-meadow`, 53 dòng):
  - Cờ cối xay: 2 phương án thu hẹp thang.
  - Wall Go: 2 phương án dồn thang; Siêu việt ×8 ở 4 s.
  - Cờ vây: thử Trung bình 24 lượt, Khá 55 lượt.
  - Lãnh địa đồng cỏ: đo lại 300 ván, thử thang nhiễu mới.
- Cờ tướng, mục tiêu mới (29/11): Siêu việt ngang **Pikafish 50.000 nút**.
  - **Mạng nơ-ron nhỏ tự làm** (người dùng đồng ý 29/11, cho cờ tướng, Quoridor, Wall Go): kiểu NNUE 1260 → 128 → 32 → 1, cập nhật tăng dần trong `XiangqiEngine`, mạng ở `core/src/main/resources/nn/xiangqi.bin`. Workflow `nn.yml` (yêu cầu `tools/nn/request.txt`): 20 máy × 4000 ván tự đấu ở 8000 nút/nước, huấn luyện PyTorch 30 vòng. Đợt đầu `xqnn-1` **xong** (6,0 triệu thế, sai số kiểm định 0,0128). Thử trên máy: cùng số nút thì mạng ngang hoặc hơn đánh giá thủ công, nhưng engine chậm 3,2 lần nên thua khi cùng thời gian. Đã tăng tốc (lớp 1 thưa, trọng số chuyển vị, bộ tích lũy int): còn chậm ~2 lần. Đã sửa lỗi bộ nhớ tạm dùng chung giữa các luồng. Thêm `-Dpm.xq.nn=1` để đo.
  - Quoridor và Wall Go: mạng chung `SmallNet` (đặc trưng nhị phân → 64 → 32 → 1; Quoridor 374 đặc trưng gồm vị trí quân, tường, số tường còn, đường về đích; Wall Go 247 đặc trưng gồm quân, tường, chênh lệch lãnh thổ ước tính). Đợt `qnn-1` và `wgnn-1` (8 máy mỗi game) xếp sau `xqnn-1`.
  - g31 `g31-xiangqi-nn` (xếp hàng sau g30): Pikafish 50k nút (3 luồng, 2 s, 80 ván) với bản thủ công và bản mạng; A/B mạng so thủ công cùng 1 s và cùng 50k nút (200 ván mỗi dòng).
  - Tinh chỉnh Texel `xiangqi-t3`: đã hủy giữa chừng (29/11) vì Siêu việt chuyển sang mạng nơ-ron; nhường máy cho huấn luyện mạng.

## Đang chờ

- Kết quả g30 ở `tools/bot-bench/results/g30-morris-wallgo-meadow.txt`.
- Kết quả g31 (mốc engine hiện tại) và mạng `xqnn-1`, `qnn-1`, `wgnn-1`.

## Sắp làm

0. Mạng nơ-ron: A/B `xqnn-1` trên CI; nếu mạnh hơn thì bật mặc định, tự đấu bằng mạng (selfnet=1) để huấn luyện vòng 2; làm tương tự cho Quoridor và Wall Go.

1. Đọc kết quả g30, chọn phương án đạt, ghi vào `BotLevels` / `KataLevels`, cập nhật BOT_GUIDE và file này.
2. Cờ tướng (mục tiêu Pikafish 50k nút): A/B trọng số `xiangqi-t3` với `xiangqi-t2`; nếu hơn thì dùng. Sau đó thêm đặc trưng đánh giá an toàn tướng (pháo, mã, xe nhắm cung), tinh chỉnh lại (t4), dò tham số tìm kiếm; đo lại với Pikafish 50k sau mỗi bước.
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
| Cờ tướng | Thang 7 cấp đạt (1878). Siêu việt ≈ Pikafish 2000 nút (51%, 1 luồng, 2 s); 40k nút chỉ 22,5% | Mục tiêu mới: ngang Pikafish 50k nút. Mạng xqnn-1 xong; chờ g31 (thủ công và mạng) |
| Cờ vây | Bảng đã chốt (g28): 5/6 cặp kề đạt, tổng 2253 (rộng) | Chờ g30 (TB, Khá) |
| Wall Go | Thang mới vẫn rộng; gấp 8 thời gian 29,4% (cần ≥ 30%) | Chờ g30 |
| Cờ cối xay | Cấu hình mới: tổng 2281 (rộng; chuẩn 1877 ± 150) | Chờ g30 |
| Lãnh địa đồng cỏ | 3 cặp kề > 50% nhưng chưa có ý nghĩa thống kê | Chờ g30 |
