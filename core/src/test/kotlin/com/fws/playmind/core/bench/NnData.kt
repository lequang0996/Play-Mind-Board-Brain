package com.fws.playmind.core.bench

import com.fws.playmind.core.*
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * Sinh dữ liệu huấn luyện mạng đánh giá (tools/nn, workflow nn.yml), từ tự đấu của chính engine:
 *   nndata xiangqi <seed> <games> <nodes> <outFile>
 * Mỗi dòng: "fen|điểm tìm kiếm theo Đỏ|kết quả theo Đỏ (1 / 0,5 / 0)". Chỉ ghi thế không bị chiếu, nước tốt nhất
 * không ăn quân và điểm chưa phải điểm chiếu bí.
 */
fun nnDataMain(args: List<String>) {
    when (args[0]) {
        "xiangqi" -> xiangqiData(args[1].toInt(), args[2].toInt(), args[3].toLong(), File(args[4]))
        else -> error("nndata xiangqi <seed> <games> <nodes> <out>")
    }
}

private fun xiangqiData(seed: Int, games: Int, nodes: Long, out: File) {
    val rnd = Random(seed)
    out.parentFile?.mkdirs()
    val eng = XiangqiEngine(18)
    // -Dpm.nndata.net=1: tự đấu bằng mạng đi kèm (vòng huấn luyện sau)
    if (System.getProperty("pm.nndata.net") == "1") eng.net = XiangqiNet.bundled
    val start = IntArray(90).also { val g = XiangqiGame(); for (i in 0 until 90) it[i] = g.pieceAt(i) }
    out.bufferedWriter().use { w ->
        for (gi in 0 until games) {
            val g = XiangqiGame()
            repeat(2 + rnd.nextInt(9)) { if (g.result == Outcome.ONGOING) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) } }
            eng.clear()
            val rows = ArrayList<String>()
            var result = -1.0; var winStreak = 0; var drawStreak = 0
            while (g.result == Outcome.ONGOING && g.plies < 400) {
                eng.load(start, true, g.history)
                val r = eng.search(SearchLimit(nodes = nodes), null, 0)
                if (r.best < 0) break
                val red = if (g.turn == 0) r.score else -r.score
                val to = (r.best shr 7) and 127
                if (!eng.inCheck() && g.pieceAt(to) == 0 && abs(r.score) < 3000) rows.add("${eng.fen()}|$red")
                if (abs(red) >= 1200) winStreak++ else winStreak = 0
                if (g.plies > 160 && abs(red) <= 15) drawStreak++ else drawStreak = 0
                if (winStreak >= 6) { result = if (red > 0) 1.0 else 0.0; break }
                if (drawStreak >= 12) { result = 0.5; break }
                g.play(r.best)
            }
            if (result < 0) result = when {
                g.result == Outcome.WIN_FIRST && g.reason != EndReason.REPETITION -> 1.0
                g.result == Outcome.WIN_SECOND && g.reason != EndReason.REPETITION -> 0.0
                else -> 0.5
            }
            for (row in rows) w.write("$row|$result\n")
            if (gi % 20 == 0) w.flush()
        }
    }
}
