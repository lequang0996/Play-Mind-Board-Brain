package com.fws.playmind.core

import kotlin.system.exitProcess

private var failures = 0
private fun expect(name: String, cond: Boolean) {
    println((if (cond) "PASS  " else "FAIL  ") + name)
    if (!cond) failures++
}

/** Tọa độ trong các bài test cũ là 0..14 trên bàn 15x15; trên bàn vô hạn dịch về quanh gốc (0,0). */
private fun idx(x: Int, y: Int) = GomokuGame.pack(x - 7, y - 7)
private fun sqName(m: Int) = "" + ('a' + ChessGame.fromSq(m) % 8) + ('1' + ChessGame.fromSq(m) / 8) + ('a' + ChessGame.toSq(m) % 8) + ('1' + ChessGame.toSq(m) / 8)

fun main() {
    // ── Cờ vua: perft theo bộ số chuẩn ──
    val c = ChessGame()
    expect("chess perft start 1-4", (1..4).map { c.perft(it) } == listOf(20L, 400L, 8902L, 197281L))
    c.setFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
    expect("chess perft kiwipete 1-3", (1..3).map { c.perft(it) } == listOf(48L, 2039L, 97862L))
    c.setFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
    expect("chess perft pos3 1-4", (1..4).map { c.perft(it) } == listOf(14L, 191L, 2812L, 43238L))
    c.setFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1")
    expect("chess perft pos4 1-3 (phong cap, nhap thanh)", (1..3).map { c.perft(it) } == listOf(6L, 264L, 9467L))
    // engine bitboard (ChessEngine) phải sinh nước giống hệt luật cờ
    val ce = ChessEngine(12)
    val ceCases = listOf(
        Triple(ChessEngine.START_FEN, 4, 197281L),
        Triple("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1", 3, 97862L),
        Triple("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1", 4, 43238L),
        Triple("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1", 3, 9467L),
        Triple("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8", 3, 62379L),
    )
    expect("chess engine bitboard perft (5 the chuan)", ceCases.all { (fen, d, n) -> ce.setFen(fen); ce.perft(d) == n })
    c.setFen("6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1")
    expect("chess AI chieu het 1 nuoc", c.bestMove(1500) == ChessGame.mk(0, 56))
    c.setFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
    expect("chess hoa do het nuoc (stalemate)", c.result == Outcome.DRAW && c.reason == EndReason.STALEMATE)
    val f = ChessGame()
    fun sq(s: String) = (s[1] - '1') * 8 + (s[0] - 'a')
    val fool = listOf("f2" to "f3", "e7" to "e5", "g2" to "g4", "d8" to "h4").map { f.play(ChessGame.mk(sq(it.first), sq(it.second))) }
    expect("chess fool's mate", fool.all { it } && f.result == Outcome.WIN_SECOND && f.reason == EndReason.CHECKMATE)
    // chiến thuật (bộ WAC), mỗi thế cho 3 giây
    val puzzles = listOf(
        "2rr3k/pp3pp1/1nnqbN1p/3pN3/2pP4/2P3Q1/PPB4P/R4RK1 w - - 0 1" to "g3g6",
        "5rk1/1ppb3p/p1pb4/6q1/3P1p1r/2P1R2P/PP1BQ1P1/5RKN w - - 0 1" to "e3g3",
        "r1bq2rk/pp3pbp/2p1p1pQ/7P/3P4/2PB1N2/PP3PPR/2KR4 w - - 0 1" to "h6h7",
        "5k2/6pp/p1qN4/1p1p4/3P4/2PKP2Q/PP3r2/3R4 b - - 0 1" to "c6c4",
    )
    var solved = 0
    for ((fen, best) in puzzles) { c.setFen(fen); if (sqName(c.bestMove(3000)) == best) solved++ }
    expect("chess tactics $solved/${puzzles.size} (can >= 3)", solved >= 3)
    // sách khai cuộc: nước đầu tiên phải hợp lệ
    val bk = ChessGame(); val first = bk.bestMove(500)
    expect("chess nuoc dau (sach khai cuoc) hop le", first in bk.legalMoves())

    // ── Cờ tướng ──
    val x = XiangqiGame()
    expect("xiangqi perft start 1-3", (1..3).map { x.perft(it) } == listOf(44L, 1920L, 79666L))
    // engine XiangqiEngine phải sinh nước giống hệt luật trong XiangqiGame (thế đầu + 60 thế đánh ngẫu nhiên)
    val xe = XiangqiEngine(12)
    var xeOk = xe.perft(3) == 79666L
    val xr = kotlin.random.Random(7)
    val xStart = IntArray(90) { XiangqiGame().pieceAt(it) }
    repeat(60) {
        val xg = XiangqiGame()
        repeat(xr.nextInt(100)) { val ms = xg.legalMoves(); if (ms.isNotEmpty()) xg.play(ms[xr.nextInt(ms.size)]) }
        if (xg.result == Outcome.ONGOING) {
            xe.load(xStart, true, xg.history)
            if (xe.legalMoves().sorted() != xg.legalMoves().sorted() || xe.perft(2) != xg.perft(2)) xeOk = false
        }
    }
    expect("xiangqi engine sinh nuoc khop luat (perft + 60 the ngau nhien)", xeOk)
    // bộ tích lũy lười của mạng: đánh giá sau chuỗi nước (có tìm kiếm xen giữa) phải bằng tính lại từ đầu
    XiangqiNet.bundled?.let { xn ->
        var lazyOk = true
        val ea = XiangqiEngine(12).also { it.net = xn }; val eb = XiangqiEngine(12).also { it.net = xn }
        repeat(20) {
            val xg = XiangqiGame()
            repeat(10 + xr.nextInt(60)) { val ms = xg.legalMoves(); if (ms.isNotEmpty()) xg.play(ms[xr.nextInt(ms.size)]) }
            if (xg.result != Outcome.ONGOING) return@repeat
            val hist = xg.history.toList(); val cut = hist.size - 1 - xr.nextInt(minOf(6, hist.size))
            eb.clear(); eb.load(xStart, true, hist.subList(0, cut)); eb.search(SearchLimit(nodes = 3000), null, 0)
            for (m in hist.subList(cut, hist.size)) eb.makeMove(m)
            ea.clear(); ea.load(xStart, true, hist)
            if (ea.evaluate() != eb.evaluate()) lazyOk = false
        }
        expect("xiangqi mang: bo tich luy luoi khop tinh lai tu dau (20 the)", lazyOk)
    }
    // mạng chia theo ô tướng (9 nhóm, trọng số ngẫu nhiên): tướng đi thì góc nhìn bên đó tính lại; phải khớp tính từ đầu
    run {
        val hh = 16; val rr = java.util.Random(77)
        val kn = XiangqiNet(hh, 9, IntArray(9 * XiangqiNet.IN * hh) { rr.nextInt(41) - 20 }, ShortArray(hh) { (rr.nextInt(41) - 10).toShort() },
            FloatArray(XiangqiNet.L1 * 2 * hh) { rr.nextFloat() - 0.5f }, FloatArray(XiangqiNet.L1) { rr.nextFloat() - 0.5f },
            FloatArray(XiangqiNet.L1) { rr.nextFloat() - 0.5f }, 0.1f, 400f)
        var kOk = true; var kingMoves = 0
        val ea = XiangqiEngine(12).also { it.net = kn }; val eb = XiangqiEngine(12).also { it.net = kn }
        repeat(60) {
            val xg = XiangqiGame()
            repeat(20 + xr.nextInt(80)) { val ms = xg.legalMoves(); if (ms.isNotEmpty()) xg.play(ms[xr.nextInt(ms.size)]) }
            if (xg.result != Outcome.ONGOING) return@repeat
            val hist = xg.history.toList(); val cut = hist.size - 1 - xr.nextInt(minOf(10, hist.size))
            eb.clear(); eb.load(xStart, true, hist.subList(0, cut)); eb.search(SearchLimit(nodes = 2000), null, 0)
            for (m in hist.subList(cut, hist.size)) eb.makeMove(m)
            ea.clear(); ea.load(xStart, true, hist)
            if (ea.evaluate() != eb.evaluate()) kOk = false
            val g0 = XiangqiGame()
            for ((i, m) in hist.withIndex()) { if (i >= cut && kotlin.math.abs(g0.pieceAt(XiangqiGame.fromSq(m))) == 1) kingMoves++; g0.play(m) }
        }
        expect("xiangqi mang chia theo o tuong: bo tich luy luoi khop tinh lai (60 the, $kingMoves nuoc tuong)", kOk && kingMoves > 0)
    }
    val pin = XiangqiGame()
    pin.setPosition(mapOf(4 to 1, 85 to -1, 40 to 5, 8 to 5), true)
    expect("xiangqi tuong doi mat: xe bi ghim chi di tren cot", pin.legalMoves().filter { XiangqiGame.fromSq(it) == 40 }.all { XiangqiGame.toSq(it) % 9 == 4 })
    val mate = XiangqiGame()
    mate.setPosition(mapOf(3 to 1, 85 to -1, 81 to 5, 72 to 5), false)
    expect("xiangqi chieu bi", mate.result == Outcome.WIN_FIRST && mate.reason == EndReason.CHECKMATE)
    // xe ăn xe đối phương không được bảo vệ: Đỏ xe a1(0) ăn xe đen a10 (81) trên cột a đang mở
    val cap = XiangqiGame()
    cap.setPosition(mapOf(4 to 1, 85 to -1, 0 to 5, 81 to -5, 40 to 7), true)
    val capMove = cap.bestMove(1500)
    expect("xiangqi AI an xe khong duoc bao ve", XiangqiGame.toSq(capMove) == 81 && XiangqiGame.fromSq(capMove) == 0)
    val move = x.bestMove(800)
    expect("xiangqi AI tra nuoc hop le", move in x.legalMoves())

    // ── Cờ caro ──
    val g = GomokuGame()
    for (xx in 3..7) { g.play(idx(xx, 7)); if (xx < 7) g.play(idx(xx, (xx - 3) * 2)) }
    expect("caro 5 quan thang", g.result == Outcome.WIN_FIRST)
    val bb = GomokuGame()
    listOf(idx(3, 5), idx(2, 5), idx(4, 5), idx(8, 5), idx(5, 5), idx(0, 0), idx(6, 5), idx(14, 14), idx(7, 5)).forEach { bb.play(it) }
    expect("caro chan hai dau khong thang", bb.result == Outcome.ONGOING)
    val a = GomokuGame()
    listOf(idx(4, 7), idx(4, 3), idx(5, 7), idx(9, 3), idx(6, 7), idx(12, 12), idx(7, 7), idx(1, 12)).forEach { a.play(it) }
    val m1 = a.bestMove(800)
    expect("caro AI hoan thanh 5", m1 == idx(3, 7) || m1 == idx(8, 7))
    val d = GomokuGame()
    listOf(idx(4, 7), idx(3, 7), idx(5, 7), idx(12, 1), idx(6, 7), idx(12, 12), idx(7, 7)).forEach { d.play(it) }
    // O X X X X _ : đỡ bằng ô thành năm (8,7) hoặc chặn đầu kia (9,7) để dãy năm bị chặn hai đầu (luật dự án)
    val dm = d.bestMove(800)
    expect("caro AI chan day 4", dm == idx(8, 7) || dm == idx(9, 7))
    // VCF: đen đi (7,7) tạo bốn-bốn (hàng ngang và cột dọc đều bị chặn một đầu) => thắng
    val v = GomokuGame()
    listOf(idx(4, 7), idx(3, 7), idx(5, 7), idx(7, 3), idx(6, 7), idx(0, 0), idx(7, 4), idx(14, 0), idx(7, 5), idx(0, 14), idx(7, 6), idx(14, 14))
        .forEach { v.play(it) }
    expect("caro AI tim bon-bon (VCF)", v.bestMove(1500) == idx(7, 7))
    // phòng thủ ba hở
    val o = GomokuGame()
    listOf(idx(7, 7), idx(7, 8), idx(8, 7), idx(8, 8), idx(9, 7)).forEach { o.play(it) }
    val ob = o.bestMove(800)
    expect("caro AI chan ba ho", ob == idx(6, 7) || ob == idx(10, 7) || ob == idx(5, 7) || ob == idx(11, 7))

    expect("caro engine: du lieu tang dan khop tinh lai (300 buoc ngau nhien x 3)", (1..3).all { CaroEngine().fuzz(it, 300) })
    // hình cờ theo luật chặn hai đầu: OXXXX_O (đặt vào _ bị chặn hai đầu) không phải bốn
    run {
        // 9 ô (4 mỗi phía) như hình vẽ, thêm một ô trống ở mỗi đầu cho đủ 11 ô của bảng hình
        fun key(vararg a9: Int): Int { val a = intArrayOf(0, *a9, 0); var k = 0; var pos = 0; for (j in 0 until 11) if (j != 5) { k += a[j] * CaroPat.POW3[pos]; pos++ }; return k }
        fun key11(vararg a: Int): Int { var k = 0; var pos = 0; for (j in 0 until 11) if (j != 5) { k += a[j] * CaroPat.POW3[pos]; pos++ }; return k }
        expect("caro hinh: ba ho, bon, bon chan hai dau",
            CaroPat.PAT[0][key(0, 0, 1, 1, 1, 0, 0, 0, 0)] == CaroPat.F3 &&
            CaroPat.PAT[0][key(0, 2, 1, 1, 1, 0, 0, 0, 0)] == CaroPat.B3 &&
            CaroPat.PAT[0][key(0, 2, 1, 1, 1, 0, 2, 0, 0)] == CaroPat.DEAD &&
            CaroPat.PAT[0][key(0, 2, 1, 1, 1, 1, 0, 2, 0)] == CaroPat.DEAD &&
            CaroPat.PAT[0][key(0, 2, 1, 1, 1, 1, 0, 0, 0)] == CaroPat.B4 &&
            CaroPat.PAT[0][key(0, 0, 1, 1, 1, 0, 1, 0, 0)] == CaroPat.B4 &&
            CaroPat.PAT[0][key(0, 0, 0, 1, 1, 1, 1, 0, 0)] == CaroPat.F4 &&
            CaroPat.PAT[0][key(2, 1, 1, 1, 1, 1, 1, 2, 0)] == CaroPat.DEAD &&
            CaroPat.PAT[0][key(0, 1, 1, 1, 1, 1, 1, 2, 0)] == CaroPat.F5 &&
            CaroPat.PAT[0][key11(2, 1, 1, 1, 1, 0, 2, 0, 0, 0, 0)] == CaroPat.DEAD &&
            CaroPat.PAT[0][key11(2, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0)] == CaroPat.F5 &&
            CaroPat.PAT[1][key(0, 0, 2, 2, 2, 0, 0, 0, 0)] == CaroPat.F3)
    }
    // ── Cờ caro bàn vô hạn ──
    val fx = 5000; val fy = -3000
    val far = GomokuGame()
    for (i in 0 until 5) { far.play(GomokuGame.pack(fx + i, fy)); if (i < 4) far.play(GomokuGame.pack(fx + i, fy + 2 + i * 3)) }
    expect("caro vo han: thang o toa do xa goc", far.result == Outcome.WIN_FIRST && far.winLine.size == 5)
    val neg = GomokuGame()
    for (i in 0 until 5) { neg.play(GomokuGame.pack(-20, -30 - i)); if (i < 4) neg.play(GomokuGame.pack(-10 + i * 2, -3)) }
    expect("caro vo han: thang theo cot, toa do am", neg.result == Outcome.WIN_FIRST)
    val six = GomokuGame()
    listOf(1, 2, 3, 5, 6).forEachIndexed { i, x -> six.play(GomokuGame.pack(x, 0)); six.play(GomokuGame.pack(x, 10 + i * 3)) }
    six.play(GomokuGame.pack(4, 0))
    expect("caro vo han: 6 quan lien tiep van thang", six.result == Outcome.WIN_FIRST && six.winLine.size == 6)
    val dup = GomokuGame()
    dup.play(GomokuGame.pack(0, 0))
    expect("caro vo han: khong dat len o da co / ngoai pham vi", !dup.play(GomokuGame.pack(0, 0)) && !dup.play(Int.MAX_VALUE) && !dup.play(-1))
    // AI trên bàn vô hạn: hoàn thành 5 ở xa gốc tọa độ
    val fa = GomokuGame()
    listOf(4 to 7, 4 to 3, 5 to 7, 9 to 3, 6 to 7, 12 to 12, 7 to 7, 1 to 12).forEach { (x, y) -> fa.play(GomokuGame.pack(fx + x, fy + y)) }
    val fm = fa.bestMove(800)
    expect("caro vo han: AI hoan thanh 5 o xa goc", fm == GomokuGame.pack(fx + 3, fy + 7) || fm == GomokuGame.pack(fx + 8, fy + 7))
    // AI khi quân rải rộng hơn cửa sổ 24: vẫn thấy hàng bốn của mình dù nước vừa đi của đối thủ ở rất xa
    val wide = GomokuGame()
    val xs = listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0)
    val os = listOf(40 to 40, -40 to 35, 35 to -38, -30 to -30)
    for (i in xs.indices) { wide.play(GomokuGame.pack(xs[i].first, xs[i].second)); wide.play(GomokuGame.pack(os[i].first, os[i].second)) }
    val wm = wide.bestMove(800)
    expect("caro vo han: AI thang hang bon khi quan rai rong", wm == GomokuGame.pack(-1, 0) || wm == GomokuGame.pack(4, 0))
    val ai = GomokuGame()
    var legalAll = true
    var n = 0
    while (n < 30 && ai.result == Outcome.ONGOING) { val m = ai.bestMove(60); if (!ai.play(m)) legalAll = false; n++ }
    expect("caro vo han: bot tu choi toi 30 nuoc deu hop le", legalAll && ai.plies >= 9)

    // ── Sudoku ──
    for (lv in SudokuLevel.values()) {
        var unique = true; var valid = true
        for (i in 0 until 6) {
            val sg = SudokuGame.createClassic(lv, kotlin.random.Random(100L * lv.ordinal + i))
            if (SudokuSolver().count(sg.givens, 2) != 1) unique = false
            for (k in 0 until 81) if (sg.givens[k] != 0 && sg.givens[k] != sg.solution[k]) valid = false
            for (r in 0 until 9) if ((0 until 9).map { sg.solution[r * 9 + it] }.toSet().size != 9) valid = false
        }
        expect("sudoku $lv: de co dung 1 nghiem va loi giai hop le", unique && valid)
    }
    expect("sudoku EASY/MEDIUM giai duoc bang o duy nhat", listOf(SudokuLevel.EASY, SudokuLevel.MEDIUM).all { lv ->
        (0 until 5).all { SudokuGenerator.solvableBySingles(SudokuGame.createClassic(lv, kotlin.random.Random(900L + it)).givens) } })
    // Đề chuẩn: mỗi khối 3x3 đúng 1 số cho sẵn
    expect("sudoku: moi khoi 3x3 chi goi y 1 so (ca ban 9 so)", (0 until 20).all { seed ->
        val g = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(500L + seed))
        g.givens.count { it != 0 } == 9 && (0 until 9).all { b ->
            (0 until 9).count { k -> g.givens[((b / 3) * 3 + k / 3) * 9 + (b % 3) * 3 + k % 3] != 0 } == 1 } &&
            (0 until 81).all { g.givens[it] == 0 || g.givens[it] == g.solution[it] }
    })
    val sd = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(3))
    val se = (0 until 81).first { sd.givens[it] == 0 }
    // số trùng với một số cho sẵn cùng hàng/cột/khối => chắc chắn sai
    val sw = SudokuGame.peerCells(se).map { sd.givens[it] }.first { it != 0 }
    expect("sudoku: dien sai tinh 1 loi va hien do", sd.place(se, sw) == SudokuPlace.MISTAKE && sd.mistakes == 1 && sd.isWrong(se))
    expect("sudoku: hoan tac", sd.undo() && sd.cells[se] == 0)
    expect("sudoku: dien dung va thang khi du 81 o", run { for (i in 0 until 81) if (sd.cells[i] != sd.solution[i]) sd.place(i, sd.solution[i]); sd.status == SudokuStatus.WON })
    val sl = SudokuGame.create(SudokuLevel.EASY, kotlin.random.Random(4))
    for (e in (0 until 81).filter { sl.givens[it] == 0 && SudokuGame.peerCells(it).any { p -> sl.givens[p] != 0 } }.take(3))
        sl.place(e, SudokuGame.peerCells(e).map { sl.givens[it] }.first { it != 0 })
    // một lời giải khác lời giải mẫu vẫn được chấp nhận: hoán đổi hai chữ số không xuất hiện trong ô cho sẵn
    val alt = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(8))
    val freeDigits = (1..9).filter { d -> alt.givens.none { it == d } }
    val altOk = freeDigits.size < 2 || run {
        val a = freeDigits[0]; val b = freeDigits[1]
        for (i in 0 until 81) if (!alt.isGiven(i)) alt.place(i, when (alt.solution[i]) { a -> b; b -> a; else -> alt.solution[i] })
        alt.status == SudokuStatus.WON && alt.mistakes == 0
    }
    expect("sudoku: chap nhan moi loi giai dung luat", altOk)
    // gợi ý điền nốt ô cuối cùng và thắng ván
    val dz = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(9))
    val lastFree = (0 until 81).last { !dz.isGiven(it) }
    for (i in 0 until 81) if (!dz.isGiven(i) && i != lastFree) dz.place(i, dz.solution[i])
    expect("sudoku: o hien tai hop le khi dien theo loi giai", (0 until 81).none { dz.isWrong(it) } && dz.hint() >= 0 && dz.status == SudokuStatus.WON)
    // gợi ý theo gói: giới hạn max do app truyền (tháng 5, năm 10); lưu/khôi phục giữ số gợi ý đã dùng
    val dh = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(11))
    val hs = (1..5).map { dh.hint(-1, 5) }
    val dh2 = SudokuGame.create(SudokuLevel.MEDIUM, kotlin.random.Random(11)).also { it.restore(dh.encode()) }
    expect("sudoku: goi y toi da theo goi", hs.all { it >= 0 } && dh.hint(-1, 5) == -1 && dh.hintsUsed == 5 && dh.hint(-1, 10) >= 0 && dh2.hintsUsed == 5 && (0 until 81).none { dh.isWrong(it) })
    expect("sudoku: sai nhieu loi van khong thua, chi dem loi", sl.status == SudokuStatus.PLAYING && sl.mistakes == 3)

    // ── Xếp hình 7 mảnh (tangram) ──
    run {
        val area = { p: DoubleArray -> var a = 0.0; val n = p.size / 2; for (i in 0 until n) { val j = (i + 1) % n; a += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1] }; a / 2 }
        expect("tangram: 7 manh tong dien tich 8, moi goc xoay/lat deu nguoc chieu kim dong ho",
            (0 until 8).all { r -> listOf(false, true).all { f -> kotlin.math.abs(Tangram.KINDS.sumOf { area(Tangram.shape(it, r, f, 0.0, 0.0)) } - 8.0) < 1e-9 } })
        val t0 = System.nanoTime()
        val ses = Tangram.session(kotlin.random.Random(42))
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("      tangram: 10 de trong $ms ms, do dac: " + ses.joinToString(" ") { "%.2f".format(it.compactness) })
        expect("tangram: sinh du 10 de, vua khung, khong chong manh", ses.size == 10 && ses.all { p -> p.width <= 6.61 && p.height <= 6.61 &&
            p.pieces.indices.all { i -> (i + 1 until 7).none { j -> Tangram.overlap(p.pieces[i].poly, p.pieces[j].poly) } } })
        expect("tangram: de dau dac hon de cuoi", ses.first().compactness > ses.last().compactness)
        val pz = ses[3]
        expect("tangram: ghep dung dap an thi khop", Tangram.coverError(pz.pieces.map { it.poly }, pz) < Tangram.SOLVED_ERROR)
        val moved = pz.pieces.mapIndexed { i, p -> if (i == 0) Tangram.shape(p.kind, p.rot, p.flip, p.cx + 0.5, p.cy) else p.poly }
        expect("tangram: lech mot manh thi chua khop", Tangram.coverError(moved, pz) > Tangram.SOLVED_ERROR)
        expect("tangram: thieu mot manh thi chua khop", Tangram.coverError(pz.pieces.drop(1).map { it.poly }, pz) > Tangram.SOLVED_ERROR)
        val p0 = pz.pieces[0]; val off = Tangram.shape(p0.kind, p0.rot, p0.flip, p0.cx + 0.15, p0.cy - 0.1)
        val (dx, dy) = Tangram.snap(off, pz.pieces.flatMap { it.poly.toList() }.toDoubleArray(), 0.3)
        expect("tangram: hit manh ve dinh gan nhat", kotlin.math.abs(dx + 0.15) < 1e-9 && kotlin.math.abs(dy - 0.1) < 1e-9)
        expect("tangram: co dinh vien ngoai", pz.outlineVertices.size >= 6)
        val easy = Tangram.session(kotlin.random.Random(5), 0); val hard = Tangram.session(kotlin.random.Random(5), 6)
        expect("tangram: cap De 4 manh, Sieu viet 10 manh", easy.all { it.pieces.size == 4 } && hard.all { it.pieces.size == 10 })
        expect("tangram: de 10 manh ghep dung thi khop", Tangram.coverError(hard[9].pieces.map { it.poly }, hard[9]) < Tangram.SOLVED_ERROR)
    }

    // ── Cờ cối xay ──
    run {
        expect("morris: 24 diem, 16 coi xay, 32 duong noi", MorrisGame.MILLS.size == 16 && MorrisGame.ADJ.sumOf { it.size } == 64)
        val g = MorrisGame()
        expect("morris: dat quan dau tien co 24 nuoc", g.legalMoves().size == 24)
        // Đen đặt 0, 1, 2 (cối xay hàng trên ngoài); Trắng đặt 8, 9 -> Đen tạo cối xay được ăn 8 hoặc 9
        for (m in listOf(0, 8, 1, 9)) g.play(MorrisGame.enc(-1, m, MorrisGame.NO_CAP))
        val caps = g.legalMoves().filter { MorrisGame.toOf(it) == 2 }.map { MorrisGame.capOf(it) }.toSet()
        expect("morris: tao coi xay thi duoc an quan khong nam trong coi xay", caps == setOf(8, 9))
        // bot tự đấu luôn kết thúc
        var ended = 0
        for (seed in 1..3) {
            val h = MorrisGame(); val r = kotlin.random.Random(seed); var guard = 0
            while (h.result == Outcome.ONGOING && guard++ < 400) { val mv = h.levelMove(BotLevel.of(seed), 0, r); if (mv < 0 || !h.play(mv)) break }
            if (h.result != Outcome.ONGOING) ended++
        }
        expect("morris: bot tu dau ket thuc (3/3)", ended == 3)
    }

    // ── Sudoku mỗi ngày một đề: cùng ngày cùng đề, lưu / khôi phục giữ nguyên ──
    run {
        val a = SudokuGame.daily(20_000L, SudokuLevel.MEDIUM); val b = SudokuGame.daily(20_000L, SudokuLevel.MEDIUM)
        val c = SudokuGame.daily(20_001L, SudokuLevel.MEDIUM)
        expect("sudoku: cung ngay cung de, khac ngay khac de", a.givens.contentEquals(b.givens) && !a.givens.contentEquals(c.givens))
        val empty = (0 until 81).first { !a.isGiven(it) }
        a.place(empty, a.solution[empty]); a.toggleNote((0 until 81).first { a.cells[it] == 0 }, 5)
        val r = SudokuGame.daily(20_000L, SudokuLevel.MEDIUM)
        expect("sudoku: luu va khoi phuc tien do", r.restore(a.encode()) && r.cells.contentEquals(a.cells) && r.notes.contentEquals(a.notes) && r.filledCount() == a.filledCount())
        expect("sudoku: tu choi du lieu cua de khac", !c.restore(a.encode()) || c.givens.contentEquals(a.givens))
    }

    // ── Lục giác trí nhớ ──
    run {
        expect("hexagon: 19 o, 27 duong 3 o", Hexagon.AX.size == 19 && Hexagon.LINES.size == 27)
        val (v, t) = Hexagon.deal(kotlin.random.Random(5))
        expect("hexagon: de co 2-5 dap an", Hexagon.solutions(v, t).size in 2..5)
        val m = HexagonMatch(intArrayOf(6, 0), 3L, botPickMs = 300); m.simulate()
        expect("hexagon: Sieu viet thang De", m.winner == 0)
        // người: bấm chuông, chọn sai bộ thì -1
        val h = HexagonMatch(intArrayOf(-1, -1), 9L)
        h.tick(Hexagon.MEMO_MS)
        h.buzz(0)
        val bad = Hexagon.LINES.first { it !in h.solutions }
        for (c in Hexagon.cellsOf(bad)) h.pick(0, c)
        expect("hexagon: tra loi sai bi tru 1 diem", h.scores[0] == -1 && h.phase == HexPhase.FIND)
    }

    // ── Công thức cao thấp ──
    run {
        val A = HiLoGame.OP_ADD; val S = HiLoGame.OP_SUB; val M = HiLoGame.OP_MUL; val D = HiLoGame.OP_DIV
        fun near(x: Double, y: Double) = kotlin.math.abs(x - y) < 1e-3
        expect("hilo: √4 ÷ 7 + 9 − 8 = 1,286", near(HiLoGame.evaluate(intArrayOf(4, 7, 9, 8), 1, intArrayOf(D, A, S)), 1.2857))
        expect("hilo: 8 × 3 ÷ 1 − 4 = 20", near(HiLoGame.evaluate(intArrayOf(8, 3, 1, 4), 0, intArrayOf(M, D, S)), 20.0))
        expect("hilo: 10 × 6 ÷ √4 − 9 = 21", near(HiLoGame.evaluate(intArrayOf(10, 6, 4, 9), 4, intArrayOf(M, D, S)), 21.0))
        expect("hilo: √9 ÷ 6 × 10 − 4 = 1", near(HiLoGame.evaluate(intArrayOf(9, 6, 10, 4), 1, intArrayOf(D, M, S)), 1.0))
        expect("hilo: bat buoc dung het can, moi can mot so", HiLoGame.valueOf(HiLoGame.code(0, 0, 1), intArrayOf(1, 2, 3, 4), intArrayOf(A, S, D), 2).isNaN() && !HiLoGame.valueOf(HiLoGame.code(0, 0, 3), intArrayOf(1, 2, 3, 4), intArrayOf(A, S, D), 2).isNaN())
        expect("hilo: chia cho 0 khong hop le", HiLoGame.evaluate(intArrayOf(5, 0, 1, 1), 0, intArrayOf(D, A, A)).isNaN())
        // ví dụ trong ảnh: 4 thẻ 10, 6, 4, 9 với × ÷ − và một √ ghép được đúng 1 (√9 ÷ 6 × 10 − 4)
        val d = HiLoGame.best(intArrayOf(10, 6, 4, 9), intArrayOf(M, D, S), 1)
        expect("hilo: tim bieu thuc tot nhat (Low = 1 dung)", d[1] < 1e-9)
        // bot tự đấu: tổng chip luôn bằng 50 × số người, ván kết thúc
        var okChips = true; var ended = 0; var okOps = true; var okCap = true; var okHands = true
        for (seed in 1..6) {
            val g = HiLoGame(4 + seed % 5); val r = kotlin.random.Random(seed)
            var guard = 0
            while (g.result == Outcome.ONGOING && guard++ < 20000) {
                val mv = g.levelMove(BotLevel.of(seed % 7), 0, r)
                check(g.play(mv)) { "hilo: nuoc bot khong hop le $mv o pha ${g.phase}" }
                if (g.phase == HiLoPhase.DEAL || g.phase == HiLoPhase.OVER) if (g.chips.sum() != HiLoGame.START_CHIPS * g.players) okChips = false
                if (g.phase == HiLoPhase.BET) for (p in 0 until g.players) if (g.active(p)) {
                    // luật 30/11: luôn đúng 3 phép, không bao giờ bỏ ÷, đủ 2 hoặc 4 thẻ số
                    if (g.ops[p].size != 3 || HiLoGame.OP_DIV !in g.ops[p] || g.pendingDiscard[p] != 0 || g.nums[p].size !in intArrayOf(2, 3, 4) || g.sqrtN[p] > g.betRound - 1 || g.ops[p].count { it == HiLoGame.OP_MUL } > g.betRound - 1) okOps = false
                }
                if (g.phase == HiLoPhase.BET) { val cap = (0 until g.players).filter { g.active(it) }.minOf { g.chips[it] + g.roundBet[it] }; if (g.currentBet > cap) okCap = false }
                if (g.hand > HiLoGame.MAX_HANDS) okHands = false
            }
            if (g.result != Outcome.ONGOING && g.winner >= 0) ended++
        }
        expect("hilo: bao toan chip giua cac van bai", okChips)
        expect("hilo: tran ket thuc sau toi da 5 van bai, co nguoi thang (6/6)", ended == 6 && okHands)
        expect("hilo: luon 3 phep, x chi bo + hoac -, khong bo chia", okOps)
        expect("hilo: muc cuoc khong vuot nguoi it chip nhat", okCap)
    }

    // ── Lãnh địa đồng cỏ ──
    run {
        expect("meadow: 96 manh, 21 o dac biet", MeadowGame.ORDER.size == 96 && MeadowGame.SPECIAL_CELLS.size == 21)
        expect("meadow: so huong X=1, I5=2, F=8, O=1", MeadowGame.ORIENTS[18].size == 1 && MeadowGame.ORIENTS[10].size == 2 && MeadowGame.ORIENTS[9].size == 8 && MeadowGame.ORIENTS[5].size == 1)
        val g = MeadowGame(2)
        g.play(MeadowGame.BASE + 0 * 30 + 0); g.play(MeadowGame.BASE + 0 * 30 + 3)
        expect("meadow: het pha o nen sang vong 1", g.phase == MeadowPhase.TURN && g.round == 1 && g.turn == 0)
        // người 0 đặt ô đơn sát ô (2,0) chạm đất người 1 ở (3,0): sai luật
        expect("meadow: khong duoc cham canh dat doi thu", !g.canPlace(0, intArrayOf(2)) && g.canPlace(0, intArrayOf(1)))
        expect("meadow: phai cham dat minh", !g.canPlace(0, intArrayOf(30 * 5 + 5)))
        // hình vuông lớn nhất
        val h = MeadowGame(2)
        for (y in 10 until 14) for (x in 10 until 14) h.owner[y * 30 + x] = 1
        h.owner[10 * 30 + 9] = 1
        expect("meadow: hinh vuong 4x4 = 3 diem", h.largestSquare(1) == 4 && h.points(1) == 3)
        // chiếm ô đặc biệt: ô Piece (18, 11)
        val k = MeadowGame(2)
        k.play(MeadowGame.BASE + 11 * 30 + 17); k.play(MeadowGame.BASE + 0)
        for (c in intArrayOf(10 * 30 + 17, 10 * 30 + 18, 10 * 30 + 19, 11 * 30 + 19, 12 * 30 + 17)) k.owner[c] = 0
        val before = k.pieces[0]
        // đặt ô đơn (18, 12) sẽ bao kín (18, 11) — cần mảnh ô đơn ở đầu hàng chờ
        k.queue.add(0, 0)
        val ok = k.play(MeadowGame.place(0, 12 * 30 + 18))
        expect("meadow: bao kin o Piece thi nhan Piece", ok && k.owner[11 * 30 + 18] == 0 && k.pieces[0] == before + MeadowGame.PIECE_GAIN)
        // ván 8 bot trọn vẹn: không treo, mọi nước hợp lệ, kết thúc có điểm
        val t0 = System.nanoTime()
        val lv = BotLevel.entries
        val w = IntArray(7); val pts = IntArray(7)
        var illegal = 0; var games = 0
        for (seed in 0 until 3) {
            val gm = MeadowGame(7)
            val r = kotlin.random.Random(seed)
            var guard = 0
            while (!gm.over && guard++ < 3000) {
                val m = gm.levelMove(lv[gm.turn], 300, r)
                if (!gm.play(m)) { illegal++; gm.play(MeadowGame.DISCARD) }
            }
            games++
            if (gm.winner >= 0) w[gm.winner]++
            for (p in 0 until 7) pts[p] += gm.finalPoints[p]
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("      meadow: 3 van 7 bot (De..Sieu viet) trong $ms ms, thang theo cap ${w.toList()}, diem ${pts.toList()}")
        expect("meadow: van bot ket thuc, khong nuoc sai", illegal == 0 && games == 3)
        expect("meadow: Sieu viet + Thach dau diem cao hon De + TB", pts[6] + pts[5] > pts[0] + pts[1])
    }

    // ── Mã đi tuần ──
    run {
        val g = KnightTourGame()
        expect("knight: chua dat ma thi moi o deu choi duoc", g.moves().size == 64)
        expect("knight: dat ma o goc a8 (o 0)", g.play(0) && g.knight == 0 && g.order[0] == 1)
        expect("knight: tu goc chi 2 nuoc", g.moves().sorted() == listOf(10, 17))
        expect("knight: nuoc khong phai hinh L bi tu choi", !g.play(1) && !g.play(9))
        expect("knight: di toi o 17", g.play(17) && g.order[17] == 2)
        expect("knight: khong quay lai o da di", !g.play(0))
        expect("knight: lui nuoc", g.undo() && g.knight == 0 && g.order[17] == 0)
        expect("knight: khong lui duoc o xuat phat", !g.undo() && g.knight == 0)
        val dd = KnightTourGame.daily(20000)
        expect("knight: de moi ngay = o xuat phat co dinh theo ngay", dd.steps == 1 && dd.knight == KnightTourGame.daily(20000).knight && (20000L..20030L).map { KnightTourGame.daily(it).knight }.toSet().size > 10)
        // goi y lien tiep phai di het ban tu moi o xuat phat
        var all = true; val t0 = System.nanoTime(); var worst = 0L
        for (s in 0 until 64) {
            val h = KnightTourGame(); h.play(s)
            while (!h.solved) {
                val a = System.nanoTime()
                val mv = h.hint(); worst = maxOf(worst, System.nanoTime() - a)
                if (mv < 0 || !h.play(mv)) { all = false; break }
            }
        }
        println("      knight: goi y di het ban tu 64 o trong ${(System.nanoTime() - t0) / 1_000_000} ms, goi y cham nhat ${worst / 1_000_000} ms")
        expect("knight: goi y luon dan toi loi giai tron ven tu moi o", all)
        // ngo cut: o goc 0 chi co 2 loi vao (10, 17); di qua ca hai ma khong vao 0 thi khong con duong di het ban
        val d = KnightTourGame()
        expect("knight: di 10-25-19-2-17", d.play(10) && d.play(25) && d.play(19) && d.play(2) && d.play(17))
        expect("knight: the khong con duong di het ban -> goi y -1, khong tinh luot", d.hint() == -1 && d.hintsUsed == 0)
        val enc = KnightTourGame.decode(d.encode())
        expect("knight: luu / khoi phuc giu nguyen duong di", enc != null && enc.pathCopy().contentEquals(d.pathCopy()) && enc.hintsUsed == d.hintsUsed)
        val w = KnightTourGame(); w.play(0); while (!w.solved) w.play(w.hint())
        expect("knight: du 64 o thi thang, het nuoc", w.solved && w.moves().isEmpty() && !w.stuck && (0 until 64).all { w.order[it] in 1..64 })
    }

    // ── Khối gỗ ghép chữ ──
    run {
        val okLists = WordBlocks.THEMES.all { th -> th.words.size >= 25 && th.words.all { Regex("[A-Z]{3,8}").matches(it) } }
        expect("wordblocks: moi chu de >= 25 tu A-Z 3-8 chu", okLists)
        val g = WordBlocks.generate(kotlin.random.Random(11), "countries")
        expect("wordblocks: 7 dap an thuoc chu de, khoi = dung chu cai dap an",
            g.answers.size == 7 && g.answers.toSet().size == 7 && g.answers.all { it in g.theme.words } &&
                g.blocks.sorted() == g.answers.joinToString("").toList().sorted())
        // ghép đúng từng đáp án bằng cách chạm các khối
        fun spell(w: String) { for (ch in w) { val i = g.blocks.indices.first { !g.used[it] && g.blocks[it] == ch }; g.tap(i) } }
        spell(g.answers[0])
        expect("wordblocks: ghep dap an thu nhat", g.submit() == WordBlocksGame.Submit.OK && g.found.size == 1)
        spell(g.answers[1].take(2)); g.tap(g.current.last())
        expect("wordblocks: cham lai khoi thi go ra", g.current.size == 1)
        g.clear()
        expect("wordblocks: tra tu ve khoi", g.unfind(0) && g.found.isEmpty() && g.used.none { it })
        val g2 = WordBlocksGame(WordBlocks.theme("countries"), listOf("PERU"), "PERUXYZ".toCharArray())
        g2.tap(4); g2.tap(5); g2.tap(6)
        val r1 = g2.submit(); g2.clear(); g2.tap(0); g2.tap(1)
        val r2 = g2.submit(); g2.tap(2); g2.tap(3)
        expect("wordblocks: tu ngoai chu de / qua ngan bi tu choi, PERU duoc nhan",
            r1 == WordBlocksGame.Submit.NOT_IN_THEME && r2 == WordBlocksGame.Submit.TOO_SHORT && g2.submit() == WordBlocksGame.Submit.OK)
        for (a in g.answers) { spell(a); g.submit() }
        expect("wordblocks: ghep du 7 tu thi xong, het khoi", g.solved && g.used.all { it })
        val sizes = (0 until 50).map { WordBlocks.generate(kotlin.random.Random(it)).blocks.size }
        expect("wordblocks: so khoi trong khoang 21-56", sizes.all { it in 21..56 })
        // đề trong ảnh người chơi gửi (Thành phố, 42 khối): duy nhất PARIS VIENNA ATHENS TORONTO HAVANA MILAN HAMBURG
        val shot = "RARREAMUNBAAPAOTVGIAAOSLVHSAHTHINENMNONNTI".toCharArray()
        expect("wordblocks: de mau Thanh pho co dung 1 loi giai", WordBlocks.countSolutions(WordBlocks.theme("cities"), shot, 5) == 1)
        val g3 = WordBlocksGame(WordBlocks.theme("cities"), "PARIS VIENNA ATHENS TORONTO HAVANA MILAN HAMBURG".split(" "), shot)
        for (ch in "HANOI") { val i = g3.blocks.indices.first { !g3.used[it] && g3.blocks[it] == ch }; g3.tap(i) }
        expect("wordblocks: HANOI dung chu de nhung khong phai dap an", g3.submit() == WordBlocksGame.Submit.NOT_ANSWER)
        val t0 = System.nanoTime()
        val many = (0 until 60).map { WordBlocks.generate(kotlin.random.Random(1000 + it)) }
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("      wordblocks: 60 de trong $ms ms")
        val g4 = WordBlocks.generate(kotlin.random.Random(77))
        g4.tap(0)
        val h1 = g4.hint(); val h2 = g4.hint()
        expect("wordblocks: goi y tu xep 2 tu dap an, bo tu dang ghep do", h1 == g4.answers[0] && h2 == g4.answers[1] && g4.current.isEmpty() && g4.found.size == 2 && g4.hintsUsed == 2)
        expect("wordblocks: moi de sinh ra co dung 1 loi giai", many.all { WordBlocks.countSolutions(it.theme, it.blocks, 2) == 1 })
    }

    // ── Cờ caro mù ──
    run {
        val P = BlindCaroGame.Companion
        val b = BlindCaroGame()
        expect("caro mu: X chon mau tu do", b.forcedColor == -1 && b.play(P.pack(0, 0, 2)))
        expect("caro mu: O phai cung mau quan vua dat", b.forcedColor == 2 && !b.play(P.pack(1, 0, 1)) && b.play(P.pack(1, 0, 2)))
        expect("caro mu: khong dat de len o da co quan", !b.play(P.pack(0, 0, 3)) && !b.play(P.pack(1, 0, 3)))
        // X đặt 5 quân hàng y = 2 với màu khác nhau, O đặt chỗ khác → X thắng dù màu lẫn lộn
        val w = BlindCaroGame()
        for (i in 0 until 5) {
            w.play(P.pack(i, 2, i % 4))
            if (w.result == Outcome.ONGOING) w.play(P.pack(i, 5, w.forcedColor))
        }
        expect("caro mu: 5 quan cua X (khac mau) thang", w.result == Outcome.WIN_FIRST && w.inner.winLine.size == 5)
        // dãy 5 của X bị O chặn hai đầu thì không thắng (luật caro)
        val k = BlindCaroGame()
        k.play(P.pack(0, 0, 0)); k.play(P.pack(-1, 0, 0))
        k.play(P.pack(1, 0, 1)); k.play(P.pack(5, 0, 1))
        for (i in 2..4) { k.play(P.pack(i, 0, 3)); if (i < 4) k.play(P.pack(i, 3, 3)) }
        expect("caro mu: bi chan hai dau khong thang", k.result == Outcome.ONGOING)
        // bot: nước hợp lệ, đúng màu bắt buộc; chặn được bốn của người đi trước
        val t = BlindCaroGame()
        var botOk = true
        val rr = kotlin.random.Random(3)
        repeat(12) { if (t.result == Outcome.ONGOING) { val m = t.levelMove(BotLevel.of(it % 7), 100, rr); val f = t.forcedColor; if (m < 0 || (f >= 0 && P.color(m) != f) || !t.play(m)) botOk = false } }
        expect("caro mu: bot di hop le va dung mau", botOk)
        val c = t.copyGame()
        expect("caro mu: sao chep van giu nguyen lich su", c.history == t.history && c.turn == t.turn && c.forcedColor == t.forcedColor)
    }

    // ── Ma phương 7x7 ──
    run {
        val mr = kotlin.random.Random(5)
        // mọi (ô, số) đều có lời giải trong họ toàn chéo
        var allOk = true
        for (cell in 0 until 49) for (v in 1..49) {
            val sol = MagicSquareGame.solve(listOf(cell to v), emptyList(), mr)
            if (sol == null || sol[cell] != v || !MagicSquareGame.isMagic(sol)) allOk = false
        }
        expect("magic: moi o, moi so cho san deu co loi giai (49x49)", allOk)
        expect("magic: de theo ngay co dinh va hop le", (0L until 30L).all { d -> val a = MagicSquareGame.daily(20000 + d); val b = MagicSquareGame.daily(20000 + d); a.givenCell == b.givenCell && a.givenValue == b.givenValue && a.cells[a.givenCell] == a.givenValue })
        expect("magic: tu choi bang sai luat", !MagicSquareGame.isMagic(IntArray(49) { it + 1 }))
        // điền theo một lời giải → thắng; chuyển số sang ô khác; không sửa ô cho sẵn
        val mg = MagicSquareGame.daily(20500)
        val sol = MagicSquareGame.solve(listOf(mg.givenCell to mg.givenValue), emptyList(), mr)!!
        val free = (0 until 49).filter { it != mg.givenCell }
        expect("magic: khong sua o cho san", !mg.place(mg.givenCell, if (mg.givenValue == 1) 2 else 1) && !mg.erase(mg.givenCell))
        mg.place(free[0], sol[free[1]]); mg.place(free[1], sol[free[1]])
        expect("magic: dat lai so da dung thi chuyen o", mg.cells[free[0]] == 0 && mg.cells[free[1]] == sol[free[1]])
        for (i in free) mg.place(i, sol[i])
        expect("magic: dien du theo loi giai thi thang", mg.status == MagicStatus.WON && mg.rowSum(3) == 175 && mg.diagSum(1) == 175)
        // lời giải khác (đổi vai L1/L2, hoán vị khác) cũng được chấp nhận
        val alt = MagicSquareGame.solve(listOf(mg.givenCell to mg.givenValue), emptyList(), kotlin.random.Random(77))!!
        val mg2 = MagicSquareGame(mg.givenCell, mg.givenValue)
        for (i in free) mg2.place(i, alt[i])
        expect("magic: chap nhan moi loi giai dung luat", mg2.status == MagicStatus.WON)
        // gợi ý: giữ ô khóa, thắng sau đủ gợi ý; lưu / khôi phục
        val mh = MagicSquareGame.daily(20600)
        mh.place((mh.givenCell + 1) % 49, if (mh.givenValue == 49) 48 else mh.givenValue + 1)
        var hints = 0
        while (mh.status == MagicStatus.PLAYING && hints < 60) { if (mh.hint(-1, mr) < 0) break; hints++ }
        expect("magic: goi y dan toi loi giai ($hints goi y)", mh.status == MagicStatus.WON && hints <= 48 && mh.hintsUsed == hints)
        val ms = MagicSquareGame.daily(20700); ms.place((ms.givenCell + 3) % 49, 7.let { if (it == ms.givenValue) 8 else it }); ms.hint(-1, mr)
        val back = MagicSquareGame.decode(ms.encode())
        expect("magic: luu va khoi phuc van", back != null && back.cells.contentEquals(ms.cells) && back.locked.contentEquals(ms.locked) && back.hintsUsed == 1)
    }

    // ── Wall Go ──
    expect("wallgo: thu tu dat quan 2/3/4 nguoi", (2..4).all { p -> val o = WallGoGame.setupOrder(p); (0 until p).all { q -> o.count { it == q } == WallGoGame.stonesPerPlayer(p) } })
    val wgw = WallGoGame(2)
    expect("wallgo: tu choi nuoc di bat hop le", !wgw.play(49) && !wgw.play(-1) && !wgw.play(WallGoGame.mvMove(0, 1, 0)) && wgw.play(24) && !wgw.play(24))
    var wgOk = true; var wgFinished = true; var wgReplay = true
    val wgRnd = kotlin.random.Random(11)
    for (players in 2..4) {
        val wg = WallGoGame(players)
        var guard = 0
        while (wg.result == Outcome.ONGOING && guard++ < 500) {
            val legal = wg.legalMoves()
            if (legal.isEmpty()) { wgOk = false; break }
            val mv = if (guard % 3 == 0) wg.bestMove(300) else legal[wgRnd.nextInt(legal.size)]
            if (mv !in legal || !wg.play(mv)) { wgOk = false; break }
        }
        if (wg.result == Outcome.ONGOING) wgFinished = false
        val rp = WallGoGame(players); for (m in wg.history) rp.play(m)
        if (rp.result != wg.result || rp.winner != wg.winner || movesHash(rp.history) != movesHash(wg.history)) wgReplay = false
    }
    expect("wallgo: 2/3/4 nguoi luon con nuoc hop le va bot di hop le", wgOk)
    expect("wallgo: van dau luon ket thuc theo luat lanh tho", wgFinished)
    expect("wallgo: phat lai lich su cho ket qua giong het (dong bo online)", wgReplay)
    var aiWins = 0
    for (gi in 0 until 6) {
        val wg = WallGoGame(2); val seat = gi % 2; var guard = 0
        while (wg.result == Outcome.ONGOING && guard++ < 500) {
            val lg = wg.legalMoves(); wg.play(if (wg.turn == seat) wg.bestMove(500) else lg[wgRnd.nextInt(lg.size)])
        }
        if (wg.winner == seat) aiWins++
    }
    expect("wallgo: bot thang >= 5/6 van truoc nguoi choi ngau nhien ($aiWins/6)", aiWins >= 5)

    // ── Quoridor ──
    val qd0 = QuoridorGame(2)
    expect("quoridor: nuoc di quan ban dau", qd0.pawnMoves(0).toSet() == setOf(67, 75, 77))
    expect("quoridor: tuong cat cheo/chong bi tu choi", qd0.play(QuoridorGame.mvWall(true, 0, 0)) && !qd0.play(QuoridorGame.mvWall(false, 0, 0)) && !qd0.play(QuoridorGame.mvWall(true, 0, 1)))
    var qOk = true; var qFin = true; var qReplay = true
    val qRnd = kotlin.random.Random(31)
    for (players in intArrayOf(2, 4)) {
        val q = QuoridorGame(players); var guard = 0
        while (q.result == Outcome.ONGOING && guard++ < 400) {
            val legal = q.legalMoves(); if (legal.isEmpty()) { qOk = false; break }
            val mv = if (guard % 4 == 0) q.bestMove(200) else legal[qRnd.nextInt(legal.size)]
            if (mv !in legal || !q.play(mv)) { qOk = false; break }
        }
        if (q.result == Outcome.ONGOING) qFin = false
        val rp = QuoridorGame(players); for (m in q.history) rp.play(m)
        if (rp.result != q.result || movesHash(rp.history) != movesHash(q.history)) qReplay = false
    }
    expect("quoridor: 2/4 nguoi luon con nuoc hop le, bot di hop le", qOk)
    expect("quoridor: van dau luon ket thuc (thang hoac hoa do gioi han nuoc)", qFin)
    expect("quoridor: phat lai lich su cho ket qua giong het", qReplay)
    var qAi = 0
    for (gi in 0 until 4) {
        val q = QuoridorGame(2); val seat = gi % 2; var guard = 0
        while (q.result == Outcome.ONGOING && guard++ < 300) { val lg = q.legalMoves(); q.play(if (q.turn == seat) q.bestMove(300) else lg[qRnd.nextInt(lg.size)]) }
        if (q.winner == seat) qAi++
    }
    expect("quoridor: bot thang >= 3/4 van truoc nguoi choi ngau nhien ($qAi/4)", qAi >= 3)

    // ── Co vay ──
    fun gx(x: Int, y: Int) = y * 9 + x
    expect("go: bat quan (quan trang o goc het khi den vay du hai phia)", run { val t = GoGame(9); t.play(gx(1, 0)); t.play(gx(0, 0)); t.play(gx(0, 1)); t.stoneAt(gx(0, 0)) == 0 })
    val gs = GoGame(9); gs.play(gx(1, 0)); gs.play(gx(4, 4)); gs.play(gx(0, 1))
    expect("go: cam tu sat", !gs.isLegal(gx(0, 0)))
    val gScore = GoGame(9); gScore.play(gx(4, 4)); gScore.play(GoGame.PASS); gScore.play(GoGame.PASS)
    expect("go: hai lan bo luot ket thuc van va tinh dien tich (81-0, den thang)", gScore.result == Outcome.WIN_FIRST && gScore.finalBlack == 81)
    var goOk = true
    val goRnd = kotlin.random.Random(41)
    for (size in intArrayOf(9, 13)) {
        val gg = GoGame(size); var guard = 0
        while (gg.result == Outcome.ONGOING && guard++ < 160) {
            val legal = gg.legalMoves().filter { it != GoGame.PASS }
            val mv = if (legal.isEmpty() || guard > 120) GoGame.PASS else if (guard % 40 == 0) gg.bestMove(100) else legal[goRnd.nextInt(legal.size)]
            if (!gg.play(mv)) { goOk = false; break }
        }
        val rp = GoGame(size); for (m in gg.history) if (!rp.play(m)) goOk = false
        if (movesHash(rp.history) != movesHash(gg.history) || rp.result != gg.result) goOk = false
    }
    expect("go: 9x9 va 13x13 choi ngau nhien + bot hop le, phat lai giong het (co superko)", goOk)

    // ── Luật lặp thế của app: nước tạo lại thế cũ (cùng bên tới lượt) thì bên vừa đi THUA ──
    run {
        val c = ChessGame()
        for ((f, t) in listOf(6 to 21, 62 to 45, 21 to 6)) c.play(c.findMove(f, t))
        val okBefore = c.result == Outcome.ONGOING
        c.play(c.findMove(45, 62))                       // Đen đưa mã về: thế ban đầu lặp lại -> Đen thua
        expect("chess: lap the lan 2 -> ben vua di thua", okBefore && c.result == Outcome.WIN_FIRST && c.reason == EndReason.REPETITION)
    }
    run {
        val x = XiangqiGame()
        val seq = listOf(1 to 20, 82 to 65, 20 to 1, 65 to 82)
        var ok = true
        for ((f, t) in seq) { val m = x.findMove(f, t); if (m < 0 || !x.play(m)) ok = false }
        expect("xiangqi: lap the lan 2 -> ben vua di thua", ok && x.result == Outcome.WIN_FIRST && x.reason == EndReason.REPETITION)
    }
    run {
        val q = QuoridorGame(2)
        for (m in listOf(67, 13, 76)) q.play(m)
        val okBefore = q.result == Outcome.ONGOING
        q.play(4)                                         // bên 1 quay về: thế đầu lặp lại -> bên 1 thua
        expect("quoridor 2 nguoi: lap the -> ben vua di thua", okBefore && q.result == Outcome.WIN_FIRST && q.reason == EndReason.REPETITION)
        val q4 = QuoridorGame(4)
        var ok = true
        for (m in listOf(67, 37, 13, 43, 76, 36, 4)) if (!q4.play(m)) ok = false
        expect("quoridor 4 nguoi: nuoc lap the bi cam", ok && 44 !in q4.legalMoves() && !q4.play(44) && q4.result == Outcome.ONGOING)
    }

    // ── 7 cấp bot: mọi cấp đều đi nước hợp lệ ──
    run {
        val makers: List<() -> BoardGame> = listOf({ ChessGame() }, { XiangqiGame() }, { GomokuGame() }, { QuoridorGame(2) }, { QuoridorGame(4) }, { WallGoGame(2) }, { WallGoGame(3) })
        var ok = true; val bad = ArrayList<String>()
        val rnd = kotlin.random.Random(5)
        for (mk in makers) {
            val g = mk()
            // đi tới giữa ván bằng nước ngẫu nhiên hợp lệ
            repeat(10) { val ms = g.legalMoves(); if (ms.isNotEmpty() && g.result == Outcome.ONGOING) g.play(ms[rnd.nextInt(ms.size)]) }
            if (g.result != Outcome.ONGOING) continue
            for (lv in BotLevel.entries) {
                val c = g.copyGame()
                val m = (c as LeveledEngine).levelMove(lv, 200, kotlin.random.Random(lv.ordinal))
                if (m < 0 || !c.play(m)) { ok = false; bad.add("${g.id}/$lv") }
            }
        }
        expect("7 cap bot: moi cap di nuoc hop le " + bad, ok)
    }

    // ── Lớp an toàn (BOT_GUIDE mục 4.2): cấp Dễ luôn đi nước thắng ngay và không để đối phương thắng ngay ──
    run {
        var win = 0
        for (s in 0 until 10) {
            val c = ChessGame(); c.setFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
            val m = c.levelMove(BotLevel.EASY, 200, kotlin.random.Random(s))
            if (c.play(m) && c.result == Outcome.WIN_FIRST) win++
        }
        expect("an toan: cap De luon chieu het trong 1 nuoc ($win/10)", win == 10)
        var safe = 0
        for (s in 0 until 10) {
            val c = ChessGame(); c.setFen("3r2k1/5ppp/8/8/8/8/5PPP/6K1 w - - 0 1")
            val m = c.levelMove(BotLevel.EASY, 200, kotlin.random.Random(s))
            if (c.play(m) && !Bot.genericLosesNext(ChessGame().also { it.setFen("3r2k1/5ppp/8/8/8/8/5PPP/6K1 w - - 0 1") }, m)) safe++
        }
        expect("an toan: cap De khong de bi chieu het ngay ($safe/10)", safe == 10)
    }

    println(if (failures == 0) "ALL CHECKS PASSED" else "$failures CHECK(S) FAILED")
    if (failures > 0) exitProcess(1)
}
