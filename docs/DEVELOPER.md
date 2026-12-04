# Hướng dẫn cho nhà phát triển / Developer guide

Ứng dụng: **Play Mind: Board & Brain** · `applicationId = com.fws.playmind` · targetSdk 36 · minSdk 24
Kotlin + Jetpack Compose · module `:core` (luật cờ + AI, Kotlin thuần, có kiểm thử) và `:app`.

## 1. Đẩy lên GitHub và tự động build

```bash
git init && git add . && git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/<tên-bạn>/PlayMind.git
git push -u origin main
```

Mỗi lần push lên `main` (và mỗi pull request), workflow **Build** (`.github/workflows/build.yml`) sẽ:
1. Chạy `gradle :core:selfCheck` (perft cờ vua/cờ tướng, chiếu hết, hòa, caro...).
2. Build `assembleDebug`.
3. Build `bundleRelease` + `assembleRelease` với **R8 bật** (`isMinifyEnabled` + `isShrinkResources`).
4. Tải Artifacts (APK debug, AAB/APK release, `mapping.txt`, native debug symbols) với **`retention-days: 1`**, nghĩa là **Artifacts tự động bị xóa sau 1 ngày**.

> Muốn áp dụng 1 ngày cho cả repo: *Settings → Actions → General → Artifact and log retention → 1 day*.
> Dự án không kèm `gradle-wrapper.jar`; CI dùng `gradle/actions/setup-gradle` với Gradle 9.9.3 (AGP 9.5.3, Kotlin 2.5.0). Muốn build cục bộ: cài Gradle rồi chạy `gradle wrapper`.

### Ký bản release (bắt buộc để upload lên Play)
```bash
keytool -genkeypair -v -keystore release.jks -alias playmind -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks     # macOS: base64 -i release.jks
```
Thêm vào *Settings → Secrets and variables → Actions → Secrets*: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. **Không commit file .jks.** Nên bật *Play App Signing* khi tạo app trên Play Console.

### ID AdMob thật
Mặc định dùng **ID thử nghiệm của Google** (an toàn khi phát triển). Trước khi phát hành, thêm `ADMOB_APP_ID` (dạng `ca-app-pub-xxx~yyy`), `ADMOB_BANNER` và `ADMOB_APP_OPEN` (dạng `ca-app-pub-xxx/yyy`) vào tab **Variables** (hoặc **Secrets**). App dùng banner, quảng cáo mở app và quảng cáo có thưởng (`ADMOB_REWARDED`). Workflow `Build` sẽ **dừng** nếu thiếu ID thật hoặc còn ID thử nghiệm. **AAB release (`playmind-release-aab`, tải lên Google Play) dùng ID thật; APK release (`playmind-release-apk-test-ads`) cố ý dùng ID thử** (quảng cáo có nhãn "Test Ad") để cài thử trên máy, BlueStacks và crash check mà không có click thật; bước *Check ad IDs* kiểm tra cả hai. Không bấm vào quảng cáo thật của chính mình.

### Trạm chuyển mã chơi qua internet (Firebase)
Chế độ chơi qua internet nối thẳng hai máy bằng WebRTC. Firebase Realtime Database chỉ dùng để chuyển gói kết nối (offer / answer) khi quét QR `PM2.<mã>`: chủ phòng ghi `rooms/<mã>` (gói kết nối + mốc thời gian `t`), khách ghi `rooms/<mã>/a`. Nước đi, tên người chơi, kết quả **không** đi qua Firebase.

* **Cài đặt:** tạo Realtime Database, dán luật [`firebase-rules.json`](firebase-rules.json) (tab *Rules*), đặt `SIGNAL_DB_URL` = địa chỉ database (tab **Variables** hoặc **Secrets**; trống thì dùng địa chỉ mặc định trong `app/build.gradle.kts`). Không đặt thì app dùng cách trao đổi mã hai chiều (`PM1`).
* **App tự xóa phòng** khi khách đã vào (chủ phòng xóa ngay sau khi đọc answer), khi chủ phòng hủy / thoát / tạo phòng mới, hoặc khi kết nối hỏng.
* **Phòng bị bỏ lại** khi app bị tắt hẳn (hết pin, mất mạng, hệ thống giết app) đúng lúc đang chờ khách. Firebase không tự xóa theo thời gian, nên workflow **Firebase cleanup** (`.github/workflows/firebase-cleanup.yml`, `tools/firebase_cleanup.py`) chạy mỗi ngày 1 lần (2:17 sáng giờ Việt Nam), xóa phòng cũ hơn 60 phút. App không làm được việc này vì luật database cấm liệt kê danh sách phòng.

Tạo khóa cho workflow dọn phòng (secret `FIREBASE_SA_JSON`), nên dùng tài khoản riêng chỉ có quyền Realtime Database:
1. Mở https://console.cloud.google.com, chọn đúng dự án Firebase của app.
2. *IAM & Admin → Service Accounts → Create service account*: tên `rtdb-cleanup` → *Create and continue*.
3. *Grant this service account access*: chọn vai trò **Firebase Realtime Database Admin** → *Continue* → *Done*.
4. Bấm vào tài khoản vừa tạo → tab *Keys* → *Add key → Create new key → JSON* → tải về một tệp `.json`.
5. GitHub → *Settings → Secrets and variables → Actions → Secrets → New repository secret*: tên `FIREBASE_SA_JSON`, giá trị = **toàn bộ nội dung** tệp JSON. Lưu xong thì xóa tệp trên máy (đừng commit).
6. *Actions → Firebase cleanup → Run workflow* (tích *Chỉ đếm, không xóa* để thử trước). Kết quả ghi ở phần tóm tắt của lần chạy.

Cách nhanh hơn nhưng quyền rộng hơn: Firebase Console → ⚙ *Project settings → Service accounts → Generate new private key* (tài khoản `firebase-adminsdk`, có quyền quản trị cả dự án).

## 2. GitHub Pages (hosting privacy policy)
*Settings → Pages → Build and deployment → Deploy from a branch → `main` / `/docs`*.
Địa chỉ sẽ là `https://<tên-bạn>.github.io/PlayMind/privacy-policy.html`. Dán URL này vào Play Console (*App content → Privacy policy*) và đặt biến `PRIVACY_URL` (Variables) để nút "Chính sách quyền riêng tư" trong app mở đúng trang (mặc định trong `app/build.gradle.kts` là `https://17eathday.github.io/PlayMind/...`, hãy sửa nếu username/repo khác).

## 3. Ảnh cho cửa hàng (`store/`)
* `icon-512.png`, `feature-graphic-1024x500.png`: sinh bằng `python3 tools/make_assets.py`.
* Ảnh chụp màn hình cửa hàng: chụp tay trên máy thật / BlueStacks rồi tải lên Play Console.

## 4. Checklist đăng Google Play
- [ ] Tạo app, bật Play App Signing, upload file `.aab` ký bằng keystore ở trên.
- [ ] **Store listing**: dán mô tả từ `README.md` (EN + VI), upload `store/`.
- [ ] **App content**: Privacy policy URL · Ads = *Yes, contains ads* · Data safety (xem dưới) · Content rating (IARC) · Target audience **13+** (không nhắm tới trẻ em) · Advertising ID = *Yes* (AdMob).
- [ ] **Data safety gợi ý**: Device or other IDs (Advertising ID) và dữ liệu chẩn đoán/tương tác ứng dụng: *collected & shared với Google AdMob* cho *Advertising*. Không thu thập tên, e-mail, vị trí chính xác. Dữ liệu được mã hóa khi truyền (WebRTC DTLS); người dùng không có tài khoản nên *không có yêu cầu xóa dữ liệu* (dữ liệu chỉ nằm trên máy). Chơi qua internet: gói kết nối WebRTC (có địa chỉ IP) nằm tạm trên Firebase Realtime Database tới khi đối thủ vào, tối đa khoảng 1 ngày (workflow Firebase cleanup), chỉ để kết nối, không chứa tên hay tài khoản.
- [ ] **Bàn 3D** cờ vua, cờ tướng, Quoridor, Wall Go (`ui/chess3d/`, gói tháng / năm): bộ vẽ chính là **Filament 1.81** (Google, Apache-2.0; phần chung `FilamentScene.kt`: engine, đèn, phòng chụp, đưa lưới lên GPU, kho thực thể / lớp phủ / bóng mờ; cờ vua `FilamentBoard.kt`; Quoridor + Wall Go `Toy3D.kt`, cờ tướng `Xiangqi3D.kt` (vật liệu riêng `xiangqi.mat`: mặt bàn lấy từ ảnh bàn 2D, chữ quân từ bản đồ chữ; ảnh tạo bằng `bitmapTexture`, cần cờ `GEN_MIPMAPPABLE`) với hình ở `ToyModels.kt`, chỉ có bản Filament, máy không chạy được thì giữ bàn 2D): vật liệu PBR (vàng, bạc xước dị hướng, sơn đen có lớp phủ, ô trắng ngọc), cubemap phòng chụp tạo trong code + cầu điều hòa cho ánh sáng khuếch tán, đèn chính đổ bóng, SSAO, MSAA 4x + FXAA, tone map PBR Neutral. Vật liệu viết ở `app/src/main/materials/*.mat`, CI (workflow Build, bước "Compile Filament materials") tải matc đúng phiên bản và biên dịch ra `assets/materials/*.filamat` (không commit). Máy không có OpenGL ES 3, thiếu `.filamat` (build debug cục bộ) hoặc Filament lỗi thì dùng bộ vẽ dự phòng OpenGL ES 2.0 tự viết (`ChessRenderer.kt` + `GlThread`). `Board3DLogic.kt`: `Camera3D` (máy quay chung, tự lùi theo bề rộng bàn, tia chạm, giao với mặt phẳng / trụ) và logic cờ vua (trạng thái, hiệu ứng nước đi, chọn ô: quân coi là trụ đứng). Vật liệu `chess.mat`: mã 0-5 cho cờ vua, 6-10 theo màu đỉnh (nhựa bóng, nhựa in 3D, nhựa mịn, nhựa ánh kim, mặt bàn); cộng 100 = thuộc quân. `Models.kt` dựng quân theo ảnh mẫu bằng khối tiện tròn (chân bạc chỉ vàng, chuông vàng xoắn thừng, cổ, vương miện răng nhọn, đầu riêng từng quân) + hộp, khối đùn, khối "gối" (đầu ngựa). `Chess3DView.kt`: TextureView (không dùng SurfaceView: trong khung bo góc làm BlueStacks crash "GL errors!"; view không khai báo đục), chạm = chọn ô, kéo = xoay. Lỗi 3D ghi bằng `log3dError` (Log.println, thẻ `PlayMind3D`) vì proguard xóa mọi Log.v/d/i/w/e ở bản release. Cờ gỡ lỗi `adb shell setprop debug.playmind.gl3d N`: 16 = ép bộ vẽ ES 2, 32 = Filament bản nhẹ (tắt MSAA/SSAO/bloom). `Chess3DUi.kt`: bàn trong ván + thẻ xem trước ở sảnh. Bật/tắt từng game: `Prefs.board3d(game)` (cờ vua giữ khóa cũ `chess3d`).
- [ ] **Play Age Signals** (`ads/AgeGate.kt`, thư viện `com.google.android.play:age-signals`): mỗi lần mở app hỏi Play khoảng tuổi; dưới 13 → AdMob gắn cờ trẻ em + mức G, 13-17 → chưa đủ tuổi đồng ý + mức PG, còn lại mức T (`AdsManager.applyAgeConfig`). Chỉ nơi Play báo bắt buộc chia sẻ (MANDATORY_SHARING) mà chưa có tín hiệu mới mở lời nhắc của Play. Khoảng tuổi chỉ lưu trên máy (`Prefs.ageBand`), không gửi đi đâu ngoài cấu hình quảng cáo. Không có giao diện test trên máy ảo (không có tài khoản Google); muốn thử nhánh trẻ em dùng `FakeAgeSignalsManager` của thư viện.
- [ ] Mô tả đã nêu rõ có quảng cáo và đối thủ trong phòng có thể do máy điều khiển.
- [ ] **Quyền vị trí**: app không xin quyền vị trí (bỏ chế độ "Gần nhau" 12/2026; manifest chặn bằng `tools:node="remove"`). Sau khi phát hành bản mới, trong *Policy and programs > App content > Location Permissions* không cần khai báo `ACCESS_FINE_LOCATION`; kiểm tra lại trong *App bundle explorer* rằng bản mới không còn quyền này.
- [ ] Kiểm thử In-App Update: dùng *Internal app sharing* hoặc một track kiểm thử, cài bản versionCode thấp hơn rồi đẩy bản cao hơn lên track đó.
- [ ] Tải `mapping.txt` (Play Console → App bundle explorer → Downloads) để đọc stack trace đã làm rối.

## 4b. Thêm game mới
> Muốn bot của game mới đạt mức cao thủ: làm theo [`BOT_GUIDE.md`](BOT_GUIDE.md). Gặp lỗi build: xem [`TROUBLESHOOTING.md`](TROUBLESHOOTING.md).

1. Tạo luật + AI trong `core/` (implement `BoardGame`) và thêm kiểm thử vào `SelfCheck.kt`.
2. Thêm một dòng `GameInfo(...)` vào `Catalog.games` (chọn `Topic`) và các chuỗi `game_*`, `guide_*` trong `tools/i18n/*.txt`, rồi chạy `python3 tools/i18n/generate.py`.
3. Thêm bàn cờ vào `ui/Boards.kt` hoặc `ui/NewBoards.kt` và nhánh `when (info.id)` trong `GameScreen`; thêm tranh minh hoạ trong `GameArt` (`ui/Components.kt`, `ui/NewArt.kt`).
4. Game có tùy chọn trước ván: đặt `optionKind` (`PLAYERS` = số người chơi, `BOARD` = cỡ bàn) và `options` trong `GameInfo`; hàm `create` nhận tùy chọn đó. `localPlay = true` bật thêm chế độ chơi chung một máy.
5. Game một người (Sudoku, Ma phương 7×7): `kind = GameKind.SOLO`, trạng thái nằm trong `SessionViewModel` (`startSudoku`/`sudokuEdit`, `startMagic`/`magicEdit`/`magicHint`, vào chung qua `startSolo`) và có màn hình riêng (`SudokuScreen`, `MagicScreen`). Ma phương: luật và sinh đề ở core `MagicSquare.kt` (mỗi ngày một đề sinh từ số ngày, dùng họ ma phương toàn chéo nên luôn có lời giải; gợi ý tìm lời giải trong họ khớp nhiều ô người chơi đã điền nhất); ván đang giải dở lưu ở `Prefs.magicSave`; trả lượt / kim cương một lần mỗi ngày (`startMatch` rồi `cancelMatch` để thoát giữa chừng không tính thua); gợi ý mỗi ngày theo gói: `Catalog.MAGIC_HINTS_MONTHLY` = 10, `MAGIC_HINTS_YEARLY` = 20.
Các chủ đề chưa có game tự hiển thị "Sắp ra mắt".

### Danh sách game hiện có
Trí tuệ: Cờ vua, Cờ tướng, Cờ vây 19x19, Quoridor (2 hoặc 4 người), Wall Go (2-4 người), Cờ caro, Lãnh địa đồng cỏ (core `Meadow.kt`: 2-8 người, bàn 30×30, 96 mảnh polyomino theo hàng chờ cố định `ORDER`, nước đi gồm cả bước phụ không hết lượt như dùng phiếu, mua phiếu, dọn đá, và các pha đặt đá / cướp mảnh; bot `MeadowBot` đánh giá một lớp theo tiềm năng hình vuông; app `MeadowBoard.kt`, hết 2 phút thì tự bỏ mảnh thay vì xử thua; theo quyết định của chủ dự án 11/2026: **không làm** trao đổi phiếu giữa người chơi và bốc thăm thứ tự lượt). Giải đố: Khối gỗ ghép chữ (core `WordBlocks.kt`: 15 chủ đề từ tiếng Anh 3-8 chữ cái, đề = chữ cái của 7 từ xáo trộn, chỉ nhận đề có đúng một bộ 7 từ trong chủ đề dùng vừa hết các khối (`countSolutions`), game chỉ nhận 7 từ đáp án; màn hình `WordBlocksScreen.kt`), Sudoku, Ma phương 7×7 (mỗi ngày một đề), Xếp hình Tangram (core `Tangram.kt`: 7 cấp theo `LEVEL_KINDS` 4 → 10 mảnh, mở khóa như cấp bot; sinh đề ngẫu nhiên bằng cách áp cạnh 7 mảnh, độ khó theo độ đặc diện tích / bao lồi, chấm bằng lưới điểm nên chấp nhận mọi cách ghép; màn hình `TangramScreen.kt`). Tính toán: Công thức cao thấp (core `HiLo.kt`: 2-8 người, 50 chip, ante gấp đôi mỗi 4 ván bài; chia bài là một nước `DEAL`+hạt giống của người chia nên mọi máy online có cùng bộ bài; biểu thức mã hóa thành một số < 2304 (hoán vị số × hoán vị phép × mặt nạ √), Swing ghép hai mã; pot phụ khi tất tay; bot `HiLoBot` Monte Carlo trên thẻ chưa thấy; app `HiLoBoard.kt` tự vẽ cả bàn, hết 90 giây thì tự xem / bỏ bài / không nộp biểu thức qua `AutoOnTimeout`). Trí tuệ: Cờ cối xay (core `Morris.kt`: 24 điểm, mã nước gồm cả quân bị ăn, alpha-beta + TT + tìm tiếp nước ăn quân; luật bế tắc `STALL_PLIES`; app `MorrisBoard.kt`). Ghi nhớ: Lục giác trí nhớ (core `Hexagon.kt`: `HexagonMatch` chạy theo `tick(ms)`, bot `HexBot` theo độ nhớ đúng / tốc độ tìm / nhớ bộ đã gọi, bộ đo `ladder hexagon` chạy bot đấu bot; app `HexagonScreen.kt`, VM `startHexagon`). Ghi nhớ: Cờ caro mù (core `BlindCaro.kt` bọc `GomokuGame`, mã nước có thêm 2 bit màu; bot và bảng cấp dùng nguyên của caro; bàn cờ `BlindCaroBoard.kt`). Cờ vây dùng luật diện tích Tromp-Taylor (không gỡ quân chết tự động); bot cờ vây là KataGo (tiến trình GTP `libkatago.so`, xem `match/KataGo.kt` và `tools/katago/build_android.sh`), dự phòng bằng MCTS-RAVE của core khi thiết bị không chạy được KataGo. Trang chủ đề (`TopicScreen.kt`) xếp game theo `GameInfo.popularity` tăng dần (game độc lạ lên trước, bằng nhau thì ván ngắn trước; Trí tuệ theo thứ hạng chủ dự án đặt 4/12: Cờ cối xay, Wall Go, Quoridor, Lãnh địa đồng cỏ, Cờ caro, Cờ tướng, Cờ vua, Cờ vây; mục khác theo số ngôn ngữ Wikipedia; game mới hỏi chủ dự án vị trí) và có hàng thẻ `Tag` (nội dung + một thẻ thời lượng tự suy từ `minutes`); chọn thẻ thì game có thẻ đó lên đầu; mỗi thẻ game có nút ghim nhỏ ở góc trên phải, game ghim (`Prefs.pinned`) lên đầu trang chủ đề và hàng thẻ trang chủ (`Catalog.pinnedFirst`). Trang chủ có ô tìm kiếm không phân biệt dấu (`HomeSearch.kt`) và hàng game yêu thích (`Prefs.favorites`, chỉ khi có gói tháng/năm). Thưởng thắng: `Wallet.finishMatch(base)`, `SessionViewModel.winBase()` khi đấu máy / Xếp hình / Lục giác = `levelReward`: thắng đúng cấp cao nhất đã mở (trước ván) +2, thấp hơn 1 cấp +1, thấp hơn nữa 0; còn lại 1. Màn chơi bật `FLAG_SECURE` (không cho chụp màn hình), các màn khác thì cho.

### Bot 7 cấp
Mọi game từ 2 người trở lên có 7 cấp bot (Dễ ... Siêu việt) theo [`BOT_GUIDE.md`](BOT_GUIDE.md). Bảng cấu hình duy nhất nằm ở `core/.../BotLevels.kt`; engine cài `LeveledEngine.levelMove(level, botMillis, rnd)`. Người chơi bắt đầu ở cấp Dễ, thắng cấp L mở cấp L + 1 (`Prefs.unlockLevel`). Thời gian mỗi nước khi đấu máy theo cấp ở `Catalog.LEVEL_MOVE_SECONDS`. Đo 7 cấp và so biến thể engine chạy trên GitHub Actions (workflow `bot-bench.yml`, mã ở `core/src/test/.../bench/`, hướng dẫn trong [`tools/bot-bench/README.md`](../tools/bot-bench/README.md)); tinh chỉnh Texel cờ vua / cờ tướng chạy bằng workflow `tune.yml`. Mỗi đợt đo lưu thành một tệp `tools/bot-bench/results/<đợt>.txt` (dòng `# date:`, `# note:` rồi các dòng kết quả); chạy `python tools/bot-bench/make_reports.py` để cập nhật báo cáo [`docs/bot-results/`](bot-results/README.md) (số đợt, số ván, cặp đạt, chỉ số thông minh từng cấp) và `make_profiles.py` cho hồ sơ `docs/games/`.

### Luật lặp thế của app
Cờ vua, cờ tướng, Quoridor 2 người: nước tạo lại thế đã có (cùng bên tới lượt) thì bên vừa đi thua (`EndReason.REPETITION`). Quoridor 4 người: nước đó bị cấm. Wall Go 3 và 4 người dùng số quân mỗi người (3 và 2) là quy ước của app, không phải luật chính thức.

Gói đăng ký, kim cương và quảng cáo: xem [`MONETIZATION.md`](MONETIZATION.md). Giao diện và phông chữ: [`DESIGN.md`](DESIGN.md).

## 5. Cơ chế chống gian lận (mức 2)
* **Ví:** kim cương / thống kê mã hóa **AES-256-GCM**, khóa nằm trong **Android Keystore**; sửa file là giải mã thất bại → ví về trạng thái ban đầu. Bộ đếm phụ (`wallet.ctr`) chống khôi phục file cũ. Auto Backup chỉ sao lưu `pm_marks.xml` (số lượt miễn phí đã dùng); ví và khóa không bao giờ được sao lưu. Bản sao ví có chữ ký ở Google Block Store chống "gỡ app cài lại là có lượt miễn phí" (xem `MONETIZATION.md`).
* **Sửa bộ nhớ** (GameGuardian...): `WalletRepo` giữ bản sao số kim cương đã che bằng khóa ngẫu nhiên kèm mã kiểm tra. Số trong bộ nhớ lệch bản sao → dùng lại giá trị đúng và tạm dừng thưởng trong lần chạy đó.
* **Chỉnh giờ:** `NetTime` lấy giờ chuẩn từ header `Date` của máy chủ Google, neo vào `elapsedRealtime`; khi offline thì dùng đồng hồ máy có phát hiện nhảy giờ. Ngày điểm danh / lượt miễn phí ghi ở "tương lai" không mở thêm lượt.
* **Giả lập thanh toán** (Lucky Patcher, "freedom"): `PurchaseCheck` kiểm tra chữ ký giao dịch bằng khóa công khai RSA của app và tên gói; giao dịch giả bị bỏ qua. Cần biến `PLAY_LICENSE_KEY` (GitHub → Settings → Secrets and variables → Actions → Variables), lấy ở Play Console → Kiếm tiền bằng Play → Thiết lập kiếm tiền → Cấp phép. Kim cương chỉ được cộng sau khi Google Play tiêu thụ giao dịch thành công.
* **Sửa app rồi ký lại:** `Integrity` so chứng chỉ ký với danh sách hợp lệ (khóa tải lên lấy từ keystore trên CI + khóa ký của Google Play). Bật khi có biến `PLAY_CERT_SHA256` (Play Console → Kiểm tra và phát hành → Thiết lập → Tính toàn vẹn của ứng dụng → Chứng chỉ khóa ký ứng dụng, dòng SHA-256).
* **Môi trường:** root (su, Magisk, KernelSU), debugger, tiến trình bị theo dõi, thư viện hook (Frida, Xposed, LSPosed, Riru, Zygisk, Substrate), app nhân bản / không gian ảo, bản build test-keys → **tạm dừng nhận kim cương thưởng** (thắng ván, chuỗi thắng, điểm danh), game và mua hàng vẫn bình thường.
* **Ván đấu:** ván dở khi app bị tắt tính là thua; online mọi nước đi được engine kiểm tra ở cả hai máy, ván thắng chỉ được thưởng khi hai máy đối chiếu cùng kết quả (băm danh sách nước đi); đầu hàng / thoát quá sớm không được thưởng.
* **R8:** làm rối mã, dồn các lớp vào một gói, bỏ mọi lệnh Logcat ở bản phát hành.

Giới hạn: app không có máy chủ riêng, nên người có root và công cụ hook chuyên dụng vẫn có thể can thiệp vào chính máy của họ (ví dụ khôi phục cả thư mục dữ liệu). Mục tiêu là nâng chi phí gian lận và giữ kim cương thưởng không bị lạm dụng. Bước tiếp theo nếu cần mạnh hơn: Play Integrity API kèm Cloud Function giải mã token (cần gói Firebase Blaze), và lưu ví trên máy chủ.
