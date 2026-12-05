# Kết quả đo bot: Cờ tướng

Sinh tự động bởi `tools/bot-bench/make_reports.py` từ `tools/bot-bench/results/`. Tiêu chí: [BOT_GUIDE](../BOT_GUIDE.md) mục 1.3 và 3.4.

## Tóm tắt

| Mục | Giá trị |
|---|---|
| Số đợt đo | 15 |
| Tổng số ván đã đấu | 8434 |
| Cặp kề đạt (kết quả mới nhất) | 3/6 |
| Nghiệm thu | Chưa đạt (cần đủ 6 cặp kề với đủ số ván, 5 cặp cách hai cấp và đo trên điện thoại thật) |

## Chỉ số thông minh (PM-Elo ước lượng)

Neo cấp Dễ = 800 theo thang quy ước của guide (mục 1.2), rồi cộng dồn khoảng Elo đo được giữa các cấp kề nhau. Đây là thang so sánh giữa các bot của app, **không phải điểm FIDE**. Cặp có tỉ lệ thắng ngoài 20%–80% cho Elo rất không chắc (đánh dấu ~).

| Cấp | Mục tiêu | Ước lượng | Lệch |
|---|---|---|---|
| Dễ | 800 | 800 | (neo) |
| Trung bình | 1350 | ~1721 | +371 |
| Khá | 1700 | ~2172 | +472 |
| Giỏi | 2100 | ~2523 | +423 |
| Cao thủ | 2300 | 2667 | +367 |
| Thách đấu | 2500 | ~3165 | +665 |
| Siêu việt | 2800 | 3358 | +558 |

## Kết quả mới nhất từng cặp kề

| Cặp | Đợt | Số ván (cần) | Thắng/Hòa/Thua | Tỉ lệ điểm | Khoảng tin cậy 95% | Khoảng đạt | Khoảng Elo (mục tiêu) | Kết luận |
|---|---|---|---|---|---|---|---|---|
| Trung bình vs Dễ | r2 | 100 (400) | 100/0/0 | 100,0% | 100,0%–100,0% | 93,0%–98,0% | ~+921 (550) | Không đạt (hai cấp quá xa), sơ bộ |
| Khá vs Trung bình | r2 | 100 (200) | 93/1/6 | 93,5% | 88,7%–98,3% | 81,0%–95,0% | ~+451 (350) | Đạt, sơ bộ |
| Giỏi vs Khá | g26-all-games-chess-standard | 204 (200) | 180/1/23 | 88,5% | 84,1%–92,8% | 85,0%–96,0% | ~+351 (400) | Đạt |
| Cao thủ vs Giỏi | g26-all-games-chess-standard | 204 (200) | 138/8/58 | 69,6% | 63,4%–75,8% | 64,0%–88,0% | +143 (200) | Đạt |
| Thách đấu vs Cao thủ | g52-xqnn15-ladder | 120 (200) | 114/0/6 | 95,0% | 91,1%–98,9% | 64,0%–88,0% | ~+498 (200) | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | g52-xqnn15-ladder | 120 (200) | 73/35/12 | 75,4% | 69,4%–81,4% | 76,0%–93,0% | +193 (300) | Cần thêm ván, sơ bộ |

"Sơ bộ" = chưa đủ số ván guide yêu cầu nên kết luận chỉ để tham khảo.

## Lịch sử các đợt đo

### Đợt g11-accept-chess-xiangqi-caro (2026-11-28)

Nghiệm thu 7 cấp cờ vua, cờ tướng, caro (caro: nhiễu rộng cho Trung bình và Dễ) với cấu hình đã chốt trong BotLevels.kt (6 cặp kề, 5 cặp cách hai cấp). Cờ vua dùng trọng số chess-t2.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Trung bình vs Dễ | 2000 ms | 408 | 406/0/2 | 99,5% | 1.00 / 1.00 | Không đạt (hai cấp quá xa) |
| Khá vs Trung bình | 2000 ms | 204 | 177/3/24 | 87,5% | 0.89 / 0.86 | Đạt |
| Giỏi vs Khá | 2000 ms | 204 | 171/2/31 | 84,3% | 0.90 / 0.79 | Cần thêm ván |
| Cao thủ vs Giỏi | 2000 ms | 204 | 109/11/84 | 56,1% | 0.58 / 0.54 | Không đạt (hai cấp quá sát) |
| Thách đấu vs Cao thủ | 2000 ms | 204 | 137/13/54 | 70,3% | 0.73 / 0.68 | Đạt |
| Siêu việt vs Thách đấu | 2000 ms | 216 | 177/27/12 | 88,2% | 0.89 / 0.87 | Đạt |

### Đợt g12-accept-2 (2026-11-28)

Nghiệm thu đợt 2: Wall Go và Quoridor (chạy lại phần g10 mất do lỗi commit), các cặp cờ vua / cờ tướng / caro sau khi chỉnh cấp Khá, Giỏi, Dễ; thử trọng số chess-t3.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Trung bình vs Dễ | 2000 ms | 408 | 395/1/12 | 96,9% | 0.97 / 0.97 | Đạt |
| Khá vs Trung bình | 2000 ms | 204 | 177/2/25 | 87,3% | 0.85 / 0.89 | Đạt |
| Giỏi vs Khá | 2000 ms | 204 | 185/0/19 | 90,7% | 0.91 / 0.90 | Đạt |
| Cao thủ vs Giỏi | 2000 ms | 204 | 115/13/76 | 59,6% | 0.62 / 0.57 | Cần thêm ván |

### Đợt g13-accept-3-chess-t3 (2026-11-28)

Nghiệm thu đợt 3: cờ vua với trọng số chess-t3 (toàn bộ chuỗi cấp + Stockfish 2800/3000), cờ tướng (Thách đấu n16000, Cao thủ n3000), Wall Go (Khá), Quoridor (các cấp giữa).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Cao thủ vs Giỏi | 2000 ms | 204 | 136/7/61 | 68,4% | 0.74 / 0.63 | Đạt |
| Thách đấu vs Cao thủ | 2000 ms | 204 | 140/20/44 | 73,5% | 0.74 / 0.73 | Đạt |
| Siêu việt vs Thách đấu | 2000 ms | 216 | 160/41/15 | 83,6% | 0.84 / 0.83 | Đạt |

### Đợt g15-quoridor-levels-v2 (2026-11-28)

Quoridor: cấp mới dùng "quên tường" (extra = % nước chỉ đi quân) kết hợp nhiễu nhỏ trên nước đi quân; toàn bộ chuỗi 7 cấp. Wall Go Giỏi-Khá đo lại với nhiều ván hơn. Cờ tướng Cao thủ-Khá (cặp cách hai cấp sau khi đổi Cao thủ).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|

### Đợt g26-all-games-chess-standard (2026-11-28)

Nghiệm thu theo chuẩn cờ vua (cùng khoảng đạt 6 cặp kề, 5 cặp cách hai cấp): cờ tướng với trọng số xiangqi-t2 (đo lại cả chuỗi + gauge Pikafish 20k nút), Cờ cối xay (cấu hình đã chỉnh trên máy), Công thức cao thấp (8 người), Lãnh địa đồng cỏ (8 người), Lục giác trí nhớ. Quoridor đã đạt sau g24; cờ vây chờ g25.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Trung bình vs Dễ | 2000 ms | 204 | 200/0/4 | 98,0% | 1.00 / 0.96 | Đạt, sơ bộ |
| Khá vs Trung bình | 2000 ms | 204 | 173/0/31 | 84,8% | 0.84 / 0.85 | Đạt |
| Giỏi vs Khá | 2000 ms | 204 | 180/1/23 | 88,5% | 0.90 / 0.87 | Đạt |
| Cao thủ vs Giỏi | 2000 ms | 204 | 138/8/58 | 69,6% | 0.71 / 0.69 | Đạt |
| Thách đấu vs Cao thủ | 2000 ms | 216 | 149/25/42 | 74,8% | 0.75 / 0.74 | Đạt |
| Siêu việt vs Thách đấu | 2000 ms | 210 | 141/44/25 | 77,6% | 0.84 / 0.71 | Đạt |

### Đợt g37-xiangqi-nn (2026-11-29)

g36: xqnn-2 so xqnn-1 +226, so thủ công +182 (cùng 1 s, 432 ván), so Pikafish 50k 25,9% (xqnn-1 21,9%, thủ công 15%). Bật mạng mặc định cho Thách đấu, Siêu việt (cấp dưới giữ thủ công): đo lại 5v4, 6v5 (g26: 74,8%, 77,6%, tổng 1878); thử Dễ mạnh hơn (p0.8) phòng khi tổng vượt 2027.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 110/3/7 | 92,9% | 0.89 / 0.97 | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 74/34/12 | 75,8% | 0.79 / 0.72 | Cần thêm ván, sơ bộ |

### Đợt g38-xqnn3 (2026-11-30)

Mạng cờ tướng vòng 3 xqnn-3 (17,5 triệu thế tự đấu bằng xqnn-2, sai số kiểm định 0,0118; xqnn-2 0,0123), nay là mạng đi kèm. A/B so xqnn-2 (cùng 1 s, cùng 50k nút); đo so Pikafish 50k (xqnn-2: 25,9%); kiểm lại 5v4, 6v5 của thang (g37: 92,9%, 75,8%, tổng 1909).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 109/3/8 | 92,1% | 0.94 / 0.90 | Cần thêm ván, sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 70/39/11 | 74,6% | 0.78 / 0.71 | Cần thêm ván, sơ bộ |

### Đợt g40-xqnn4 (2026-11-30)

Mạng cờ tướng vòng 4 xqnn-4 (nhãn 16000 nút, 7,26 triệu thế từ 9/20 máy kịp xong; sai số kiểm định 0,0102), nay là mạng đi kèm. A/B so xqnn-3 (cùng 1 s, cùng 50k nút); Pikafish 50k (xqnn-3: 26,6%); kiểm 5v4, 6v5 (g38: 92,1%, 74,6%).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 116/1/3 | 97,1% | 0.98 / 0.96 | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 86/24/10 | 81,7% | 0.90 / 0.73 | Đạt, sơ bộ |

### Đợt g41-xqnn5 (2026-11-30)

Mạng cờ tướng xqnn-5 (gộp dữ liệu xqnn-3 + xqnn-4: 24,6 triệu thế, val 0,0116), nay là mạng đi kèm. A/B so xqnn-3 (cùng 1 s, cùng 50k nút); Pikafish 50k (xqnn-3: 26,6%); kiểm 5v4, 6v5.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 109/1/10 | 91,2% | 0.95 / 0.88 | Cần thêm ván, sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 79/30/11 | 78,3% | 0.81 / 0.76 | Đạt, sơ bộ |

### Đợt g42-xqnn6w (2026-11-30)

Mạng cờ tướng xqnn-6w (lớp ẩn 256, dữ liệu gộp 24,6 triệu thế, val 0,0112; xqnn-5 0,0116), nay là mạng đi kèm. Mạng to gấp đôi nên chậm hơn: A/B so xqnn-5 (cùng 1 s, cùng 2 s, cùng 50k nút); Pikafish 50k (xqnn-5: 28,4%); kiểm 5v4, 6v5.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 113/1/6 | 94,6% | 0.97 / 0.92 | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 78/27/15 | 76,2% | 0.79 / 0.73 | Đạt, sơ bộ |

### Đợt g43-xqnn6d (2026-11-30)

Mạng cờ tướng xqnn-6d (lớp ẩn 128, 31,6 triệu thế: dữ liệu xqnn-3 + xqnn-4 + 7 triệu thế mới tự đấu bằng xqnn-5), nay là mạng đi kèm. A/B so xqnn-5 (cùng 1 s, cùng 50k nút); Pikafish 50k (xqnn-5: 28,4%); kiểm 5v4, 6v5.

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 111/1/8 | 92,9% | 0.97 / 0.89 | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 79/29/12 | 77,9% | 0.82 / 0.73 | Đạt, sơ bộ |

### Đợt g45-xqnn7s (2026-12-02)

Mạng đi kèm đổi sang xqnn-7s (lớp ẩn 64; g44 cùng thời gian +32 so xqnn-6d). Pikafish 50k (xqnn-6d: 26,3%); kiểm thang 5v4, 6v5 (mạng nhanh hơn nên TĐ/SV mạnh lên).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 110/2/8 | 92,5% | 0.96 / 0.89 | Cần thêm ván, sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 73/30/17 | 73,3% | 0.77 / 0.70 | Cần thêm ván, sơ bộ |

### Đợt g52-xqnn15-ladder (2026-12-05)

Mạng đi kèm đổi xqnn-7s -> xqnn-15 (g51: 34,1% so 28,3% trước Pikafish 50k; xqnn-14 gộp g50+g51 33,8%). Đo lại thang cờ tướng ở hai cặp dùng mạng: 5v4 và 6v5 (g45 với 7s: 92,5% và 73,3%, tổng 1874).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Thách đấu vs Cao thủ | 2000 ms | 120 | 114/0/6 | 95,0% | 0.98 / 0.92 | Không đạt (hai cấp quá xa), sơ bộ |
| Siêu việt vs Thách đấu | 2000 ms | 120 | 73/35/12 | 75,4% | 0.82 / 0.69 | Cần thêm ván, sơ bộ |

### Đợt r1 (2026-11-27)

Đợt 1, cấu hình 7 cấp ban đầu (commit 918e36c, trước khi chỉnh). Siêu việt chạy botMillis ÷ 8 trên PC. Wall Go cặp Siêu việt vs Thách đấu, cờ tướng các cặp trên và cờ vua chưa chạy (dừng sớm để chạy đợt 2). LƯU Ý: tiến trình đợt 1 không dừng hẳn và chạy chồng lên đợt 2, nên các dòng cờ tướng của đợt này đo khi CPU quá tải (Siêu việt bị thiệt).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Trung bình vs Dễ | 1125 ms | 100 | 100/0/0 | 100,0% | 1.00 / 1.00 | Không đạt (hai cấp quá xa), sơ bộ |
| Khá vs Trung bình | 1125 ms | 100 | 93/1/6 | 93,5% | 0.95 / 0.92 | Đạt, sơ bộ |

### Đợt r2 (2026-11-27)

Đợt 2, cấu hình đã chỉnh sau đợt 1 (Siêu việt nghĩ lâu hơn). Siêu việt chạy botMillis ÷ 4 trên PC (k = 4 giả định). LƯU Ý: cả đợt chạy chồng với tiến trình đợt 1 chưa dừng (22 tiến trình trên 12 luồng): các cấp giới hạn theo nút không bị ảnh hưởng, nhưng Siêu việt (giới hạn theo thời gian) chỉ được khoảng nửa sức tính, nên các cặp Siêu việt vs Thách đấu bị đánh giá thấp. Cờ tướng chưa xong, cờ vua chưa chạy (dừng để viết lại engine).

| Cặp | Thời gian Siêu việt (PC) | Số ván | Thắng/Hòa/Thua | Tỉ lệ điểm | Đi trước / đi sau | Kết luận |
|---|---|---|---|---|---|---|
| Trung bình vs Dễ | 2000 ms | 100 | 100/0/0 | 100,0% | 1.00 / 1.00 | Không đạt (hai cấp quá xa), sơ bộ |
| Khá vs Trung bình | 2000 ms | 100 | 93/1/6 | 93,5% | 0.95 / 0.92 | Đạt, sơ bộ |

