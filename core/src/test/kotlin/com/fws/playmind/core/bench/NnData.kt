package com.fws.playmind.core.bench

import com.fws.playmind.core.*
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * Sinh dữ liệu huấn luyện mạng đánh giá (tools/nn, workflow nn.yml), từ tự đấu của chính engine:
 *   nndata xiangqi <seed> <games> <nodes> <outFile>
 * Cờ tướng, mỗi dòng: "fen|điểm tìm kiếm theo Đỏ|kết quả theo Đỏ (1 / 0,5 / 0)". Chỉ ghi thế không bị chiếu, nước tốt
 * nhất không ăn quân và điểm chưa phải điểm chiếu bí.
 * Quoridor, Wall Go (2 người), mỗi dòng: "chỉ số đặc trưng cách nhau dấu cách|điểm theo bên đi|kết quả theo bên đi".
 */
fun nnDataMain(args: List<String>) {
    when (args[0]) {
        "xiangqi" -> xiangqiData(args[1].toInt(), args[2].toInt(), args[3].toLong(), File(args[4]))
        "quoridor", "wallgo" -> sparseData(args[0], args[1].toInt(), args[2].toInt(), args[3].toLong(), File(args[4]))
        else -> error("nndata xiangqi|quoridor|wallgo <seed> <games> <nodes> <out>")
    }
}

private fun xiangqiData(seed: Int, games: Int, nodes: Long, out: File) {
    val rnd = Random(seed)
    out.parentFile?.mkdirs()
    val eng = XiangqiEngine(18)
    // -Dpm.nndata.net=1: tự đấu bằng mạng đi kèm (vòng huấn luyện sau)
    eng.net = if (System.getProperty("pm.nndata.net") == "1") XiangqiNet.bundled else null
    val start = IntArray(90).also { val g = XiangqiGame(); for (i in 0 until 90) it[i] = g.pieceAt(i) }
    // Đa dạng thế cờ (dữ liệu cũ quá giống nhau, mạng không gặp các thế lạ khi đấu engine khác):
    // khai cuộc 2..15 nước ngẫu nhiên, và trong 50 nửa nước đầu mỗi nước có xác suất pm.nndata.eps (mặc định 0,08) đi ngẫu nhiên.
    val eps = System.getProperty("pm.nndata.eps")?.toDoubleOrNull() ?: 0.08
    out.bufferedWriter().use { w ->
        for (gi in 0 until games) {
            val g = XiangqiGame()
            repeat(2 + rnd.nextInt(14)) { if (g.result == Outcome.ONGOING) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) } }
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
                if (g.plies < 50 && rnd.nextDouble() < eps) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) }
                else g.play(r.best)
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

private fun sparseData(game: String, seed: Int, games: Int, nodes: Long, out: File) {
    val rnd = Random(seed)
    out.parentFile?.mkdirs()
    val useNet = System.getProperty("pm.nndata.net") == "1"
    val idx = IntArray(160)
    out.bufferedWriter().use { w ->
        for (gi in 0 until games) {
            val rows = ArrayList<Pair<String, Int>>()   // (dòng không có kết quả, bên đi)
            val winner: Int
            if (game == "quoridor") {
                val g = QuoridorGame(2)
                g.net = if (useNet) SmallNet.bundled("quoridor", QuoridorGame.NN_IN) else null
                repeat(rnd.nextInt(7)) { if (g.result == Outcome.ONGOING) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) } }
                while (g.result == Outcome.ONGOING && g.plies < QuoridorGame.MAX_PLIES) {
                    val me = g.turn
                    val r = g.nnSearch(SearchLimit(nodes = nodes))
                    if (r.best < 0) break
                    if (abs(r.score) < 20_000) {
                        val n = g.nnFeatures(me, g.nnDists(), idx)
                        rows.add((0 until n).joinToString(" ") { idx[it].toString() } + "|${r.score}" to me)
                    }
                    if (!g.play(r.best)) break
                }
                winner = if (g.result == Outcome.WIN_FIRST) 0 else if (g.result == Outcome.WIN_SECOND) 1 else -1
            } else {
                val g = WallGoGame(2)
                if (useNet) g.net = SmallNet.bundled("wallgo", WallGoGame.NN_IN)
                while (g.result == Outcome.ONGOING && g.inSetup) { val l = g.legalMoves(); g.play(l[rnd.nextInt(l.size)]) }
                repeat(rnd.nextInt(3)) { if (g.result == Outcome.ONGOING) { val l = g.legalMoves(); if (l.isNotEmpty()) g.play(l[rnd.nextInt(l.size)]) } }
                while (g.result == Outcome.ONGOING && g.plies < 300) {
                    val me = g.turn
                    val r = g.nnSearch(SearchLimit(nodes = nodes))
                    if (r.best < 0) break
                    if (abs(r.score) < 1_000_000) {
                        val n = g.nnFeatures(g.board, me, idx)
                        rows.add((0 until n).joinToString(" ") { idx[it].toString() } + "|${r.score}" to me)
                    }
                    if (!g.play(r.best)) break
                }
                winner = g.winner
            }
            for ((row, me) in rows) w.write("$row|${if (winner < 0) 0.5 else if (winner == me) 1.0 else 0.0}\n")
            if (gi % 20 == 0) w.flush()
        }
    }
}
