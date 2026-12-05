package com.fws.playmind.core

/**
 * Mã đi tuần (giải đố một người, mỗi ngày một đề như Ma phương): bàn 8x8, quân mã đi hình chữ L như cờ vua; phải đặt chân
 * lên mọi ô, mỗi ô đúng một lần. Đề của ngày là ô xuất phát (mã đứng sẵn, [daily]); chạm các ô mã đi tới được mà chưa đi qua.
 * Đủ 64 ô là thắng. Đi vào ngõ cụt thì lùi nước (không lùi được ô xuất phát). Ô = hàng * 8 + cột (hàng 0 ở trên).
 */
class KnightTourGame(start: Int = -1) {
    /** Các ô đã đi theo thứ tự (phần tử cuối là ô mã đang đứng). */
    private val path = ArrayList<Int>(CELLS)
    /** Thứ tự đi tới của mỗi ô (1..64), 0 = chưa đi. */
    val order = IntArray(CELLS)
    var hintsUsed = 0; private set

    init { if (start >= 0) play(start) }

    val steps: Int get() = path.size
    val knight: Int get() = path.lastOrNull() ?: -1
    val solved: Boolean get() = path.size == CELLS
    /** Đã đặt mã mà không còn nước đi (chưa đủ 64 ô). */
    val stuck: Boolean get() = path.isNotEmpty() && !solved && moves().isEmpty()
    fun pathCopy(): IntArray = path.toIntArray()

    /** Các ô mã đi tới được ngay (chưa đi qua); chưa đặt mã thì mọi ô. */
    fun moves(): List<Int> {
        val k = knight
        if (k < 0) return (0 until CELLS).toList()
        return JUMPS[k].filter { order[it] == 0 }
    }

    /** Đặt mã (nước đầu) hoặc đi tới ô [sq]. Trả về false nếu không hợp lệ. */
    fun play(sq: Int): Boolean {
        if (sq !in 0 until CELLS || solved || sq !in moves()) return false
        path += sq; order[sq] = path.size
        return true
    }

    /** Lùi một nước (ô xuất phát giữ nguyên). */
    fun undo(): Boolean {
        if (path.size <= 1) return false
        order[path.removeAt(path.size - 1)] = 0
        return true
    }

    /** Đi lại từ đầu: chỉ giữ ô xuất phát. */
    fun reset() { while (undo()) Unit }

    /**
     * Gợi ý nước tiếp theo nằm trên một lời giải trọn vẹn từ thế hiện tại (tìm theo quy tắc Warnsdorff có quay lui).
     * Chưa đặt mã thì gợi ý ô góc. -1 nếu từ thế này không còn đường đi hết bàn (phải lùi lại). Không tự đi, chỉ đếm lượt dùng.
     */
    fun hint(): Int {
        if (solved) return -1
        val mv = if (knight < 0) 0 else solveFrom(order, path.size, knight)?.getOrNull(0) ?: -1
        if (mv >= 0) hintsUsed++
        return mv
    }

    fun encode(): String = path.joinToString(",") + "|" + hintsUsed

    companion object {
        const val N = 8
        const val CELLS = 64
        private val DR = intArrayOf(-2, -2, -1, -1, 1, 1, 2, 2)
        private val DC = intArrayOf(-1, 1, -2, 2, -2, 2, -1, 1)

        /** Các ô mã nhảy tới được từ mỗi ô. */
        val JUMPS: Array<IntArray> = Array(CELLS) { s ->
            val r = s / N; val c = s % N
            (0 until 8).mapNotNull { i -> val rr = r + DR[i]; val cc = c + DC[i]; if (rr in 0 until N && cc in 0 until N) rr * N + cc else null }.toIntArray()
        }

        /** Đề của ngày [day] (số ngày kể từ 1/1/1970 theo giờ địa phương): ô xuất phát. */
        fun daily(day: Long): KnightTourGame = KnightTourGame(kotlin.random.Random(day * 1_000_033L + 0x4B4EL).nextInt(CELLS))

        fun decode(s: String): KnightTourGame? = runCatching {
            val (p, h) = s.split("|")
            val g = KnightTourGame()
            for (t in p.split(",")) if (t.isNotEmpty() && !g.play(t.toInt())) return null
            g.hintsUsed = h.toInt()
            g
        }.getOrNull()

        /**
         * Tìm phần còn lại của một hành trình trọn vẹn: [visited] (thứ tự đi, 0 = chưa đi) đã có [count] ô, mã đang ở [at].
         * Trả về dãy ô còn phải đi, hoặc null nếu không có (hay quá [budget] nút). Không đổi [visited].
         * Warnsdorff: thử ô có ít lối ra nhất trước; ô cô lập (0 lối ra mà chưa phải ô cuối) thì cắt sớm.
         */
        fun solveFrom(visited: IntArray, count: Int, at: Int, budget: Int = 400_000): IntArray? {
            val v = visited.copyOf()
            val out = IntArray(CELLS - count)
            var nodes = 0
            fun deg(s: Int): Int { var d = 0; for (t in JUMPS[s]) if (v[t] == 0) d++; return d }
            fun go(pos: Int, depth: Int): Boolean {
                if (count + depth == CELLS) return true
                if (++nodes > budget) return false
                val next = JUMPS[pos].filter { v[it] == 0 }
                val remaining = CELLS - count - depth
                // mỗi ô chưa đi (trừ ô cuối) phải còn ít nhất một lối vào: ô nào kề mã duy nhất mà hết lối ra thì phải đi vào nó ngay
                val dead = next.filter { deg(it) == 0 }
                if (dead.size > 1 || (dead.size == 1 && remaining > 1)) return false
                for (t in next.sortedWith(compareBy({ deg(it) }, { edgeDist(it) }))) {
                    v[t] = count + depth + 1; out[depth] = t
                    if (go(t, depth + 1)) return true
                    v[t] = 0
                    if (nodes > budget) return false
                }
                return false
            }
            return if (go(at, 0)) out else null
        }

        /** Khoảng cách tới mép bàn (phá thế hòa của Warnsdorff: ưu tiên ô sát mép). */
        private fun edgeDist(s: Int): Int { val r = s / N; val c = s % N; return minOf(r, c, N - 1 - r, N - 1 - c) }
    }
}
