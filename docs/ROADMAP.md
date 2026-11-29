# Lộ trình: đang làm, đang chờ, sắp làm

Cập nhật lần cuối: 29/11/2026. Chi tiết số đo xem `docs/BOT_GUIDE.md` mục 13.

## Đang làm

- Đợt đo g32 (tag `g32-wallgo-go`, xếp sau g31):
  - Wall Go: 2 phương án mới (Dễ p0.95; C thêm Cao thủ nhiễu nhẹ) vì 2 phương án g30 lại hẹp; Siêu việt ×8 ở 2 s đo lại 400 ván.
  - Cờ vây: thử Dễ mạnh hơn (b6 40 lượt, b10 8 lượt) vì TB-Dễ thành 100% sau khi TB lên 24 lượt.
- Cờ tướng, mục tiêu mới (29/11): Siêu việt ngang **Pikafish 50.000 nút**.
  - **Mạng nơ-ron nhỏ tự làm** (người dùng đồng ý 29/11, cho cờ tướng, Quoridor, Wall Go): kiểu NNUE 1260 → 128 → 32 → 1, cập nhật tăng dần trong `XiangqiEngine`, mạng ở `core/src/main/resources/nn/xiangqi.bin`. Workflow `nn.yml` (yêu cầu `tools/nn/request.txt`): 20 máy × 4000 ván tự đấu ở 8000 nút/nước, huấn luyện PyTorch 30 vòng. Đợt đầu `xqnn-1` **xong** (6,0 triệu thế, sai số kiểm định 0,0128). Thử trên máy: cùng số nút thì mạng ngang hoặc hơn đánh giá thủ công, nhưng engine chậm 3,2 lần nên thua khi cùng thời gian. Đã tăng tốc (lớp 1 thưa, trọng số chuyển vị, bộ tích lũy int): còn chậm ~2 lần. Đã sửa lỗi bộ nhớ tạm dùng chung giữa các luồng. Thêm `-Dpm.xq.nn=1` để đo.
  - Quoridor và Wall Go: mạng chung `SmallNet` (đặc trưng nhị phân → 64 → 32 → 1; Quoridor 374 đặc trưng gồm vị trí quân, tường, số tường còn, đường về đích; Wall Go 247 đặc trưng gồm quân, tường, chênh lệch lãnh thổ ước tính). Đợt `qnn-1` (636 nghìn thế, sai số kiểm định 0,0179) và `wgnn-1` (611 nghìn thế, 0,0303) **xong**; A/B so thủ công trong g33 (cùng 2 s và cùng số nút).
  - g31 xong: bản thủ công trước Pikafish 50k nút chỉ **15%** (−301 Elo). A/B mạng xqnn-1 so thủ công: cùng 1 s **+19** (52,8%, chưa có ý nghĩa), cùng 50k nút **+148** (70,1%). Dòng gauge bản mạng lỗi khởi tạo (gán mạng trước khi mảng `evKey` được tạo) -> đã sửa, đo lại trong g33 (`g33-nn`, kèm A/B mạng Quoridor, Wall Go).
  - Vòng 2 `xqnn-2` (nn.yml): tự đấu bằng mạng xqnn-1, 2,5 lần dữ liệu (20 máy × 4 × 2500 ván), 20 vòng huấn luyện. Sau đó A/B xqnn-2 so xqnn-1.
  - Tinh chỉnh Texel `xiangqi-t3`: đã hủy giữa chừng (29/11) vì Siêu việt chuyển sang mạng nơ-ron; nhường máy cho huấn luyện mạng.

## Đang chờ

- Kết quả g32, g33 (bản mạng cờ tướng so Pikafish 50k), mạng `qnn-1`, `wgnn-1`, `xqnn-2`.

## Sắp làm

0. Mạng nơ-ron: A/B `xqnn-1` trên CI; nếu mạnh hơn thì bật mặc định, tự đấu bằng mạng (selfnet=1) để huấn luyện vòng 2; làm tương tự cho Quoridor và Wall Go.

1. Đọc kết quả g32: chọn phương án Wall Go, cấp Dễ cờ vây.
2. Cờ tướng (mục tiêu Pikafish 50k nút): mạng mạnh hơn khi cùng số nút nhưng chậm ~2 lần -> tăng tốc thêm (cập nhật bộ tích lũy lười, chỉ tính khi cần đánh giá), mạng vòng 2; bật mặc định khi A/B cùng thời gian có ý nghĩa. Hướng thủ công dự phòng: thêm đặc trưng đánh giá an toàn tướng (pháo, mã, xe nhắm cung), tinh chỉnh lại (t4), dò tham số tìm kiếm; đo lại với Pikafish 50k sau mỗi bước.
3. Wall Go: ×8 ở 4 s đạt 33,3% (g30); nếu ×8 ở 2 s vẫn < 30% ở g32 thì cân nhắc tăng thời gian Siêu việt (app hiện 7 s).
4. Quoridor: đo lại cho chắc (tổng vượt chuẩn 4 Elo).
5. Build trên CI, push.

## Không gấp

- Đo tốc độ bot trên điện thoại.
- Chơi thử các game mới trên máy thật.

## Đã xong gần đây

- g30 (29/11): Cờ cối xay **đạt** (phương án A, tổng ~1931, chốt vào `BotLevels.morris`); Lãnh địa đồng cỏ **đạt** chuẩn may rủi (300 ván, 6 cặp có ý nghĩa); cờ vây chốt TB 24 lượt, Khá 55 lượt.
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
| Cờ tướng | Thang 7 cấp đạt (1878). Siêu việt ≈ Pikafish 2000 nút (51%, 1 luồng, 2 s); 40k nút chỉ 22,5% | Mục tiêu mới: ngang Pikafish 50k nút. Thủ công 15% trước Pikafish 50k (g31); mạng xqnn-1 +19 Elo cùng thời gian, +148 cùng nút. Chờ g33, xqnn-2 |
| Cờ vây | TB 24, Khá 55 lượt (g30): 2v1 90,3%, 3v2 91,7%; nhưng TB-Dễ 100% | Chờ g32 (Dễ mạnh hơn) |
| Wall Go | 2 phương án g30 hẹp (1542, 1584); thang cũ rộng (2184). ×8: 29,4% ở 2 s, 33,3% ở 4 s. Mạng wgnn-1 đang huấn luyện | Chờ g32 |
| Cờ cối xay | **Đạt** (g30): tổng ~1931, ×8 33,3% | — |
| Lãnh địa đồng cỏ | **Đạt** chuẩn may rủi (g30): 6 cặp kề đều > 50% có ý nghĩa | — |
