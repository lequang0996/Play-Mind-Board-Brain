# Lộ trình: đang làm, đang chờ, sắp làm

Cập nhật lần cuối: 3/12/2026. Chi tiết số đo xem `docs/BOT_GUIDE.md` mục 13.

## Đang làm

- 3/12: người dùng hỏi phòng chơi qua QR trên Firebase có được xóa không. App xóa phòng khi khách vào / chủ phòng hủy / kết nối hỏng; chỉ sót khi app bị tắt hẳn lúc chờ khách. Thêm workflow **Firebase cleanup** (`firebase-cleanup.yml`, `tools/firebase_cleanup.py`): mỗi ngày 1 lần (người dùng yêu cầu) xóa phòng cũ hơn 60 phút, dùng secret `FIREBASE_SA_JSON` (service account, vai trò Firebase Realtime Database Admin; hướng dẫn ở DEVELOPER.md). Secret đã tạo 3/12. Chính sách quyền riêng tư (EN + VI) nay ghi rõ trạm chuyển mã Firebase, cập nhật 3/12/2026.
- 3/12: phát hiện `PLAY_LICENSE_KEY`, `PLAY_CERT_SHA256`, `SIGNAL_DB_URL` nằm ở **Secrets** nhưng build.yml chỉ đọc `vars.` -> các bản build trước bỏ qua kiểm tra chữ ký giao dịch mua và chữ ký app (trạm Firebase vẫn chạy nhờ địa chỉ mặc định). Sửa: đọc `vars.X || secrets.X`, kiểm tra định dạng (SHA-256 64 hex, khóa RSA base64) và dừng build nếu sai.
- **Vòng 11** (3/12): xqnn-11 (64) trên 24,9 triệu thế khác nhau (vòng 9 + dữ liệu mới hạt giống theo run_number; 1/40 phần sinh dữ liệu bị hủy do quá giờ, không ảnh hưởng). **g48** xong: xqnn-11 so 7s −30 (1 s, 432 ván, S 0,457) / −53 (2 s, 240 ván, S 0,425) -> giữ xqnn-7s. Gần 25 triệu thế vẫn thua mạng 7s (học trên 31,6 triệu): vòng sau cần nhiều dữ liệu hơn 7s (gộp vòng 9 + 11 + dữ liệu mới, ≥ 35 triệu thế).
- 3/12: người dùng: **APK release dùng quảng cáo thử, AAB dùng quảng cáo thật**. build.yml build riêng: AAB (`bundleRelease`, ID thật, REQUIRE_REAL_ADS) rồi APK (`assembleRelease`, không truyền ADMOB_* -> ID thử của Google, nhãn "Test Ad"); bước "Check ad IDs" đọc manifest đã biên dịch (APK phải có ID thử, AAB không được có). Artifact APK đổi tên `playmind-release-apk-test-ads`. Build 502f623: bước kiểm ID qua; crash check báo ANR trong `AdActivity` (WebView quảng cáo trên máy ảo GPU phần mềm, tải 23, launcher cũng ANR). Sửa `crash_check.sh` (741fe27): ANR chỉ trong AdActivity là cảnh báo; crash và ANR ở màn hình app vẫn là lỗi. Build 741fe27 xanh (kiểm ID đúng, crash check không thấy lỗi). BlueStacks (APK 741fe27): quảng cáo mở app, biểu ngữ và có thưởng đều hiện nhãn "Test Ad"; xem hết quảng cáo có thưởng +1 kim cương, còn 3/5 lượt; vào ván cờ tướng, rời ván không lỗi.
- 3/12: menu trang chủ thêm **Đánh giá ứng dụng** (`ads/AppReview.kt`, Play In-App Review 2.0.2): lần đầu hiện hộp đánh giá mặc định của Google Play ngay trong app; từ lần bấm sau (Google giới hạn số lần hiện hộp và không báo có hiện hay không) hoặc khi Play lỗi thì mở trang app trên Play. Hộp chỉ hiện với bản cài từ Google Play (bản tải từ GitHub không hiện). Build 1003f26: crash check bắt app chết native trong WebView (Chromium, AdMob) trên máy ảo CI; build lại 9e39e38 (cùng mã, thêm log WebView + logcat đầy đủ) qua -> lỗi máy ảo chập chờn. **Thử trên BlueStacks (Android 11, WebView 131)**: mở app 3 lần không crash, quảng cáo mở app hiện (quảng cáo THẬT, BlueStacks không được AdMob coi là máy thử -> không dùng monkey, không bấm vào quảng cáo), Đánh giá: lần 1 không hiện (không cài từ Play), lần 2 mở Play; màn hướng dẫn và màn chơi chụp màn hình ra rỗng (FLAG_SECURE đúng); rời ván có hỏi, không crash. Thấy và sửa: thẻ game cắt số người thành "2-" cạnh nhãn miễn phí -> chuyển lên góc ảnh (1a77f99, build qua, đã xem trên BlueStacks: hiện đủ "2-8").
- 3/12: người dùng: mục Yêu thích ở trang chủ phải có khung như mục Trí tuệ; Thống kê từng game chi tiết hơn (thắng/thua và thời gian chơi theo từng cấp, tổng thời gian từng game và tất cả game). Đã làm: `SectionFrame` dùng chung (họa tiết trái tim cho Yêu thích, thẻ `GameTile`, Xem thêm); ví ghi thêm `detail` ("game|cấp" -> thắng, thua, hòa, mili giây; cấp 0-6, -2 với bạn bè, -1 không chia cấp; Sudoku / Ma phương lấy đồng hồ của đề), màn Thống kê có tổng thời gian, chạm game mở bảng theo cấp (ván cũ trước bản này hiện "chưa ghi cấp"). Build f648f27 qua (cả crash check); chưa xem trên máy thật.
- 3/12: người dùng yêu cầu nâng **Gradle lên bản mới nhất** và bật **R8 tối ưu**. Đã nâng Gradle 8.14.3 → 9.9.3 (mới nhất ngày 27/11, người dùng ghi 9.8.2), AGP 8.11.1 → 9.5.3 (Kotlin tích hợp sẵn, bỏ plugin `kotlin-android`), Kotlin 2.2.0 → 2.5.0; mọi workflow dùng 9.9.3. `gradle.properties` ghi rõ `android.enableR8.fullMode=true` và `android.r8.optimizedResourceShrinking=true`. Core + SelfCheck qua trên máy. Build đầu (1302440) bị crash check bắt app chết lúc mở: R8 strict full mode của AGP 9 bỏ hàm dựng `WorkDatabase_Impl` (WorkManager, do AdMob kéo vào) -> thêm luật giữ hàm dựng Room/Worker/InputMerger vào `proguard-rules.pro`. Build 7a5f567 qua cả crash check; chưa thử máy thật.
- Yêu cầu 2/12: (1) **quảng cáo có thưởng** `ADMOB_REWARDED` (người dùng đã tạo trong GitHub Secrets): thẻ ở trang chủ dưới két kim cương, mỗi lần xem xong +1 kim cương, tối đa 5 lần/ngày (sang ngày lúc 0 giờ theo `WalletRepo.today()`), ẩn với gói năm; chuỗi 8 ngôn ngữ, chính sách quyền riêng tư, MONETIZATION, kiểm ID trong build.yml. (2) **Giao diện Cao thấp theo ảnh bộ bài thật**: thẻ trắng có mặt cắt chéo, số chữ có chân mạ kim loại (vàng / bạc / đồng / đen), mọi dấu và √ màu đỏ, mặt sau đen hoa văn xoáy trắng có vòng tròn giữa, bàn gỗ. Build CI qua (0a04168); chưa xem trên máy thật.
- 3/12: người dùng báo mở app không thấy quảng cáo. Sửa: tải lỗi thì tự thử lại (30 s → 10 phút; banner 60 s), quảng cáo mở app lần đầu chờ tới 10 giây (trước 5 giây), ghi lỗi vào log `PlayMindAds` và hiện mã lỗi AdMob trên thẻ quảng cáo có thưởng; TROUBLESHOOTING 2.7. Nghi chính: AdMob trả "No fill" (mã 3) vì app chưa lên Play / chưa được duyệt. Chờ người dùng báo mã lỗi.
- 3/12 (tiếp): người dùng báo quảng cáo mở app không bao giờ hiện khi mở app từ đầu, chỉ hiện khi để nền ≥ 5 giây rồi mở lại (quảng cáo tải chậm hơn cửa sổ chờ 5 giây). Sửa: tải sớm từ Application.onCreate (`ads.preload()`), màn chờ `AdSplash` khi mở app từ đầu, đợi quảng cáo tối đa 7 giây (hiện ngay khi tải xong; tải lỗi hoặc hết giờ thì vào trang chủ); không có màn chờ với gói tháng/năm.
- **g43** (1/12): xqnn-6d so xqnn-5 cùng 1 s **+22** (53,1%, 432 ván), cùng 50k nút +23 (53,2%); gộp 648 ván ~53% -> giữ xqnn-6d làm mạng đi kèm. Pikafish 50k 26,3% (0 thắng 84 hòa). Thang 5v4 92,9%, 6v5 77,9% (+219), đạt.
- **Kết luận sau 6 vòng mạng:** Pikafish 50k đứng ở 26-28% (xqnn-2 → xqnn-6d), mỗi vòng chỉ +20-60 Elo trong nội bộ, không chuyển thành điểm trước Pikafish (luôn 0 thắng, chỉ hòa lặp). Thêm dữ liệu hay mạng to hơn không đủ; cần tăng sức tìm kiếm (tốc độ nút/giây, cắt tỉa, mở rộng) mới thu hẹp được ~170 Elo còn thiếu.
- Tăng tốc (1/12): thêm `speed` vào bench (nút/giây, độ sâu). Trên máy: thủ công 383k nút/giây, mạng 128 chỉ 143k (độ sâu −1,7). Bộ tích lũy lười theo tầng (đi quân chỉ đánh dấu, cộng dồn khi cần đánh giá; đi lùi không tốn): 152k (+6%), SelfCheck so khớp với tính lại từ đầu. Lượt thuận (2×128 → 32) là phần tốn nhất vì gần như nút nào cũng được đánh giá. Vòng 7: mạng nhỏ hơn `xqnn-7s` (64), `xqnn-7m` (96) trên dữ liệu 31,6 triệu thế; A/B cùng thời gian so xqnn-6d.
- Yêu cầu 30/11 (ảnh luật): **Công thức cao thấp** đổi luật (người dùng chốt 30/11): trận 5 ván bài, nhiều chip nhất thắng; vòng 1: + − ÷, 1 thẻ úp + 1 thẻ số ngửa, cược; vòng 2, 3: mỗi vòng 1 thẻ ngửa rồi cược (√: giữ √, nhận 1 thẻ số; ×: giữ ×, nhận 1 thẻ số, bỏ + hoặc −, không bỏ ÷; cả √ và ×: bỏ ×); sau vòng 3 chọn cửa và lập biểu thức (4 số, đúng 3 dấu, bắt buộc dùng hết √, mỗi √ một số); vòng 4 lật bài; mức cược không vượt người ít chip nhất. Bàn làm lại (lưới ghế đều nhau, 3 cỡ chữ thống nhất). **Lục giác trí nhớ**: 3 vòng, hòa là hòa, đối thủ máy có tên ngẫu nhiên. Hướng dẫn 8 ngôn ngữ đã sửa. Build #141 qua. **g39 xong: cả hai đạt** — Cao thấp 6 cặp kề 57,0–64,0%, đều có ý nghĩa, ×8 48,4%; Lục giác 6 cặp 65,7–82,8%, Siêu việt 43,8% trước bot tham chiếu. Không cần chỉnh cấp.
- Sudoku **mỗi ngày một đề** (người dùng chọn 30/11): đề cố định theo ngày (`SudokuGame.daily`), lưu tiến độ, thoát ra không tính thua, xong thì chờ 0 giờ hôm sau; bỏ nút "Chơi lại". Mốc ngày mới của mọi game và điểm danh là 0 giờ theo giờ máy (`WalletRepo.today()`), đã đúng sẵn.
- g38 xong (30/11): **xqnn-3** so xqnn-2 cùng 1 s **+64** (59,1%, 432 ván, có ý nghĩa), cùng 50k nút −16 -> giữ xqnn-3. Pikafish 50k: 26,6% (0 thắng, 85 hòa) — gần như không đổi so với xqnn-2. Thang: 5v4 92,1%, 6v5 74,6%, tổng **1876**, đạt.
- Vòng 4 `xqnn-4` (30/11): nhãn 16000 nút nhưng chỉ 9/20 máy kịp (7,26 triệu thế). **g40: so xqnn-3 −76 (cùng 1 s, 432 ván), −115 (cùng 50k nút)** -> bỏ, trả lại xqnn-3. Pikafish 50k 28,1% (0 thắng, 90 hòa; nhiễu so 26,6%). Thang 5v4 97,1%, 6v5 81,7% (với xqnn-4).
- Vòng 5 `xqnn-5`: gộp dữ liệu xqnn-3 + xqnn-4 (~25 triệu thế), không sinh mới (nn.yml thêm `reuse=`, `shards=0`). Dữ liệu cũ hết hạn 3/12. **Xong** (30/11): 24,6 triệu thế, val 0,0116; đã thành mạng đi kèm; g41 A/B so xqnn-3, Pikafish 50k.
- **g41** (30/11): xqnn-5 so xqnn-3 **+33** (54,7%, 432 ván, có ý nghĩa), cùng 50k nút −2 -> giữ xqnn-5. Pikafish 50k **28,4%** (1 thắng, 89 hòa). Thang 5v4 91,2%, 6v5 78,3% (+223) -> tổng ~1890, đạt.
- Vòng 6 lần 1 (30/11) hỏng: cả hai job huấn luyện bị dừng vì hết bộ nhớ (script đổi toàn bộ dữ liệu sang int64, 12-16 GB) -> sửa `train_xiangqi.py` đổi theo lô; chạy lại, xqnn-6d dùng lại dữ liệu mới đã sinh (hết hạn 3/12).
- Vòng 6 lần 2 (30/11): **xqnn-6w xong** (lớp ẩn 256, val 0,0112 so 0,0116 của xqnn-5 cùng dữ liệu), nay là mạng đi kèm; g42 A/B so xqnn-5 (1 s, 2 s, 50k nút), Pikafish 50k. xqnn-6d huấn luyện xong nhưng commit xung đột ở xiangqi.bin nên mất -> nn.yml sửa (`-X theirs`, lưu artifact `nnresult-<tag>`), chạy lại xqnn-6d. Nếu xqnn-6w kém: chép `tools/nn/results/xqnn-5.bin` về `core/src/main/resources/nn/xiangqi.bin`.
- **g42** (30/11): xqnn-6w so xqnn-5 cùng 1 s **−99**, cùng 2 s **−124**, cùng 50k nút +13 (không có ý nghĩa) -> mạng to gấp đôi chậm hơn nhiều mà đánh giá chỉ nhỉnh hơn chút; bỏ, trả lại xqnn-5. Pikafish 50k 26,3%. Kết luận: tốc độ quan trọng hơn độ chính xác của mạng; giữ lớp ẩn 128.
- Lỗi giao diện (báo cáo test 30/11, cờ vây trên máy hẹp/chữ to): thanh người chơi bị chữ xếp dọc, ép bàn cờ nhỏ. Đã sửa `PlayerBar` (thông tin phụ và trạng thái chuyển vào cột tên, mỗi dòng 1 dòng); chờ build CI và tester xác nhận.
- g37 xong (30/11): thang cờ tướng với mạng ở TĐ/SV: 5v4 92,9%, 6v5 75,8%; Dễ đổi p0.8 -> tổng **1909**, đạt.
- g36 xong (30/11): mạng **xqnn-2** so xqnn-1 cùng 1 s **+226** (78,6%, 432 ván), cùng 50k nút +178; so đánh giá thủ công cùng 1 s **+182** (74,1%). Trước Pikafish 50k: **25,9%** (160 ván, 0 thắng 83 hòa; xqnn-1 21,9%, thủ công 15%). -> **Bật mạng mặc định** cho Thách đấu và Siêu việt (`pm.xiangqi.nnmin`, mặc định 5; `pm.xq.nn=0` để tắt; spec bench `hand` = thủ công).
- g35 xong (30/11): **Quoridor đạt** với mạng ở Thách đấu, Siêu việt và Dễ p0.9 (tổng 1952; ×8 35,2%).
- g34 xong (30/11): **Wall Go đạt** (tổng 1946; ×8 ở 4 s 32,1% / 360 ván). Quoridor bật mạng mọi cấp làm thang hẹp còn 1438 (các cấp nhiễu chỉnh theo thang điểm thủ công) -> nay chỉ Thách đấu và Siêu việt dùng mạng (`pm.quoridor.nnmin`, mặc định 5); ×8 có mạng 35,2%.
- g32 xong (29/11):
  - Cờ vây: Dễ b10 8 lượt -> TB-Dễ 90,3% (+387); tổng ~1764, **đạt** (1727-2027). Đã chốt vào `KataLevels`. (b6 40 lượt: 98,6%, quá xa.)
  - Wall Go: Dễ p0.95 quá yếu (TB-Dễ 99%). Năm cặp trên của phương án C cộng 1390 Elo; đã chốt C với Dễ p0.9 x550 (ước TB-Dễ ~94%, tổng ~1880), **chờ kiểm lại**. ×8 ở 2 s: 23,9% (420 ván) -> không đạt ở 2 s; ở 4 s 33,3% (g30, 240 ván). App cho Siêu việt 7 s, nên nghiệm thu ×8 ở 4 s với thêm ván.
- Cờ tướng, mục tiêu mới (29/11): Siêu việt ngang **Pikafish 50.000 nút**.
  - **Mạng nơ-ron nhỏ tự làm** (người dùng đồng ý 29/11, cho cờ tướng, Quoridor, Wall Go): kiểu NNUE 1260 → 128 → 32 → 1, cập nhật tăng dần trong `XiangqiEngine`, mạng ở `core/src/main/resources/nn/xiangqi.bin`. Workflow `nn.yml` (yêu cầu `tools/nn/request.txt`): 20 máy × 4000 ván tự đấu ở 8000 nút/nước, huấn luyện PyTorch 30 vòng. Đợt đầu `xqnn-1` **xong** (6,0 triệu thế, sai số kiểm định 0,0128). Thử trên máy: cùng số nút thì mạng ngang hoặc hơn đánh giá thủ công, nhưng engine chậm 3,2 lần nên thua khi cùng thời gian. Đã tăng tốc (lớp 1 thưa, trọng số chuyển vị, bộ tích lũy int): còn chậm ~2 lần. Đã sửa lỗi bộ nhớ tạm dùng chung giữa các luồng. Thêm `-Dpm.xq.nn=1` để đo.
  - Quoridor và Wall Go: mạng chung `SmallNet` (đặc trưng nhị phân → 64 → 32 → 1; Quoridor 374 đặc trưng gồm vị trí quân, tường, số tường còn, đường về đích; Wall Go 247 đặc trưng gồm quân, tường, chênh lệch lãnh thổ ước tính). Đợt `qnn-1` (636 nghìn thế, sai số kiểm định 0,0179) và `wgnn-1` (611 nghìn thế, 0,0303) **xong**; A/B so thủ công trong g33 (cùng 2 s và cùng số nút).
  - g33 xong (29/11): bản mạng xqnn-1 trước Pikafish 50k **21,9%** (80 ván; thủ công 15%). Quoridor mạng qnn-1 so thủ công: cùng 2 s **+120** (66,7%, 216 ván, có ý nghĩa), cùng 20k nút +3 -> **đã bật mặc định** (2 người; `-Dpm.quoridor.nn=0` để tắt). Wall Go wgnn-1: +6 (2 s), +16 (2000 nút), không có ý nghĩa -> chưa bật.
  - g31 xong: bản thủ công trước Pikafish 50k nút chỉ **15%** (−301 Elo). A/B mạng xqnn-1 so thủ công: cùng 1 s **+19** (52,8%, chưa có ý nghĩa), cùng 50k nút **+148** (70,1%). Dòng gauge bản mạng lỗi khởi tạo (gán mạng trước khi mảng `evKey` được tạo) -> đã sửa, đo lại trong g33 (`g33-nn`, kèm A/B mạng Quoridor, Wall Go).
  - Vòng 2 `xqnn-2` **xong** (30/11): 17 triệu thế tự đấu bằng xqnn-1, sai số kiểm định 0,0123 (xqnn-1: 0,0128); nay là mạng đi kèm. g36 (`g36-xqnn2`): A/B so xqnn-1 (spec `nn:xqnn-1`) và so thủ công, đo so Pikafish 50k.
  - Tinh chỉnh Texel `xiangqi-t3`: đã hủy giữa chừng (29/11) vì Siêu việt chuyển sang mạng nơ-ron; nhường máy cho huấn luyện mạng.

- 3/12 (yêu cầu theo ảnh): ô chọn số người (Cao thấp 2-8) chỉ ghi số, tiêu đề ghi số đã chọn, chữ không xuống dòng; cửa hàng ghi đủ quyền lợi gói (thêm chơi với bạn miễn phí, điểm danh +4, yêu thích, thống kê); menu trang chủ thêm **Yêu thích** và **Thống kê** dưới Cửa hàng (gói miễn phí: biểu tượng khóa, bấm hiện lời mời mua gói); màn **Thống kê** mới (tổng ván, thắng/thua/hòa, tỉ lệ thắng, chuỗi điểm danh; từng game: thanh tỉ lệ, chuỗi thắng, cấp đã mở) dùng `WalletState.stats` có sẵn; thẻ Cao thấp: giữ 4 màu kim loại (vàng / bạc / đồng / đá: thứ tự phân thắng khi bằng điểm), bạc làm đậm cho dễ nhìn, số đậm, nền trắng trơn (bỏ bóng chìm, mặt cắt chéo, khung trong). Chờ build; chưa xem trên máy thật.

- 3/12: chặn chụp / quay màn hình ở màn hướng dẫn và luật chơi (Screen.Guide, gồm hướng dẫn từng game) bằng FLAG_SECURE, cùng chỗ với màn chơi (AppRoot). Crash check: bản 376b568 trên máy ảo không còn chạy sau 20 giây (không có crash Java, chưa có log native); bản 281ac9f qua hết (mở app, 400 thao tác ngẫu nhiên, mở lại từ nền) -> nghi do máy ảo chập chờn; nay đã bắt cả crash native và tải log nếu lặp lại.

## Đang chờ

- **g44** (1/12): mạng nhỏ thắng khi cùng thời gian: xqnn-7s (64) so xqnn-6d +32 (1 s, 432 ván) / +32 (2 s); xqnn-7m (96) +38 / +26 -> **mạng đi kèm đổi sang xqnn-7s** (nhanh hơn, hợp điện thoại).
- **g45** (3/12): xqnn-7s trước Pikafish 50k **27,5%** (1 thắng 86 hòa 73 thua, ván thắng đầu tiên); thang 5v4 92,5%, 6v5 73,3% -> tổng Dễ→SV 1874 (trong 1727–2027); 7s so 7m +4 (hòa) -> giữ 7s.
- Vòng 8 xong: xqnn-8a (32) val 0,01304, xqnn-8b (48) 0,01273 (7s: 0,01248); trên máy chỉ nhanh hơn 7s ~10–25%.
- **g46** (3/12): cùng thời gian, 8a so 7s −10 (1 s) / +22 (2 s), 8b so 7s +6: đều trong sai số -> thu nhỏ mạng hết tác dụng, giữ xqnn-7s.
- Dữ liệu cũ (xqnn-3/4/6d) hết hạn 3/12; dữ liệu NN giờ lưu 30 ngày để gộp các vòng sau.
- Vòng 9 xong (2/12): `xqnn-9` (64) trên 12,98 triệu thế mới (40 máy, bot tự đánh bằng mạng 7s, 8000 nút).
- **g47** (3/12): xqnn-9 so 7s −49 (1 s) / −26 (2 s): 13 triệu thế không đủ (7s học trên 31,6 triệu) -> giữ 7s.
- Vòng 10 hỏng (3/12): 320 tệp nhưng chỉ 12,98 triệu thế khác nhau, đúng bằng vòng 9. Hạt giống sinh dữ liệu cố định (`shard*10+k+7001`) + cùng mạng 7s -> đánh lại y hệt. Sửa: hạt giống cộng `run_number*1000`. Mạng đi kèm không bị ghi đè (bundle=1 có tác dụng).
- Vòng 11 xong: `xqnn-11` (64) trên 24,9 triệu thế (vòng 9 + 40 máy mới), val 0,01390; g48 thua 7s -> giữ 7s.
- Theo dõi CI bằng `sh tools/waitrun.sh <workflow> <sha> [nhãn]`: luôn kết thúc bằng KẾT QUẢ hoặc LỖI (không thấy run 30 phút, gh lỗi liên tục, quá 20 giờ). Bản cũ treo im lặng khi không tìm được run.

## Sắp làm

1. Khi `xqnn-4` xong: A/B so xqnn-3 (`nn:xqnn-3`), Pikafish 50k, kiểm 5v4/6v5. Trước Pikafish 50k bot chỉ hòa (0 thắng): nếu vòng 4 vẫn ~26% thì thử hướng khác: lớp ẩn 256, tìm kiếm sâu hơn (tăng tốc suy luận), chống hòa lặp khi đang hơn.
2. Wall Go (đã đạt): mạng wgnn-1 không hơn (g33: +6 cùng 2 s, +16 cùng nút) -> vòng 2 cần nhiều dữ liệu hơn hoặc đặc trưng tốt hơn; chưa bật.
2b. Cờ tướng (mục tiêu Pikafish 50k nút): mạng mạnh hơn khi cùng số nút nhưng chậm ~2 lần -> tăng tốc thêm (cập nhật bộ tích lũy lười, chỉ tính khi cần đánh giá), mạng vòng 2; bật mặc định khi A/B cùng thời gian có ý nghĩa. Hướng thủ công dự phòng: thêm đặc trưng đánh giá an toàn tướng (pháo, mã, xe nhắm cung), tinh chỉnh lại (t4), dò tham số tìm kiếm; đo lại với Pikafish 50k sau mỗi bước.
3. Build trên CI, push.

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
| Lục giác trí nhớ | **Đạt** (g39, luật 3 vòng): đấu bot tham chiếu 43,8% | — |
| Công thức cao thấp | **Đạt** chuẩn game may rủi (g39, luật 4 vòng): 6 cặp kề đều > 50% có ý nghĩa, ×8 48,4% | — |
| Quoridor | Tổng 1952 (g35), ×8 35,2% (g34); mạng qnn-1 ở Thách đấu, Siêu việt | **Đạt** |
| Cờ tướng | Thang 7 cấp đạt (1878). Siêu việt ≈ Pikafish 2000 nút (51%, 1 luồng, 2 s); 40k nút chỉ 22,5% | Mục tiêu mới: ngang Pikafish 50k nút. Trước Pikafish 50k: thủ công 15%, xqnn-1 21,9%, xqnn-2 25,9% (g36); Thang 1876 (g38, mạng xqnn-3 ở TĐ/SV). Pikafish 50k: 26,6%. Chờ xqnn-4 |
| Cờ vây | Dễ b10 8 lượt (g32): TB-Dễ 90,3%; tổng ~1764 | **Đạt** |
| Wall Go | Tổng 1946, ×8 ở 4 s 32,1% (g34) | **Đạt** |
| Cờ cối xay | **Đạt** (g30): tổng ~1931, ×8 33,3% | — |
| Lãnh địa đồng cỏ | **Đạt** chuẩn may rủi (g30): 6 cặp kề đều > 50% có ý nghĩa | — |
