# Play Mind: Board & Brain

Ứng dụng Android gồm nhiều game trí tuệ (cờ và đố vui) có bot 7 cấp: Dễ, Trung bình, Khá, Giỏi, Cao thủ, Thách đấu, Siêu việt.
`applicationId = com.fws.playmind`, Kotlin + Jetpack Compose, minSdk 24, targetSdk 36.

**Đọc trước khi làm:** [docs/ROADMAP.md](docs/ROADMAP.md) ghi việc đang làm, đang chờ và sắp làm. Cập nhật nó mỗi khi xong hoặc bắt đầu một việc.

## Cấu trúc

- `core/`: luật game và bot, Kotlin thuần, có SelfCheck (`core/src/main/kotlin/com/fws/playmind/core/`).
  - Mỗi game một tệp: Chess, Xiangqi, Go, Gomoku/Caro, BlindCaro, Quoridor, WallGo, Morris, Hexagon, HiLo, Meadow, WordBlocks, Sudoku, Tangram, MagicSquare.
  - Cấu hình 7 cấp bot: `BotLevels.kt`; cờ vây (KataGo): `KataLevels.kt`.
- `app/`: giao diện Compose (`app/.../ui/`).
- `tools/i18n/`: chuỗi giao diện 8 ngôn ngữ. Sửa `*.txt`, rồi chạy `python tools/i18n/generate.py`. Không sửa `strings.xml` trực tiếp.
- `tools/bot-bench/`: đo sức bot trên GitHub Actions. Ghi yêu cầu vào `request.txt`; kết quả nằm ở `results/`.
- `docs/`:
  - `DEVELOPER.md`: build, ký, phát hành.
  - `BOT_GUIDE.md`: cấp bot và kết quả đo; mục 13 là bảng từng game.
  - `DESIGN.md`, `MONETIZATION.md`, `TROUBLESHOOTING.md`.
  - Tài liệu sinh ra bằng `python tools/build_docs.py`.

## Build và kiểm thử

- Máy này không có Android SDK, nên module `app` chỉ build được trên GitHub CI (workflow Build). Đọc kỹ diff app trước khi push.
- `core` build được trên máy bằng Gradle 9.9.3 (AGP 9.5.3, Kotlin 2.5.0) trong một bản sao tạm; chạy SelfCheck.
- Đo bot (ladder, gauge, tuning) **chỉ chạy trên GitHub Actions** (workflow `bot-bench.yml`). Trên máy chỉ làm việc nhẹ.
- Không đẩy `request.txt` khi một đợt đo còn đang chờ, trừ khi gộp nội dung vào. Kiểm tra trạng thái job, không chỉ trạng thái run.
- Không chạy engine tải về (Stockfish, Pikafish, KataGo) trên máy; chúng chỉ chạy trên CI.

## Quy tắc

- Trả lời người dùng bằng tiếng Việt.
- Mọi báo cáo hoặc kế hoạch về bot phải có bảng liệt kê đủ các game 2+ người có 7 cấp.
- Chuẩn Siêu việt ngang Siêu việt cờ vua (~2800):
  - cờ tướng đo bằng Pikafish, cờ vây đo bằng KataGo;
  - game không có engine chuẩn: tổng Elo Dễ → Siêu việt = 1877 ± 150 và Siêu việt đấu bản gấp 8 thời gian ≥ 30%;
  - game may rủi (Công thức cao thấp, Lãnh địa đồng cỏ): 6 cặp kề > 50% có ý nghĩa thống kê, trải hết dải của game, gấp 8 thời gian ≥ 30%;
  - Lục giác trí nhớ: ≥ 30% trước bot tham chiếu "người chơi giỏi".
- Bot chỉ dùng alpha-beta, không mạng nơ-ron (trừ KataGo cho cờ vây). Chỉ dùng mã có giấy phép thương mại.
- Lãnh địa đồng cỏ: không làm đổi phiếu, không bốc thăm thứ tự lượt.
