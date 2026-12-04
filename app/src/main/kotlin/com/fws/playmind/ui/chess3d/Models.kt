package com.fws.playmind.ui.chess3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dựng hình 3D cho bàn cờ vua (không dùng tệp mô hình): quân cờ là khối tiện tròn (lathe) theo biên dạng,
 * thêm vài chi tiết hộp / khối đùn (răng tháp xe, thánh giá vua, đầu ngựa).
 *
 * Mỗi đỉnh: vị trí (3), pháp tuyến (3), màu (3), vật liệu (1) = [STRIDE] số float.
 * Vật liệu (shader trong [ChessRenderer]): 0 mờ, 1 vàng kim loại, 2 ngọc trai, 3 sơn mài đen, 4 đá cẩm thạch trắng, 5 gỗ bàn.
 * Đơn vị: 1 = cạnh một ô cờ; trục y hướng lên, mặt bàn cờ ở y = 0.
 */
internal object Models {
    const val STRIDE = 10

    const val M_MATTE = 0f
    const val M_GOLD = 1f
    const val M_PEARL = 2f
    const val M_LACQUER = 3f
    const val M_MARBLE = 4f
    const val M_WOOD = 5f

    val GOLD = floatArrayOf(1.00f, 0.79f, 0.36f)
    val PEARL = floatArrayOf(0.93f, 0.91f, 0.87f)
    val LACQUER = floatArrayOf(0.035f, 0.035f, 0.042f)
    val MARBLE = floatArrayOf(0.97f, 0.96f, 0.94f)

    /** Điểm biên dạng: bán kính r, độ cao y; [gold] = đoạn kết thúc ở điểm này dùng màu vàng. */
    class P(val r: Float, val y: Float, val gold: Boolean = false)

    class Builder {
        private var data = FloatArray(4096)
        var size = 0; private set
        /** Kéo giãn theo trục y (quân cao hơn); pháp tuyến chia cho hệ số rồi chuẩn hóa lại. */
        var yScale = 1f

        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, c: FloatArray, m: Float) {
            if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
            val ny2 = ny / yScale; val l = sqrt(nx * nx + ny2 * ny2 + nz * nz).coerceAtLeast(1e-6f)
            data[size++] = x; data[size++] = y * yScale; data[size++] = z
            data[size++] = nx / l; data[size++] = ny2 / l; data[size++] = nz / l
            data[size++] = c[0]; data[size++] = c[1]; data[size++] = c[2]; data[size++] = m
        }

        fun toArray(): FloatArray = data.copyOf(size)

        /** Khối tiện tròn quanh trục y tại (ox, oy, oz). Góc gãy > ~35° giữ cạnh sắc, còn lại pháp tuyến mượt. */
        fun lathe(profile: List<P>, main: FloatArray, mainMat: Float, ox: Float = 0f, oy: Float = 0f, oz: Float = 0f, segs: Int = 48) {
            val n = profile.size
            // pháp tuyến 2D (nr, ny) của từng đoạn
            val segN = Array(n - 1) { i ->
                val dr = profile[i + 1].r - profile[i].r; val dy = profile[i + 1].y - profile[i].y
                val l = sqrt(dr * dr + dy * dy).coerceAtLeast(1e-6f)
                floatArrayOf(dy / l, -dr / l)
            }
            fun jointN(seg: Int, atEnd: Boolean): FloatArray {
                val s = segN[seg]
                val other = if (atEnd) seg + 1 else seg - 1
                if (other < 0 || other >= n - 1) return s
                val o = segN[other]
                val dot = s[0] * o[0] + s[1] * o[1]
                if (dot < 0.82f) return s
                val ax = s[0] + o[0]; val ay = s[1] + o[1]; val l = sqrt(ax * ax + ay * ay)
                return floatArrayOf(ax / l, ay / l)
            }
            val cs = FloatArray(segs + 1) { cos(2 * PI * it / segs).toFloat() }
            val sn = FloatArray(segs + 1) { sin(2 * PI * it / segs).toFloat() }
            for (i in 0 until n - 1) {
                val a = profile[i]; val b = profile[i + 1]
                if (abs(a.r) < 1e-6f && abs(b.r) < 1e-6f) continue
                val col = if (b.gold) GOLD else main
                val mat = if (b.gold) M_GOLD else mainMat
                val na = jointN(i, false); val nb = jointN(i, true)
                for (k in 0 until segs) {
                    val c0 = cs[k]; val s0 = sn[k]; val c1 = cs[k + 1]; val s1 = sn[k + 1]
                    // 4 đỉnh: a@k, a@k+1, b@k, b@k+1 (thứ tự ngược chiều kim đồng hồ khi nhìn từ ngoài)
                    fun v(p: P, nn: FloatArray, c: Float, s: Float) =
                        vertex(ox + p.r * c, oy + p.y, oz + p.r * s, nn[0] * c, nn[1], nn[0] * s, col, mat)
                    v(a, na, c0, s0); v(b, nb, c0, s0); v(b, nb, c1, s1)
                    v(a, na, c0, s0); v(b, nb, c1, s1); v(a, na, c1, s1)
                }
            }
        }

        /** Hình cầu nhỏ (hạt châu) tâm (cx, cy, cz). */
        fun sphere(cx: Float, cy: Float, cz: Float, r: Float, col: FloatArray, mat: Float, segs: Int = 14) {
            val prof = (0..8).map { val a = (-PI / 2 + PI * it / 8).toFloat(); P(r * cos(a), r * sin(a)) }
            val gold = mat == M_GOLD
            lathe(prof.map { P(abs(it.r).let { r0 -> if (r0 < 1e-5f) 0f else r0 }, it.y, gold) }, col, mat, cx, cy, cz, segs)
        }

        /** Hộp tâm (cx, cy, cz), kích thước (sx, sy, sz), xoay quanh trục y góc [rot] (radian). */
        fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, col: FloatArray, mat: Float, rot: Float = 0f) {
            val hx = sx / 2; val hy = sy / 2; val hz = sz / 2
            val c = cos(rot); val s = sin(rot)
            fun tx(x: Float, z: Float) = floatArrayOf(cx + x * c - z * s, cz + x * s + z * c)
            fun face(nx: Float, ny: Float, nz: Float, pts: Array<FloatArray>) {
                val rn = tx(nx, nz).let { floatArrayOf(it[0] - cx, it[1] - cz) }
                val w = pts.map { p -> val t = tx(p[0], p[2]); floatArrayOf(t[0], cy + p[1], t[1]) }
                for (idx in intArrayOf(0, 1, 2, 0, 2, 3)) vertex(w[idx][0], w[idx][1], w[idx][2], rn[0], ny, rn[1], col, mat)
            }
            face(0f, 1f, 0f, arrayOf(floatArrayOf(-hx, hy, -hz), floatArrayOf(-hx, hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(hx, hy, -hz)))
            face(0f, -1f, 0f, arrayOf(floatArrayOf(-hx, -hy, -hz), floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, -hy, hz), floatArrayOf(-hx, -hy, hz)))
            face(1f, 0f, 0f, arrayOf(floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, hy, -hz), floatArrayOf(hx, hy, hz), floatArrayOf(hx, -hy, hz)))
            face(-1f, 0f, 0f, arrayOf(floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, -hy, hz), floatArrayOf(-hx, hy, hz), floatArrayOf(-hx, hy, -hz)))
            face(0f, 0f, 1f, arrayOf(floatArrayOf(-hx, -hy, hz), floatArrayOf(hx, -hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(-hx, hy, hz)))
            face(0f, 0f, -1f, arrayOf(floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, hy, -hz), floatArrayOf(hx, hy, -hz), floatArrayOf(hx, -hy, -hz)))
        }

        /** Khối đùn từ đa giác (x, y) ngược chiều kim đồng hồ, độ dày theo z từ -t/2 đến t/2. */
        fun extrude(poly: List<FloatArray>, t: Float, col: FloatArray, mat: Float) {
            val hz = t / 2
            val tris = earClip(poly)
            for (tr in tris) {     // mặt trước (z+) và mặt sau (z-)
                for (i in tr) vertex(poly[i][0], poly[i][1], hz, 0f, 0f, 1f, col, mat)
                for (i in tr.reversed()) vertex(poly[i][0], poly[i][1], -hz, 0f, 0f, -1f, col, mat)
            }
            val n = poly.size
            for (i in 0 until n) {
                val a = poly[i]; val b = poly[(i + 1) % n]
                val dx = b[0] - a[0]; val dy = b[1] - a[1]; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6f)
                val nx = dy / l; val ny = -dx / l
                vertex(a[0], a[1], -hz, nx, ny, 0f, col, mat); vertex(b[0], b[1], -hz, nx, ny, 0f, col, mat); vertex(b[0], b[1], hz, nx, ny, 0f, col, mat)
                vertex(a[0], a[1], -hz, nx, ny, 0f, col, mat); vertex(b[0], b[1], hz, nx, ny, 0f, col, mat); vertex(a[0], a[1], hz, nx, ny, 0f, col, mat)
            }
        }

        /** Mặt phẳng nằm ngang (y cố định) từ (x0, z0) đến (x1, z1), pháp tuyến hướng lên. */
        fun quadY(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, col: FloatArray, mat: Float) {
            vertex(x0, y, z0, 0f, 1f, 0f, col, mat); vertex(x0, y, z1, 0f, 1f, 0f, col, mat); vertex(x1, y, z1, 0f, 1f, 0f, col, mat)
            vertex(x0, y, z0, 0f, 1f, 0f, col, mat); vertex(x1, y, z1, 0f, 1f, 0f, col, mat); vertex(x1, y, z0, 0f, 1f, 0f, col, mat)
        }
    }

    /** Tam giác hóa đa giác đơn (ngược chiều kim đồng hồ) bằng cắt tai. */
    fun earClip(poly: List<FloatArray>): List<IntArray> {
        val idx = poly.indices.toMutableList()
        val out = ArrayList<IntArray>()
        fun cross(o: FloatArray, a: FloatArray, b: FloatArray) = (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
        fun inside(p: FloatArray, a: FloatArray, b: FloatArray, c: FloatArray) =
            cross(a, b, p) >= 0 && cross(b, c, p) >= 0 && cross(c, a, p) >= 0
        var guard = 0
        while (idx.size > 3 && guard++ < 1000) {
            var cut = false
            for (i in idx.indices) {
                val ia = idx[(i + idx.size - 1) % idx.size]; val ib = idx[i]; val ic = idx[(i + 1) % idx.size]
                val a = poly[ia]; val b = poly[ib]; val c = poly[ic]
                if (cross(a, b, c) <= 0) continue
                if (idx.any { it != ia && it != ib && it != ic && inside(poly[it], a, b, c) }) continue
                out.add(intArrayOf(ia, ib, ic)); idx.removeAt(i); cut = true; break
            }
            if (!cut) break
        }
        if (idx.size == 3) out.add(intArrayOf(idx[0], idx[1], idx[2]))
        return out
    }

    // ───────────── Biên dạng quân cờ ─────────────

    /** Đế chung: đĩa rộng, viền vàng, thắt lại. Trả về điểm cuối ở độ cao ~0.14. */
    private fun base(r: Float = 0.36f): List<P> = listOf(
        P(0f, 0f), P(r, 0f), P(r, 0.04f), P(r - 0.01f, 0.05f, true), P(r - 0.01f, 0.095f, true),
        P(r - 0.04f, 0.105f), P(r - 0.07f, 0.13f, true), P(r - 0.11f, 0.155f, true),
    )

    private fun arc(cy: Float, rx: Float, ry: Float, from: Double, to: Double, steps: Int, gold: Boolean = false) =
        (0..steps).map { val a = from + (to - from) * it / steps; P((rx * cos(a)).toFloat().coerceAtLeast(0f), (cy + ry * sin(a)).toFloat(), gold) }

    private fun pawn(): List<P> = base(0.33f) + listOf(
        P(0.18f, 0.22f), P(0.14f, 0.32f), P(0.13f, 0.40f),
        P(0.22f, 0.42f, true), P(0.22f, 0.47f, true), P(0.14f, 0.49f, true),
    ) + arc(0.60f, 0.145f, 0.145f, -PI / 2 + 0.55, -0.15, 6) + arc(0.60f, 0.145f, 0.145f, -0.15, 0.12, 2, gold = true) +
        arc(0.60f, 0.145f, 0.145f, 0.12, PI / 2, 6) + listOf(P(0f, 0.745f))

    private fun rook(): List<P> = base(0.36f) + listOf(
        P(0.21f, 0.24f), P(0.19f, 0.40f), P(0.19f, 0.58f), P(0.22f, 0.64f),
        P(0.25f, 0.65f, true), P(0.25f, 0.71f, true), P(0.25f, 0.72f), P(0.27f, 0.79f),
        P(0.27f, 0.84f, true), P(0.19f, 0.84f, true), P(0.19f, 0.79f), P(0f, 0.79f),
    )

    private fun bishop(): List<P> = base(0.34f) + listOf(
        P(0.17f, 0.24f), P(0.13f, 0.38f), P(0.12f, 0.50f),
        P(0.23f, 0.52f, true), P(0.23f, 0.575f, true), P(0.13f, 0.595f, true),
    ) + arc(0.76f, 0.15f, 0.20f, -PI / 2 + 0.75, -0.75, 3, gold = true) + arc(0.76f, 0.15f, 0.20f, -0.75, PI / 2, 11) + listOf(P(0f, 0.96f)) +
        arc(0.995f, 0.04f, 0.04f, -PI / 2 + 0.3, PI / 2, 6, gold = true)

    private fun queen(): List<P> = base(0.37f) + listOf(
        P(0.19f, 0.26f), P(0.14f, 0.42f), P(0.13f, 0.58f),
        P(0.24f, 0.61f, true), P(0.24f, 0.665f, true), P(0.14f, 0.685f, true),
        P(0.16f, 0.78f), P(0.21f, 0.88f), P(0.25f, 0.92f, true), P(0.25f, 0.965f, true),
        P(0.17f, 0.975f), P(0.11f, 0.95f), P(0f, 0.95f),
    )

    private fun king(): List<P> = base(0.38f) + listOf(
        P(0.20f, 0.27f), P(0.15f, 0.45f), P(0.14f, 0.64f),
        P(0.25f, 0.67f, true), P(0.25f, 0.725f, true), P(0.15f, 0.745f, true),
        P(0.17f, 0.86f), P(0.22f, 0.96f), P(0.25f, 0.99f, true), P(0.25f, 1.03f, true),
        P(0.19f, 1.04f), P(0.12f, 1.08f), P(0f, 1.09f),
    )

    private fun knightBase(): List<P> = base(0.35f) + listOf(
        P(0.22f, 0.20f), P(0.20f, 0.24f), P(0.26f, 0.26f, true), P(0.26f, 0.31f, true), P(0.20f, 0.315f, true), P(0f, 0.315f),
    )

    /** Đầu ngựa nhìn nghiêng, mõm hướng +x (ngược chiều kim đồng hồ). */
    private val KNIGHT_HEAD = listOf(
        floatArrayOf(-0.24f, 0.29f), floatArrayOf(0.20f, 0.29f), floatArrayOf(0.18f, 0.40f), floatArrayOf(0.08f, 0.53f),
        floatArrayOf(0.27f, 0.62f), floatArrayOf(0.37f, 0.69f), floatArrayOf(0.38f, 0.77f), floatArrayOf(0.30f, 0.83f),
        floatArrayOf(0.17f, 0.90f), floatArrayOf(0.09f, 0.99f), floatArrayOf(0.03f, 1.06f), floatArrayOf(-0.03f, 0.97f),
        floatArrayOf(-0.18f, 0.90f), floatArrayOf(-0.27f, 0.74f), floatArrayOf(-0.29f, 0.55f), floatArrayOf(-0.27f, 0.40f),
    )

    /** Chiều cao quân (để chọn quân bằng tia chạm). Chỉ số = loại quân (1..6). */
    /** Hệ số kéo cao quân (ảnh mẫu: quân cao, thon). */
    const val PIECE_Y = 1.22f
    val HEIGHT = floatArrayOf(0f, 0.75f, 1.06f, 1.04f, 0.93f, 1.10f, 1.28f).map { it * PIECE_Y }.toFloatArray()

    /** Mảng đỉnh của quân [type] (ChessGame.P..K), [white] = quân trắng (ngọc trai) / đen (sơn mài). */
    fun piece(type: Int, white: Boolean): FloatArray {
        val main = if (white) PEARL else LACQUER
        val mat = if (white) M_PEARL else M_LACQUER
        val b = Builder()
        b.yScale = PIECE_Y
        when (type) {
            1 -> b.lathe(pawn(), main, mat)
            2 -> {
                b.lathe(knightBase(), main, mat)
                b.extrude(KNIGHT_HEAD, 0.20f, main, mat)
                // bờm vàng
                b.extrude(listOf(floatArrayOf(-0.25f, 0.42f), floatArrayOf(-0.20f, 0.42f), floatArrayOf(-0.20f, 0.86f), floatArrayOf(-0.13f, 0.95f), floatArrayOf(-0.19f, 0.92f), floatArrayOf(-0.27f, 0.76f)), 0.22f, GOLD, M_GOLD)
                // mắt
                b.sphere(0.17f, 0.83f, 0.105f, 0.025f, GOLD, M_GOLD, 10)
                b.sphere(0.17f, 0.83f, -0.105f, 0.025f, GOLD, M_GOLD, 10)
            }
            3 -> b.lathe(bishop(), main, mat)
            4 -> {
                b.lathe(rook(), main, mat)
                for (i in 0 until 6) {
                    val a = (2 * PI * i / 6).toFloat()
                    b.box(0.23f * cos(a), 0.885f, 0.23f * sin(a), 0.07f, 0.09f, 0.10f, main, mat, -a)
                }
            }
            5 -> {
                b.lathe(queen(), main, mat)
                for (i in 0 until 10) {
                    val a = (2 * PI * i / 10).toFloat()
                    b.sphere(0.225f * cos(a), 0.99f, 0.225f * sin(a), 0.035f, GOLD, M_GOLD, 10)
                }
                b.sphere(0f, 1.0f, 0f, 0.065f, main, mat, 16)
                b.sphere(0f, 1.075f, 0f, 0.025f, GOLD, M_GOLD, 10)
            }
            else -> {
                b.lathe(king(), main, mat)
                b.box(0f, 1.18f, 0f, 0.055f, 0.20f, 0.055f, main, mat)
                b.box(0f, 1.19f, 0f, 0.17f, 0.05f, 0.055f, main, mat)
                b.box(0f, 1.105f, 0f, 0.09f, 0.03f, 0.09f, GOLD, M_GOLD)
            }
        }
        return b.toArray()
    }

    /** Bàn cờ: khung sơn mài đen, viền vàng, 64 ô (cẩm thạch trắng / sơn mài đen) và mặt bàn gỗ lớn. */
    fun board(): FloatArray {
        val b = Builder()
        val top = 0.0f
        val frameTop = 0.025f
        val outer = 4.62f
        val depth = 0.42f
        // mặt bàn gỗ
        b.quadY(-30f, -30f, 30f, 30f, -depth, floatArrayOf(1f, 1f, 1f), M_WOOD)
        // khung: hộp đặc từ đáy tới mặt
        b.box(0f, (frameTop - depth) / 2, 0f, outer * 2, frameTop + depth, outer * 2, LACQUER, M_LACQUER)
        // chỉ vàng: một viền trong sát ô cờ, một viền ngoài gần mép
        fun ring(r0: Float, r1: Float, y: Float) {
            b.quadY(-r1, -r1, r1, -r0, y, GOLD, M_GOLD); b.quadY(-r1, r0, r1, r1, y, GOLD, M_GOLD)
            b.quadY(-r1, -r0, -r0, r0, y, GOLD, M_GOLD); b.quadY(r0, -r0, r1, r0, y, GOLD, M_GOLD)
        }
        ring(4.03f, 4.10f, frameTop + 0.001f)
        ring(4.45f, 4.50f, frameTop + 0.001f)
        // gờ vàng mảnh ở cạnh trên của khung
        b.box(0f, frameTop - 0.012f, outer, outer * 2 + 0.01f, 0.026f, 0.012f, GOLD, M_GOLD)
        b.box(0f, frameTop - 0.012f, -outer, outer * 2 + 0.01f, 0.026f, 0.012f, GOLD, M_GOLD)
        b.box(outer, frameTop - 0.012f, 0f, 0.012f, 0.026f, outer * 2 + 0.01f, GOLD, M_GOLD)
        b.box(-outer, frameTop - 0.012f, 0f, 0.012f, 0.026f, outer * 2 + 0.01f, GOLD, M_GOLD)
        // ô cờ: hơi thấp hơn khung, mỗi ô là một tấm có khe mảnh
        val gap = 0.012f
        for (f in 0 until 8) for (r in 0 until 8) {
            val x0 = f - 4f; val z0 = 3f - r
            val light = (f + r) % 2 == 1
            b.box(x0 + 0.5f, top + 0.012f, z0 + 0.5f, 1f - gap, 0.03f, 1f - gap, if (light) MARBLE else LACQUER, if (light) M_MARBLE else M_LACQUER)
        }
        return b.toArray()
    }
}
