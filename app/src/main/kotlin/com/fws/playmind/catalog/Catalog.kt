package com.fws.playmind.catalog

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.fws.playmind.R
import com.fws.playmind.core.BlindCaroGame
import com.fws.playmind.core.BoardGame
import com.fws.playmind.core.ChessGame
import com.fws.playmind.core.GoGame
import com.fws.playmind.core.GomokuGame
import com.fws.playmind.core.HiLoGame
import com.fws.playmind.core.MeadowGame
import com.fws.playmind.core.MorrisGame
import com.fws.playmind.core.QuoridorGame
import com.fws.playmind.core.WallGoGame
import com.fws.playmind.core.XiangqiGame

/** 4 chủ đề của app, theo thứ tự hiển thị: Trí tuệ, Tính toán, Giải đố, Ghi nhớ. Mỗi chủ đề có một màu nhận diện dùng xuyên suốt giao diện. */
enum class Topic(@StringRes val title: Int, val color: Color) {
    MIND(R.string.topic_mind, Color(0xFF8B7BFF)),
    MATH(R.string.topic_math, Color(0xFF3FB6E8)),
    PUZZLE(R.string.topic_puzzle, Color(0xFF2DD4A0)),
    MEMORY(R.string.topic_memory, Color(0xFFFF6B8B)),
}

/** DUEL = hai bên đấu (có phòng online); SOLO = một người giải đố (Sudoku, Ma phương 7x7). */
enum class GameKind { DUEL, SOLO }

/** Tùy chọn trước ván: NONE, PLAYERS (số người chơi) hoặc BOARD (cỡ bàn). */
enum class OptionKind { NONE, PLAYERS, BOARD }

/**
 * Thẻ mô tả nội dung game, hiển thị ở trang chủ đề và dùng để sắp xếp (chọn thẻ thì game có thẻ đó lên đầu).
 * Ba thẻ thời lượng (TIME_*) tự suy ra từ [GameInfo.minutes].
 */
enum class Tag(@StringRes val label: Int) {
    SOLO(R.string.tag_solo), DUEL(R.string.tag_duel), PARTY(R.string.tag_party),
    BOARD(R.string.tag_board), STRATEGY(R.string.tag_strategy), CLASSIC(R.string.tag_classic),
    WORDS(R.string.tag_words), NUMBERS(R.string.tag_numbers), SHAPES(R.string.tag_shapes), MEMORY(R.string.tag_memory),
    DAILY(R.string.tag_daily), COUNTDOWN(R.string.tag_countdown),
    TIME_SHORT(R.string.tag_time_short), TIME_MID(R.string.tag_time_mid), TIME_LONG(R.string.tag_time_long),
}

/** Một game trong danh mục. Thêm game mới = thêm một dòng vào [Catalog.games] và một bàn cờ trong ui. */
data class GameInfo(
    val id: String,
    val topic: Topic,
    @StringRes val name: Int,
    @StringRes val desc: Int,
    @StringRes val guide: Int,
    @StringRes val firstSide: Int,
    @StringRes val secondSide: Int,
    /** Số nước tối thiểu để ván đầu hàng/rời đi vẫn được tính thưởng. */
    val minPlies: Int,
    /** Ngân sách thời gian mỗi nước của bot cấp Siêu việt (ms), theo tùy chọn đang chọn. Sáu cấp dưới giới hạn theo nút/độ sâu (core BotLevels). */
    val botMillis: (Int) -> Long,
    val kind: GameKind = GameKind.DUEL,
    val optionKind: OptionKind = OptionKind.NONE,
    val options: List<Int> = emptyList(),
    val defaultOption: Int = 0,
    /** Thứ tự trong trang "Xem thêm": số nhỏ = dễ chơi và ván ngắn hơn nên xếp trước. */
    val order: Int = 0,
    /** Thời lượng một ván điển hình (phút), hiển thị ở trang "Xem thêm". */
    val minutes: Int = 10,
    val create: ((Int) -> BoardGame)? = null,
    /**
     * Độ độc lạ: số nhỏ xếp trước ở trang chủ đề, bằng nhau thì ván ngắn hơn trước.
     * Trí tuệ: thứ hạng do chủ dự án quyết định (4/12/2026): Cờ cối xay 1, Wall Go 2, Quoridor 3, Lãnh địa đồng cỏ 4, Cờ caro 5,
     * Cờ tướng 6, Cờ vua 7, Cờ vây 8. Các mục khác: số phiên bản ngôn ngữ Wikipedia có bài về game (Wikidata, 4/12/2026;
     * game tự thiết kế = 0): Sudoku Q44914 90, ma phương Q192089 56, Tangram Q245336 50, Mã đi tuần 40 (tạm, chờ chủ dự án xác nhận). Game mới: hỏi chủ dự án vị trí.
     */
    val popularity: Int = 0,
    /** Thẻ nội dung (không gồm thẻ thời lượng, xem [tags]). */
    val contentTags: List<Tag> = emptyList(),
) {
    /** Thẻ nội dung + một thẻ thời lượng. */
    val tags: List<Tag> get() = contentTags + when { minutes <= 10 -> Tag.TIME_SHORT; minutes <= 20 -> Tag.TIME_MID; else -> Tag.TIME_LONG }
    fun make(option: Int): BoardGame = (create ?: error("game $id không phải game đối kháng"))(option)
}

object Catalog {
    /** Sudoku chỉ có một chế độ chuẩn: bàn 9x9 gồm 9 khối 3x3, mỗi hàng/cột/khối đủ 1-9 và đề luôn có đúng một lời giải. */
    const val SUDOKU_LEVEL = 1   // SudokuLevel.MEDIUM

    /** Ma phương 7x7: mỗi ngày một đề (core MagicSquareGame). Gợi ý mỗi ngày: gói tháng 10 lần, gói năm 20 lần. */
    const val MAGIC_ID = "magic7"
    /** Xếp hình 7 mảnh (tangram): 10 hình ngẫu nhiên mỗi lượt, mỗi hình 3 phút (core Tangram). */
    const val TANGRAM_ID = "tangram"
    /** Khối gỗ ghép chữ: ghép 7 từ tiếng Anh cùng chủ đề trong 10 phút (core WordBlocks). */
    const val WORDS_ID = "wordblocks"
    /** Lãnh địa đồng cỏ: 2-8 người, bàn 30×30, 9 vòng đặt mảnh cỏ (core MeadowGame). Mỗi lượt đặt mảnh tối đa 2 phút. */
    const val MEADOW_ID = "meadow"
    const val MEADOW_MOVE_SECONDS = 120
    /** Công thức cao thấp: 2-8 người, mỗi người 50 chip, ghép biểu thức sát 20 (High) hoặc sát 1 (Low) (core HiLoGame). Mỗi lượt 90 giây. */
    const val HILO_ID = "hilo"
    const val HILO_MOVE_SECONDS = 90
    /** Cờ cối xay (Nine Men's Morris): 2 người, 9 quân, ăn quân bằng cối xay 3 quân (core MorrisGame). */
    const val MORRIS_ID = "morris"
    /** Lục giác trí nhớ: nhớ 19 số trong 30 giây rồi bấm chuông tìm bộ 3 ô có tổng bằng mục tiêu, đấu với máy 7 cấp (core Hexagon). */
    const val HEXAGON_ID = "hexagon"
    /** Mã đi tuần 8x8: mỗi ngày một đề (ô xuất phát) như Ma phương (core KnightTourGame). Mẹo: gói tháng / năm; gợi ý nước đi: gói năm 3 lần / ngày. */
    const val KNIGHT_ID = "knighttour"
    const val KNIGHT_HINTS_YEARLY = 3
    const val MAGIC_HINTS_MONTHLY = 10
    const val MAGIC_HINTS_YEARLY = 20
    /** Gợi ý Sudoku mỗi đề (mỗi ngày một đề) theo gói: không gói 0, gói tháng 5, gói năm 10. */
    const val SUDOKU_HINTS_MONTHLY = 5
    const val SUDOKU_HINTS_YEARLY = 10

    /**
     * 7 mức thời gian tối đa mỗi nước (giây), dùng chung cho MỌI game: chơi với máy theo cấp bot Dễ → Siêu việt,
     * chơi với người thì người chơi (chủ phòng) chọn một trong 7 mức. Hết giờ mà chưa đi thì người đang đến lượt bị xử thua.
     */
    val LEVEL_MOVE_SECONDS = intArrayOf(60, 120, 180, 300, 600, 1800, 3600)
    const val LEVELS = 7

    /** Cờ vây luôn chơi trên bàn chuẩn 19x19. */
    const val GO_SIZE = 19

    val games: List<GameInfo> = listOf(
        GameInfo("chess", Topic.MIND, R.string.game_chess, R.string.game_chess_desc, R.string.guide_chess,
            R.string.side_white, R.string.side_black, 12, { 8000L }, order = 4, minutes = 20, create = { ChessGame() },
            popularity = 7, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.STRATEGY, Tag.CLASSIC)),
        GameInfo("xiangqi", Topic.MIND, R.string.game_xiangqi, R.string.game_xiangqi_desc, R.string.guide_xiangqi,
            R.string.side_red, R.string.side_black, 12, { 8000L }, order = 5, minutes = 20, create = { XiangqiGame() },
            popularity = 6, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.STRATEGY, Tag.CLASSIC)),
        GameInfo("go", Topic.MIND, R.string.game_go, R.string.game_go_desc, R.string.guide_go,
            R.string.stone_black, R.string.stone_white, 20, { 15000L }, order = 6, minutes = 40,
            create = { GoGame(GO_SIZE) }, popularity = 8, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.STRATEGY, Tag.CLASSIC)),
        GameInfo("quoridor", Topic.MIND, R.string.game_quoridor, R.string.game_quoridor_desc, R.string.guide_quoridor,
            R.string.side_red, R.string.side_blue, 10, { n -> if (n == 2) 7000L else 5000L },
            optionKind = OptionKind.PLAYERS, options = listOf(2, 4), defaultOption = 2, order = 3, minutes = 12,
            create = { n -> QuoridorGame(n) }, popularity = 3, contentTags = listOf(Tag.DUEL, Tag.PARTY, Tag.BOARD, Tag.STRATEGY)),
        GameInfo("wallgo", Topic.MIND, R.string.game_wallgo, R.string.game_wallgo_desc, R.string.guide_wallgo,
            R.string.side_red, R.string.side_blue, 12, { 7000L },
            optionKind = OptionKind.PLAYERS, options = listOf(2, 3, 4), defaultOption = 2, order = 2, minutes = 8,
            create = { n -> WallGoGame(n) }, popularity = 2, contentTags = listOf(Tag.DUEL, Tag.PARTY, Tag.BOARD, Tag.STRATEGY)),
        GameInfo("caro", Topic.MIND, R.string.game_caro, R.string.game_caro_desc, R.string.guide_caro,
            R.string.stone_black, R.string.stone_white, 9, { 6000L }, order = 1, minutes = 5, create = { GomokuGame() },
            popularity = 5, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.CLASSIC)),
        // Ghi nhớ: luật như cờ caro nhưng quân chỉ có màu, phải tự nhớ quân nào của mình (bot dùng nguyên bot caro)
        GameInfo("blindcaro", Topic.MEMORY, R.string.game_blindcaro, R.string.game_blindcaro_desc, R.string.guide_blindcaro,
            R.string.side_x, R.string.side_o, 9, { 6000L }, order = 1, minutes = 8, create = { BlindCaroGame() },
            popularity = 0, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.MEMORY)),
        GameInfo("sudoku", Topic.PUZZLE, R.string.game_sudoku, R.string.game_sudoku_desc, R.string.guide_sudoku,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 1, minutes = 10,
            popularity = 90, contentTags = listOf(Tag.SOLO, Tag.NUMBERS, Tag.CLASSIC)),
        GameInfo(TANGRAM_ID, Topic.PUZZLE, R.string.game_tangram, R.string.game_tangram_desc, R.string.guide_tangram,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 3, minutes = 30,
            popularity = 50, contentTags = listOf(Tag.SOLO, Tag.SHAPES, Tag.COUNTDOWN, Tag.CLASSIC)),
        GameInfo(MAGIC_ID, Topic.PUZZLE, R.string.game_magic7, R.string.game_magic7_desc, R.string.guide_magic7,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 2, minutes = 30,
            popularity = 56, contentTags = listOf(Tag.SOLO, Tag.NUMBERS, Tag.DAILY)),
        GameInfo(KNIGHT_ID, Topic.PUZZLE, R.string.game_knight, R.string.game_knight_desc, R.string.guide_knight,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 4, minutes = 15,
            popularity = 40, contentTags = listOf(Tag.SOLO, Tag.BOARD, Tag.DAILY, Tag.CLASSIC)),
        // Trí tuệ: Lãnh địa đồng cỏ, 2-8 người (chơi với máy mặc định 8 người: bạn và 7 máy)
        GameInfo(MEADOW_ID, Topic.MIND, R.string.game_meadow, R.string.game_meadow_desc, R.string.guide_meadow,
            R.string.side_red, R.string.side_blue, 10, { 3000L },
            optionKind = OptionKind.PLAYERS, options = listOf(2, 3, 4, 5, 6, 7, 8), defaultOption = 8, order = 7, minutes = 30,
            create = { n -> MeadowGame(n) }, popularity = 4, contentTags = listOf(Tag.DUEL, Tag.PARTY, Tag.BOARD, Tag.STRATEGY, Tag.SHAPES)),
        // Tính toán: Công thức cao thấp, 2-8 người (chơi với máy mặc định 8 người: bạn và 7 máy)
        GameInfo(HILO_ID, Topic.MATH, R.string.game_hilo, R.string.game_hilo_desc, R.string.guide_hilo,
            R.string.side_red, R.string.side_blue, 12, { 1500L },
            optionKind = OptionKind.PLAYERS, options = listOf(2, 3, 4, 5, 6, 7, 8), defaultOption = 8, order = 1, minutes = 25,
            create = { n -> HiLoGame(n) }, popularity = 0, contentTags = listOf(Tag.DUEL, Tag.PARTY, Tag.NUMBERS, Tag.STRATEGY, Tag.COUNTDOWN)),
        // Trí tuệ: Cờ cối xay, 2 người, bot alpha-beta 7 cấp
        GameInfo(MORRIS_ID, Topic.MIND, R.string.game_morris, R.string.game_morris_desc, R.string.guide_morris,
            R.string.stone_black, R.string.stone_white, 14, { 3000L }, order = 8, minutes = 5, create = { MorrisGame() },
            popularity = 1, contentTags = listOf(Tag.DUEL, Tag.BOARD, Tag.STRATEGY, Tag.CLASSIC)),
        // Ghi nhớ: Lục giác trí nhớ, đấu với máy (bấm chuông thời gian thực trên một máy)
        GameInfo(HEXAGON_ID, Topic.MEMORY, R.string.game_hexagon, R.string.game_hexagon_desc, R.string.guide_hexagon,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 2, minutes = 15,
            popularity = 0, contentTags = listOf(Tag.DUEL, Tag.NUMBERS, Tag.MEMORY, Tag.COUNTDOWN)),
        // Giải đố: ghép 7 từ tiếng Anh cùng chủ đề từ các khối gỗ chữ cái, 10 phút (chuyển từ Trí tuệ 4/12)
        GameInfo(WORDS_ID, Topic.PUZZLE, R.string.game_wordblocks, R.string.game_wordblocks_desc, R.string.guide_wordblocks,
            R.string.side_white, R.string.side_black, 0, { 0L }, kind = GameKind.SOLO, order = 0, minutes = 10,
            popularity = 0, contentTags = listOf(Tag.SOLO, Tag.WORDS, Tag.COUNTDOWN)),
    )

    fun byId(id: String) = games.first { it.id == id }
    /** Game của một chủ đề, xếp theo [GameInfo.popularity] tăng dần (game độc lạ lên trước), bằng nhau thì ván ngắn trước. */
    fun byTopic(t: Topic) = games.filter { it.topic == t }.sortedWith(compareBy({ it.popularity }, { it.minutes }, { it.order }))

    /** Đưa game đã ghim ([pins], theo thứ tự ghim) lên đầu, phần còn lại giữ nguyên thứ tự. Khi có [tag], game hợp thẻ vẫn đứng trước. */
    fun pinnedFirst(list: List<GameInfo>, pins: List<String>, tag: Tag? = null) = list.sortedWith(
        compareBy({ if (tag == null || tag in it.tags) 0 else 1 }, { pins.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }),
    )

    /** Các thẻ có mặt trong chủ đề, theo thứ tự khai báo của [Tag]. */
    fun tagsOf(t: Topic): List<Tag> = byTopic(t).flatMap { it.tags }.toSet().sortedBy { it.ordinal }
}
