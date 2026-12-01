package com.fws.playmind.core.bench

import com.fws.playmind.core.Outcome
import com.fws.playmind.core.SearchLimit
import com.fws.playmind.core.XiangqiEngine
import com.fws.playmind.core.XiangqiGame
import com.fws.playmind.core.XiangqiNet
import kotlin.random.Random

/** Đo tốc độ tìm kiếm cờ tướng (nút/giây, độ sâu đạt được): speed <ms mỗi thế> <số thế> [tệp mạng...]. So đánh giá thủ công, mạng đi kèm và các tệp mạng thêm. */
fun xqSpeedMain(args: List<String>) {
    val ms = args.getOrNull(0)?.toLong() ?: 1000L
    val count = args.getOrNull(1)?.toInt() ?: 12
    val start = IntArray(90).also { val g = XiangqiGame(); for (i in 0 until 90) it[i] = g.pieceAt(i) }
    val rnd = Random(5)
    val positions = (0 until count).map {
        val g = XiangqiGame()
        repeat(6 + rnd.nextInt(40)) { if (g.result == Outcome.ONGOING) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) } }
        g.history.toList()
    }
    val extra = args.drop(2).map { f -> f.substringAfterLast('/') to java.io.File(f).inputStream().use { XiangqiNet.read(it) } }
    for ((name, net) in listOf("thủ công" to null, "mạng" to XiangqiNet.bundled) + extra) {
        val e = XiangqiEngine(20); e.net = net
        e.load(start, true, positions[0]); e.search(SearchLimit(timeMs = 300), null, 0)   // làm nóng JIT
        var nodes = 0L; var depth = 0; var t = 0L
        for (h in positions) {
            e.clear(); e.load(start, true, h)
            val t0 = System.nanoTime()
            val r = e.search(SearchLimit(timeMs = ms), null, 0)
            t += System.nanoTime() - t0; nodes += r.nodes; depth += r.depth
        }
        println("%-9s %8.0f nút/giây  độ sâu TB %.1f".format(name, nodes * 1e9 / t, depth.toDouble() / positions.size))
    }
}
