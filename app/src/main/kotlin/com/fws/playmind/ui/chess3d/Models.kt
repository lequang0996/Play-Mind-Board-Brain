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
        fun lathe(profile: List<P>, main: FloatArray, mainMat: Float, ox: Float = 0f, oy: Float = 0f, oz: Float = 0f, segs: Int = 40) {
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

    // ───────────── Chi tiết trang trí ─────────────

    /**
     * Thêm một tấm phẳng đùn từ đa giác (u, v) vào [b], đặt tại gốc [o] với hệ trục [t] (u), [u] (v), [n] (độ dày).
     * Dùng cho lá vàng, bờm ngựa... (đa giác ngược chiều kim đồng hồ).
     */
    private fun placed(b: Builder, poly: List<FloatArray>, thick: Float, o: FloatArray, t: FloatArray, u: FloatArray, n: FloatArray, col: FloatArray, mat: Float) {
        val tmp = Builder(); tmp.extrude(poly, thick, col, mat)
        val d = tmp.toArray()
        var i = 0
        while (i < d.size) {
            val x = d[i]; val y = d[i + 1]; val z = d[i + 2]; val nx = d[i + 3]; val ny = d[i + 4]; val nz = d[i + 5]
            b.vertex(
                o[0] + x * t[0] + y * u[0] + z * n[0], o[1] + x * t[1] + y * u[1] + z * n[1], o[2] + x * t[2] + y * u[2] + z * n[2],
                nx * t[0] + ny * u[0] + nz * n[0], nx * t[1] + ny * u[1] + nz * n[1], nx * t[2] + ny * u[2] + nz * n[2], col, mat,
            )
            i += STRIDE
        }
    }

    /** Lá nhọn (chiều cao h, nửa bề rộng w). */
    private fun leafPoly(h: Float, w: Float) = listOf(
        floatArrayOf(-w, 0f), floatArrayOf(w, 0f), floatArrayOf(w * 0.55f, h * 0.45f), floatArrayOf(0f, h), floatArrayOf(-w * 0.55f, h * 0.45f),
    )

    /** Vòng [n] lá vàng nhọn quanh thân ở độ cao [y], bán kính [r], ngả ra ngoài góc [tilt] (radian), như vương miện lá. */
    private fun leafRing(b: Builder, y: Float, r: Float, n: Int, h: Float, w: Float, tilt: Float = 0.30f, phase: Float = 0f) {
        val poly = leafPoly(h, w)
        for (i in 0 until n) {
            val a = (2 * PI * i / n).toFloat() + phase
            val ca = cos(a); val sa = sin(a)
            val tan = floatArrayOf(-sa, 0f, ca)
            val out = floatArrayOf(ca, 0f, sa)
            val ct = cos(tilt); val st = sin(tilt)
            val up = floatArrayOf(out[0] * st, ct, out[2] * st)
            val nn = floatArrayOf(out[0] * ct, -st, out[2] * ct)
            placed(b, poly, 0.018f, floatArrayOf(r * ca, y, r * sa), tan, up, nn, GOLD, M_GOLD)
        }
    }

    /** Đai vàng xoắn thừng: hình xuyến bán kính [R], ống [r], có 3 sợi xoắn. */
    private fun rope(b: Builder, y: Float, R: Float, r: Float, segs: Int = 54, sides: Int = 7) {
        fun p(th: Double, ph: Double): FloatArray {
            val rr = r * (0.80 + 0.20 * cos(3 * ph - 14 * th))
            val rad = R + rr * cos(ph)
            return floatArrayOf((rad * cos(th)).toFloat(), (y + rr * sin(ph)).toFloat(), (rad * sin(th)).toFloat())
        }
        fun nrm(th: Double, ph: Double): FloatArray {
            val e = 1e-3
            val a = p(th, ph + e); val c = p(th, ph - e); val d = p(th + e, ph); val f = p(th - e, ph)
            val dp = floatArrayOf(a[0] - c[0], a[1] - c[1], a[2] - c[2]); val dt = floatArrayOf(d[0] - f[0], d[1] - f[1], d[2] - f[2])
            var nx = dp[1] * dt[2] - dp[2] * dt[1]; var ny = dp[2] * dt[0] - dp[0] * dt[2]; var nz = dp[0] * dt[1] - dp[1] * dt[0]
            // hướng ra ngoài ống
            val bx = cos(ph) * cos(th); val by = sin(ph); val bz = cos(ph) * sin(th)
            if (nx * bx + ny * by + nz * bz < 0) { nx = -nx; ny = -ny; nz = -nz }
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9f)
            return floatArrayOf(nx / l, ny / l, nz / l)
        }
        for (i in 0 until segs) for (j in 0 until sides) {
            val t0 = 2 * PI * i / segs; val t1 = 2 * PI * (i + 1) / segs
            val p0 = 2 * PI * j / sides; val p1 = 2 * PI * (j + 1) / sides
            val q = arrayOf(doubleArrayOf(t0, p0), doubleArrayOf(t1, p0), doubleArrayOf(t1, p1), doubleArrayOf(t0, p0), doubleArrayOf(t1, p1), doubleArrayOf(t0, p1))
            for (k in q) { val v = p(k[0], k[1]); val nn = nrm(k[0], k[1]); b.vertex(v[0], v[1], v[2], nn[0], nn[1], nn[2], GOLD, M_GOLD) }
        }
    }

    /** Vòng gai vương miện (nón nhỏ) có hạt vàng ở đỉnh. */
    private fun spikes(b: Builder, y: Float, r: Float, n: Int, h: Float, rb: Float, main: FloatArray, mat: Float) {
        for (i in 0 until n) {
            val a = (2 * PI * i / n).toFloat()
            val x = r * cos(a); val z = r * sin(a)
            b.lathe(listOf(P(0f, 0f), P(rb, 0f), P(rb * 0.35f, h * 0.75f), P(0f, h)), main, mat, x, y, z, 12)
            b.sphere(x, y + h + 0.012f, z, 0.022f, GOLD, M_GOLD, 10)
        }
    }

    // ───────────── Biên dạng quân cờ ─────────────

    /** Đế chung: đĩa rộng, mép vàng, thắt dần lên thân (đai xoắn thừng đặt riêng ở độ cao ~0.10). */
    private fun base(r: Float): List<P> = listOf(
        P(0f, 0f), P(r, 0f), P(r, 0.035f), P(r - 0.008f, 0.042f, true), P(r - 0.008f, 0.062f, true),
        P(r - 0.02f, 0.068f), P(r - 0.035f, 0.10f), P(r - 0.06f, 0.125f), P(r - 0.10f, 0.145f), P(r - 0.14f, 0.165f),
    )

    private fun baseRope(b: Builder, r: Float) = rope(b, 0.098f, r - 0.03f, 0.026f)

    private fun arc(cy: Float, rx: Float, ry: Float, from: Double, to: Double, steps: Int, gold: Boolean = false) =
        (0..steps).map { val a = from + (to - from) * it / steps; P((rx * cos(a)).toFloat().coerceAtLeast(0f), (cy + ry * sin(a)).toFloat(), gold) }

    private fun pawn(): List<P> = base(0.33f) + listOf(
        P(0.17f, 0.22f), P(0.135f, 0.32f), P(0.13f, 0.40f), P(0.15f, 0.42f),
        P(0.20f, 0.43f, true), P(0.20f, 0.455f, true), P(0.13f, 0.47f),
    ) + arc(0.585f, 0.135f, 0.135f, -PI / 2 + 0.5, -0.1, 7) + arc(0.585f, 0.135f, 0.135f, -0.1, 0.1, 2, gold = true) +
        arc(0.585f, 0.135f, 0.135f, 0.1, PI / 2 - 0.25, 6) + listOf(P(0.02f, 0.725f), P(0f, 0.745f))

    private fun rook(): List<P> = base(0.36f) + listOf(
        P(0.22f, 0.24f), P(0.20f, 0.38f), P(0.20f, 0.56f), P(0.22f, 0.60f),
        P(0.25f, 0.62f, true), P(0.25f, 0.65f, true), P(0.24f, 0.66f), P(0.26f, 0.74f),
        P(0.27f, 0.78f, true), P(0.27f, 0.82f, true), P(0.19f, 0.82f, true), P(0.19f, 0.77f), P(0f, 0.77f),
    )

    private fun bishop(): List<P> = base(0.34f) + listOf(
        P(0.17f, 0.24f), P(0.13f, 0.38f), P(0.12f, 0.48f),
        P(0.21f, 0.50f, true), P(0.21f, 0.53f, true), P(0.13f, 0.545f),
    ) + arc(0.72f, 0.15f, 0.20f, -PI / 2 + 0.7, PI / 2, 16) + listOf(P(0f, 0.92f)) +
        arc(0.955f, 0.04f, 0.04f, -PI / 2 + 0.3, PI / 2, 6, gold = true)

    private fun queen(): List<P> = base(0.37f) + listOf(
        P(0.19f, 0.26f), P(0.14f, 0.40f), P(0.13f, 0.56f),
        P(0.23f, 0.58f, true), P(0.23f, 0.615f, true), P(0.14f, 0.63f),
        P(0.16f, 0.72f), P(0.21f, 0.84f), P(0.24f, 0.875f, true), P(0.24f, 0.915f, true),
        P(0.17f, 0.925f), P(0.11f, 0.905f), P(0f, 0.905f),
    )

    private fun king(): List<P> = base(0.38f) + listOf(
        P(0.20f, 0.27f), P(0.15f, 0.43f), P(0.14f, 0.62f),
        P(0.24f, 0.64f, true), P(0.24f, 0.68f, true), P(0.15f, 0.695f),
        P(0.17f, 0.80f), P(0.22f, 0.92f), P(0.25f, 0.95f, true), P(0.25f, 0.99f, true),
        P(0.19f, 1.0f), P(0.12f, 1.04f), P(0f, 1.05f),
    )

    private fun knightBase(): List<P> = base(0.35f) + listOf(
        P(0.22f, 0.20f), P(0.20f, 0.24f), P(0.25f, 0.255f, true), P(0.25f, 0.30f, true), P(0.20f, 0.31f), P(0f, 0.31f),
    )

    /** Đầu ngựa nhìn nghiêng, mõm hướng +x (ngược chiều kim đồng hồ). */
    private val KNIGHT_HEAD = listOf(
        floatArrayOf(-0.22f, 0.29f), floatArrayOf(0.17f, 0.29f), floatArrayOf(0.16f, 0.36f), floatArrayOf(0.10f, 0.45f),
        floatArrayOf(0.08f, 0.52f), floatArrayOf(0.16f, 0.57f), floatArrayOf(0.27f, 0.62f), floatArrayOf(0.35f, 0.66f),
        floatArrayOf(0.39f, 0.71f), floatArrayOf(0.385f, 0.77f), floatArrayOf(0.34f, 0.81f), floatArrayOf(0.26f, 0.84f),
        floatArrayOf(0.18f, 0.89f), floatArrayOf(0.12f, 0.95f), floatArrayOf(0.08f, 1.01f), floatArrayOf(0.05f, 1.07f),
        floatArrayOf(0.01f, 1.02f), floatArrayOf(-0.04f, 0.99f), floatArrayOf(-0.12f, 0.95f), floatArrayOf(-0.19f, 0.88f),
        floatArrayOf(-0.24f, 0.78f), floatArrayOf(-0.27f, 0.65f), floatArrayOf(-0.27f, 0.52f), floatArrayOf(-0.25f, 0.40f),
    )

    /** Đa giác co lại quanh trọng tâm (để xếp lớp đầu ngựa cho tròn cạnh). */
    private fun inset(poly: List<FloatArray>, s: Float): List<FloatArray> {
        val cx = poly.map { it[0] }.average().toFloat(); val cy = poly.map { it[1] }.average().toFloat()
        return poly.map { floatArrayOf(cx + (it[0] - cx) * s, maxOf(0.30f, cy + (it[1] - cy) * s)) }
    }

    /** Hệ số kéo cao quân (ảnh mẫu: quân cao, thon). */
    const val PIECE_Y = 1.22f

    /** Chiều cao quân (để chọn quân bằng tia chạm). Chỉ số = loại quân (1..6). */
    val HEIGHT = floatArrayOf(0f, 0.75f, 1.08f, 0.98f, 0.91f, 1.04f, 1.25f).map { it * PIECE_Y }.toFloatArray()

    /** Mảng đỉnh của quân [type] (ChessGame.P..K), [white] = quân trắng (ngọc trai) / đen (sơn mài). */
    fun piece(type: Int, white: Boolean): FloatArray {
        val main = if (white) PEARL else LACQUER
        val mat = if (white) M_PEARL else M_LACQUER
        val b = Builder()
        b.yScale = PIECE_Y
        when (type) {
            1 -> {
                b.lathe(pawn(), main, mat); baseRope(b, 0.33f)
                leafRing(b, 0.425f, 0.145f, 9, 0.13f, 0.045f, 0.35f)
            }
            2 -> {
                b.lathe(knightBase(), main, mat); baseRope(b, 0.35f)
                leafRing(b, 0.285f, 0.20f, 11, 0.11f, 0.05f, 0.40f)
                // đầu ngựa: ba lớp dày dần vào giữa để cạnh tròn hơn
                b.extrude(KNIGHT_HEAD, 0.17f, main, mat)
                b.extrude(inset(KNIGHT_HEAD, 0.94f), 0.23f, main, mat)
                b.extrude(inset(KNIGHT_HEAD, 0.85f), 0.27f, main, mat)
                // bờm: hàng lá vàng dọc gáy, chĩa ra sau
                val mane = listOf(floatArrayOf(-0.255f, 0.44f), floatArrayOf(-0.27f, 0.56f), floatArrayOf(-0.265f, 0.67f),
                    floatArrayOf(-0.24f, 0.77f), floatArrayOf(-0.20f, 0.86f), floatArrayOf(-0.13f, 0.93f), floatArrayOf(-0.05f, 0.98f))
                for ((i, m) in mane.withIndex()) {
                    val ang = (2.35 + i * 0.13).toFloat()   // hướng ra sau-lên, xoay dần theo gáy
                    val dir = floatArrayOf(cos(ang), sin(ang), 0f)
                    val side = floatArrayOf(-dir[1], dir[0], 0f)
                    placed(b, leafPoly(0.11f, 0.045f), 0.12f, floatArrayOf(m[0] + 0.03f, m[1], 0f), side, dir, floatArrayOf(0f, 0f, 1f), GOLD, M_GOLD)
                }
                // mắt, lỗ mũi
                for (z in floatArrayOf(0.135f, -0.135f)) {
                    b.sphere(0.20f, 0.80f, z, 0.026f, GOLD, M_GOLD, 10)
                    b.sphere(0.355f, 0.725f, z * 0.62f, 0.016f, GOLD, M_GOLD, 8)
                }
            }
            3 -> {
                b.lathe(bishop(), main, mat); baseRope(b, 0.34f)
                rope(b, 0.36f, 0.14f, 0.022f, 44, 6)
                leafRing(b, 0.50f, 0.13f, 9, 0.15f, 0.045f, 0.28f)
                // rãnh chéo trên mũ (vạch vàng)
                placed(b, listOf(floatArrayOf(-0.012f, 0f), floatArrayOf(0.012f, 0f), floatArrayOf(0.012f, 0.16f), floatArrayOf(-0.012f, 0.16f)),
                    0.04f, floatArrayOf(0.142f, 0.69f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(-0.45f, 0.89f, 0f), floatArrayOf(0.89f, 0.45f, 0f), GOLD, M_GOLD)
            }
            4 -> {
                b.lathe(rook(), main, mat); baseRope(b, 0.36f)
                rope(b, 0.40f, 0.205f, 0.024f, 44, 6)
                leafRing(b, 0.60f, 0.215f, 12, 0.12f, 0.05f, 0.30f)
                for (i in 0 until 6) {
                    val a = (2 * PI * i / 6).toFloat()
                    b.box(0.23f * cos(a), 0.865f, 0.23f * sin(a), 0.075f, 0.09f, 0.105f, main, mat, -a)
                }
            }
            5 -> {
                b.lathe(queen(), main, mat); baseRope(b, 0.37f)
                rope(b, 0.40f, 0.145f, 0.024f, 44, 6)
                leafRing(b, 0.58f, 0.15f, 10, 0.17f, 0.05f, 0.33f)
                spikes(b, 0.91f, 0.215f, 10, 0.075f, 0.03f, main, mat)
                b.sphere(0f, 0.955f, 0f, 0.06f, main, mat, 16)
                b.sphere(0f, 1.03f, 0f, 0.024f, GOLD, M_GOLD, 10)
            }
            else -> {
                b.lathe(king(), main, mat); baseRope(b, 0.38f)
                rope(b, 0.44f, 0.155f, 0.024f, 44, 6)
                leafRing(b, 0.64f, 0.16f, 10, 0.18f, 0.05f, 0.33f)
                spikes(b, 0.99f, 0.22f, 8, 0.06f, 0.028f, main, mat)
                b.box(0f, 1.14f, 0f, 0.055f, 0.19f, 0.055f, main, mat)
                b.box(0f, 1.155f, 0f, 0.17f, 0.05f, 0.055f, main, mat)
                b.sphere(0f, 1.155f, 0f, 0.035f, GOLD, M_GOLD, 12)
                b.box(0f, 1.06f, 0f, 0.09f, 0.03f, 0.09f, GOLD, M_GOLD)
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
