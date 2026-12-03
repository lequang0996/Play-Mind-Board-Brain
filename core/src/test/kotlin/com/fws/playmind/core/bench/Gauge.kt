package com.fws.playmind.core.bench

import com.fws.playmind.core.*
import java.io.BufferedReader
import java.io.BufferedWriter
import kotlin.random.Random

/**
 * Đo bot cờ vua của app với Stockfish giới hạn sức (UCI_LimitStrength + UCI_Elo), BOT_GUIDE mục 3.5.
 * Stockfish (GPL-3.0) chỉ là engine đo, chạy trong CI, không phát hành cùng app.
 *
 *   bench gauge chess|xiangqi <engine> <elo> <games> <ourMs> <sfMs> <seed> [threads] [evalFile]   (xem BenchMain.kt)
 * Cờ tướng đo với Pikafish (GPL-3.0, cũng chỉ chạy trong CI); thế mở đầu = 2 đến 4 nước ngẫu nhiên theo seed.
 * [threads] = số luồng tìm kiếm của Siêu việt (Lazy SMP, như trên điện thoại); mặc định 1.
 * In mỗi ván một dòng "G <i> <màu của bot> <kết quả 1/0.5/0> <số nửa nước> <lý do>" rồi dòng "TOTAL <W> <D> <L>".
 */
internal val OPENINGS = listOf(
    "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6", "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5", "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6",
    "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4", "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4", "e2e4 c7c5 b1c3 b8c6 g2g3 g7g6",
    "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6", "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5", "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4",
    "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5", "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5", "e2e4 g8f6 e4e5 f6d5 d2d4 d7d6",
    "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6", "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6", "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6",
    "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6", "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7", "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4",
    "d2d4 g8f6 c2c4 e7e6 g1f3 b7b6", "d2d4 g8f6 c2c4 c7c5 d4d5 e7e6", "d2d4 f7f5 g2g3 g8f6 f1g2 g7g6",
    "d2d4 d7d5 g1f3 g8f6 c1f4 e7e6", "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6", "c2c4 c7c5 g1f3 g8f6 b1c3 b8c6",
    "c2c4 g8f6 b1c3 e7e6 e2e4 d7d5", "g1f3 d7d5 g2g3 g8f6 f1g2 e7e6", "g1f3 g8f6 c2c4 g7g6 b1c3 f8g7",
    "e2e4 e7e5 b1c3 g8f6 f2f4 d7d5", "e2e4 e7e5 f2f4 e5f4 g1f3 g7g5", "d2d4 g8f6 g1f3 e7e6 c1g5 h7h6",
    "e2e4 c7c5 c2c3 g8f6 e4e5 f6d5", "b2b3 e7e5 c1b2 b8c6 e2e3 g8f6",
)

/**
 * Engine UCI ngoài chạy ở chế độ giới hạn sức (Stockfish cho cờ vua, Pikafish cho cờ tướng). Dừng hẳn nếu engine không có
 * UCI_Elo hoặc [elo] nằm ngoài khoảng engine hỗ trợ (để không đo nhầm ở sức tối đa).
 */
/** [limit]: "2800" = giới hạn UCI_Elo; "n20000" = giới hạn số nút mỗi nước (engine không có UCI_Elo, ví dụ Pikafish). */
/** [variant]: biến thể cho engine nhiều biến thể (Fairy-Stockfish: "xiangqi"); khi có thì nước đi cờ tướng ghi hàng 1..10
 *  (kiểu Fairy-Stockfish) thay vì 0..9 (kiểu Pikafish), xem [fairy]. */
class UciEngine(path: String, limit: String, evalFile: String? = null, val variant: String? = null) {
    val fairy get() = variant != null
    private val nodes = if (limit.startsWith("n")) limit.drop(1).toLong() else 0L
    private val p = ProcessBuilder(path).redirectErrorStream(true).start()
    private val w: BufferedWriter = p.outputStream.bufferedWriter()
    private val r: BufferedReader = p.inputStream.bufferedReader()
    var name = "?"; private set
    // Canh treo: engine hỏng có thể kẹt mà không thoát (Fairy-Stockfish nạp mạng lỗi: lỗi glibc rồi treo), readLine sẽ chờ mãi.
    // Im lặng quá 120 s khi đang chờ trả lời thì buộc dừng tiến trình -> readLine trả null -> báo lỗi.
    @Volatile private var waitingSince = 0L
    init {
        Thread {
            while (p.isAlive) {
                Thread.sleep(5000)
                val t = waitingSince
                if (t > 0 && System.currentTimeMillis() - t > 120_000) { System.err.println("engine $name treo, buộc dừng"); p.destroyForcibly() }
            }
        }.apply { isDaemon = true }.start()
        send("uci")
        var eloOpt: String? = null
        while (true) {
            val l = readLine() ?: error("engine exited")
            if (l.startsWith("id name ")) name = l.removePrefix("id name ")
            if (l.startsWith("option name UCI_Elo ")) eloOpt = l
            if (l.startsWith("uciok")) break
        }
        if (variant != null) send("setoption name UCI_Variant value $variant")
        if (evalFile != null) send("setoption name EvalFile value $evalFile")
        send("setoption name Threads value 1"); send("setoption name Hash value 64")
        if (nodes > 0) println("# engine $name nodes=$nodes")
        else {
            val elo = limit.toInt()
            requireNotNull(eloOpt) { "$name không có tùy chọn UCI_Elo (dùng giới hạn số nút: nodes=...)" }
            val mn = Regex("min ([0-9]+)").find(eloOpt)!!.groupValues[1].toInt(); val mx = Regex("max ([0-9]+)").find(eloOpt)!!.groupValues[1].toInt()
            require(elo in mn..mx) { "$name: UCI_Elo $elo ngoài khoảng $mn..$mx" }
            println("# engine $name UCI_Elo=$elo range=$mn..$mx")
            send("setoption name UCI_LimitStrength value true"); send("setoption name UCI_Elo value $elo")
        }
        send("isready"); wait("readyok")
    }
    fun send(s: String) { w.write(s); w.newLine(); w.flush() }
    private fun readLine(): String? { waitingSince = System.currentTimeMillis(); try { return r.readLine() } finally { waitingSince = 0L } }
    fun wait(tok: String): String { while (true) { val l = readLine() ?: error("engine exited"); if (l.startsWith(tok)) return l } }
    fun newGame() { send("ucinewgame"); send("isready"); wait("readyok") }
    fun best(moves: List<String>, ms: Int): String {
        send("position startpos" + if (moves.isEmpty()) "" else " moves " + moves.joinToString(" "))
        send(if (nodes > 0) "go nodes $nodes" else "go movetime $ms"); return wait("bestmove").split(" ")[1]
    }
    fun close() { runCatching { send("quit") }; p.destroy() }
}

fun uciOf(m: Int): String {
    val f = ChessGame.fromSq(m); val t = ChessGame.toSq(m)
    return "" + ('a' + (f and 7)) + ('1' + (f shr 3)) + ('a' + (t and 7)) + ('1' + (t shr 3)) +
        when (ChessGame.promoOf(m)) { 5 -> "q"; 4 -> "r"; 3 -> "b"; 2 -> "n"; else -> "" }
}

fun applyUci(g: ChessGame, s: String): Boolean {
    fun sq(a: Char, b: Char) = (b - '1') * 8 + (a - 'a')
    val pr = when (s.getOrNull(4)) { 'q' -> 5; 'r' -> 4; 'b' -> 3; 'n' -> 2; else -> 0 }
    val m = g.findMove(sq(s[0], s[1]), sq(s[2], s[3]), pr)
    return m >= 0 && g.play(m)
}

/** Ô cờ tướng theo ký hiệu UCI: cột a-i, hàng 0-9 (Pikafish) hoặc 1-10 khi [fairy] (Fairy-Stockfish); hàng thấp nhất phía Đỏ. */
private fun xqUci(m: Int, fairy: Boolean = false): String {
    val f = XiangqiGame.fromSq(m); val t = XiangqiGame.toSq(m); val o = if (fairy) 1 else 0
    return "" + ('a' + f % 9) + (f / 9 + o) + ('a' + t % 9) + (t / 9 + o)
}
private val XQ_MOVE = Regex("^([a-i])([0-9]+)([a-i])([0-9]+)")
private fun xqParse(s: String, fairy: Boolean = false): Int {
    val g = XQ_MOVE.find(s)?.groupValues ?: return -1
    val o = if (fairy) 1 else 0
    return XiangqiGame.mk((g[2].toInt() - o) * 9 + (g[1][0] - 'a'), (g[4].toInt() - o) * 9 + (g[3][0] - 'a'))
}

fun gaugeMain(args: List<String>) {
    require(args.size >= 7 && args[0] in listOf("chess", "xiangqi")) { "args: chess|xiangqi <engine> <elo|nN> <games> <ourMs> <sfMs> <seed> [threads] [evalFile]" }
    val game = args[0]
    val sfPath = args[1]; val limit = args[2]; val games = args[3].toInt()
    val ourMs = args[4].toLong(); val sfMs = args[5].toInt(); val seed = args[6].toInt()
    val threads = args.getOrNull(7)?.toInt() ?: 1
    ChessGame.threads = threads; XiangqiGame.threads = threads
    // -Dpm.uci.variant=xiangqi: đối thủ là engine nhiều biến thể (Fairy-Stockfish)
    val sf = UciEngine(sfPath, limit, args.getOrNull(8)?.takeIf { it.isNotBlank() && it != "-" }, if (game == "xiangqi") System.getProperty("pm.uci.variant") else null)
    var w = 0; var d = 0; var l = 0
    for (i in 0 until games) {
        val ourWhite = i % 2 == 0
        val moves = ArrayList<String>()
        val g: BoardGame
        if (game == "chess") {
            val cg = ChessGame()
            for (mv in OPENINGS[((seed + i / 2) % OPENINGS.size + OPENINGS.size) % OPENINGS.size].split(" ")) { check(applyUci(cg, mv)) { "bad opening move $mv" }; moves.add(mv) }
            g = cg
        } else {
            val xg = XiangqiGame()
            val r = Random((seed + i / 2) * 7919L + 3)
            repeat(2 + r.nextInt(3)) { val ms = xg.legalMoves(); val m = ms[r.nextInt(ms.size)]; xg.play(m); moves.add(xqUci(m, sf.fairy)) }
            g = xg
        }
        sf.newGame()
        val rnd = Random(seed * 1000 + i)
        while (g.result == Outcome.ONGOING && g.plies < 400) {
            val ourTurn = (g.turn == 0) == ourWhite
            if (ourTurn) {
                val m = (g as LeveledEngine).levelMove(BotLevel.SUPREME, ourMs, rnd)
                check(m >= 0) { "engine returned no move" }
                moves.add(if (game == "chess") uciOf(m) else xqUci(m, sf.fairy)); check(g.play(m))
            } else {
                val s = sf.best(moves, sfMs)
                if (game == "chess") check(applyUci(g as ChessGame, s)) { "illegal engine move $s" }
                else check(g.play(xqParse(s, sf.fairy))) { "illegal engine move $s" }
                moves.add(s)
            }
        }
        val score = when {
            // Luật lặp thế = thua là luật riêng của app; engine ngoài không biết luật này nên khi đo tính là hòa.
            g.result == Outcome.DRAW || g.result == Outcome.ONGOING || g.reason == EndReason.REPETITION -> 0.5
            (g.result == Outcome.WIN_FIRST) == ourWhite -> 1.0
            else -> 0.0
        }
        when (score) { 1.0 -> w++; 0.5 -> d++; else -> l++ }
        println("G $i ${if (ourWhite) "w" else "b"} $score ${g.plies} ${g.reason}")
        System.out.flush()
    }
    sf.close()
    println("TOTAL $w $d $l")
}


/**
 * Hai engine UCI đấu nhau ở cờ tướng (đánh giá engine "thầy" trước khi dùng chấm điểm dữ liệu; chỉ chạy trên CI):
 *   uci2 <engine A> <evalfile A|-> <variant A|-> <engine B> <evalfile B|-> <variant B|-> <nodes> <games> <seed>
 * Thế mở đầu như gauge (2-4 nước ngẫu nhiên theo seed, mỗi thế đánh 2 ván đổi màu). In "G ..." từng ván, "TOTAL w d l" theo A.
 */
fun uci2Main(args: List<String>) {
    require(args.size >= 9) { "args: <engA> <evalA|-> <varA|-> <engB> <evalB|-> <varB|-> <nodes> <games> <seed>" }
    fun opt(s: String) = s.takeIf { it != "-" && it.isNotBlank() }
    val nodes = args[6]; val games = args[7].toInt(); val seed = args[8].toInt()
    val a = UciEngine(args[0], "n$nodes", opt(args[1]), opt(args[2]))
    val b = UciEngine(args[3], "n$nodes", opt(args[4]), opt(args[5]))
    println("# A=${a.name} B=${b.name} nodes=$nodes")
    var w = 0; var d = 0; var l = 0
    for (i in 0 until games) {
        val aRed = i % 2 == 0
        val g = XiangqiGame(); val hist = ArrayList<Int>()
        val r = Random((seed + i / 2) * 7919L + 3)
        repeat(2 + r.nextInt(3)) { val ms = g.legalMoves(); val m = ms[r.nextInt(ms.size)]; g.play(m); hist.add(m) }
        a.newGame(); b.newGame()
        while (g.result == Outcome.ONGOING && g.plies < 400) {
            val e = if ((g.turn == 0) == aRed) a else b
            val s = e.best(hist.map { xqUci(it, e.fairy) }, 0)
            val m = xqParse(s, e.fairy)
            check(m >= 0 && g.play(m)) { "illegal move $s from ${e.name}" }
            hist.add(m)
        }
        val score = when {
            g.result == Outcome.DRAW || g.result == Outcome.ONGOING || g.reason == EndReason.REPETITION -> 0.5
            (g.result == Outcome.WIN_FIRST) == aRed -> 1.0
            else -> 0.0
        }
        when (score) { 1.0 -> w++; 0.5 -> d++; else -> l++ }
        println("G $i ${if (aRed) "w" else "b"} $score ${g.plies} ${g.reason}")
        System.out.flush()
    }
    a.close(); b.close()
    println("TOTAL $w $d $l")
}
