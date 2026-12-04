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

    val GOLD = floatArrayOf(1.00f, 0.77f, 0.24f)
    /** Bạc xước mờ (quân trắng trong ảnh mẫu). */
    val PEARL = floatArrayOf(0.88f, 0.89f, 0.91f)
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

    /**
     * Mặt tham số (u, v) -> điểm, pháp tuyến tính bằng sai phân, quay ra ngoài theo [outward] (vector tham chiếu tại điểm).
     */
    private fun surface(b: Builder, nu: Int, nv: Int, col: FloatArray, mat: Float, pos: (Double, Double) -> FloatArray, outward: (Double, Double) -> FloatArray) {
        fun nrm(u: Double, v: Double): FloatArray {
            val e = 1e-3
            val a = pos(u + e, v); val c = pos(u - e, v); val d = pos(u, v + e); val f = pos(u, v - e)
            val du = floatArrayOf(a[0] - c[0], a[1] - c[1], a[2] - c[2]); val dv = floatArrayOf(d[0] - f[0], d[1] - f[1], d[2] - f[2])
            var nx = du[1] * dv[2] - du[2] * dv[1]; var ny = du[2] * dv[0] - du[0] * dv[2]; var nz = du[0] * dv[1] - du[1] * dv[0]
            val o = outward(u, v)
            if (nx * o[0] + ny * o[1] + nz * o[2] < 0) { nx = -nx; ny = -ny; nz = -nz }
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            return if (l < 1e-9f) o else floatArrayOf(nx / l, ny / l, nz / l)
        }
        for (i in 0 until nu) for (j in 0 until nv) {
            val u0 = i.toDouble() / nu; val u1 = (i + 1).toDouble() / nu; val v0 = j.toDouble() / nv; val v1 = (j + 1).toDouble() / nv
            for (k in arrayOf(doubleArrayOf(u0, v0), doubleArrayOf(u1, v0), doubleArrayOf(u1, v1), doubleArrayOf(u0, v0), doubleArrayOf(u1, v1), doubleArrayOf(u0, v1))) {
                val p = pos(k[0], k[1]); val n = nrm(k[0], k[1])
                b.vertex(p[0], p[1], p[2], n[0], n[1], n[2], col, mat)
            }
        }
    }

    /** Nội suy tuyến tính bán kính theo độ cao từ danh sách (y, r) tăng dần. */
    private fun interp(pts: List<FloatArray>, y: Float): Float {
        if (y <= pts.first()[0]) return pts.first()[1]
        for (i in 1 until pts.size) if (y <= pts[i][0]) {
            val a = pts[i - 1]; val c = pts[i]; val t = (y - a[0]) / (c[0] - a[0])
            val s = t * t * (3 - 2 * t)
            return a[1] + (c[1] - a[1]) * s
        }
        return pts.last()[1]
    }

    /**
     * Khối vàng phình có rãnh xoắn (thân dưới của mọi quân trong ảnh mẫu): bán kính theo [shape] (y, r),
     * [flutes] rãnh xoắn nghiêng [turns] vòng từ dưới lên.
     */
    private fun flutedBulge(b: Builder, shape: List<FloatArray>, flutes: Int = 11, turns: Double = 0.12, amp: Float = 0.03f) {
        val y0 = shape.first()[0]; val y1 = shape.last()[0]
        val pos = { u: Double, v: Double ->
            val th = 2 * PI * u; val y = y0 + (y1 - y0) * v.toFloat()
            val edge = (sin(PI * v)).toFloat().coerceAtLeast(0f)            // rãnh mờ dần ở hai mép
            // sợi thừng tròn, khe chữ V, xoắn chéo
            val x = (flutes * th + 2 * PI * turns * flutes * v) / 2
            val sx = sin(x); val strand = (sx * sx).toFloat() * 2f - 1f
            val r = interp(shape, y) * (1f + amp * edge * strand)
            floatArrayOf((r * cos(th)).toFloat(), y, (r * sin(th)).toFloat())
        }
        surface(b, 108, 14, GOLD, M_GOLD, pos) { u, _ -> val th = 2 * PI * u; floatArrayOf(cos(th).toFloat(), 0f, sin(th).toFloat()) }
    }

    /** Lá nhọn bản rộng (chiều cao h, nửa bề rộng w). */
    private fun leafPoly(h: Float, w: Float) = listOf(
        floatArrayOf(-w, 0f), floatArrayOf(w, 0f), floatArrayOf(w * 0.78f, h * 0.38f), floatArrayOf(w * 0.32f, h * 0.72f), floatArrayOf(0f, h),
        floatArrayOf(-w * 0.32f, h * 0.72f), floatArrayOf(-w * 0.78f, h * 0.38f),
    )

    /**
     * Vương miện lá vàng: [n] lá bản rộng xếp sát nhau quanh thân ở độ cao [y], bán kính [r], ngả ra ngoài [tilt] (radian),
     * thêm một vành vàng ở chân lá.
     */
    private fun leafCrown(b: Builder, y: Float, r: Float, n: Int, h: Float, tilt: Float = 0.42f, col: FloatArray = GOLD, mat: Float = M_GOLD) {
        val w = (PI * r / n).toFloat() * 1.12f
        val poly = leafPoly(h, w)
        for (i in 0 until n) {
            val a = (2 * PI * i / n).toFloat()
            val ca = cos(a); val sa = sin(a)
            val tan = floatArrayOf(-sa, 0f, ca)
            val out = floatArrayOf(ca, 0f, sa)
            val ct = cos(tilt); val st = sin(tilt)
            val up = floatArrayOf(out[0] * st, ct, out[2] * st)
            val nn = floatArrayOf(out[0] * ct, -st, out[2] * ct)
            placed(b, poly, 0.026f, floatArrayOf(r * ca, y, r * sa), tan, up, nn, col, mat)
        }
        b.lathe(listOf(P(r - 0.01f, y - 0.022f), P(r + 0.012f, y - 0.018f, mat == M_GOLD), P(r + 0.012f, y + 0.012f, mat == M_GOLD), P(r - 0.01f, y + 0.02f, mat == M_GOLD)), col, mat)
    }

    /** Vòng hạt vàng. */
    private fun beads(b: Builder, y: Float, r: Float, n: Int, size: Float) {
        for (i in 0 until n) { val a = (2 * PI * i / n).toFloat(); b.sphere(r * cos(a), y, r * sin(a), size, GOLD, M_GOLD, 10) }
    }

    // ───────────── Quân cờ (theo ảnh mẫu) ─────────────

    private fun arc(cy: Float, rx: Float, ry: Float, from: Double, to: Double, steps: Int, gold: Boolean = false) =
        (0..steps).map { val a = from + (to - from) * it / steps; P((rx * cos(a)).toFloat().coerceAtLeast(0f), (cy + ry * sin(a)).toFloat(), gold) }

    /** Đế bạc: đĩa có hai chỉ vàng, kết thúc ở chân khối vàng phình (y = 0.075). */
    private fun base(r: Float): List<P> = listOf(
        P(0f, 0f), P(r, 0f), P(r, 0.018f), P(r + 0.004f, 0.022f, true), P(r + 0.004f, 0.034f, true), P(r, 0.038f),
        P(r - 0.005f, 0.05f), P(r - 0.005f, 0.056f, true), P(r - 0.005f, 0.064f, true), P(r - 0.02f, 0.072f), P(r - 0.035f, 0.075f),
    )

    /** Hình dáng khối vàng phình: rộng ở dưới, thắt dần lên eo. */
    private fun bulge(r: Float, top: Float, rTop: Float) = listOf(
        floatArrayOf(0.072f, r - 0.035f), floatArrayOf(0.11f, r - 0.012f), floatArrayOf(0.16f, r - 0.03f),
        floatArrayOf(top - 0.05f, rTop + 0.045f), floatArrayOf(top, rTop),
    )

    /** Hệ số kéo cao quân. */
    const val PIECE_Y = 1.12f

    /** Chiều cao quân (để chọn quân bằng tia chạm). Chỉ số = loại quân (1..6). */
    val HEIGHT = floatArrayOf(0f, 0.74f, 1.02f, 0.98f, 0.90f, 1.08f, 1.26f).map { it * PIECE_Y }.toFloatArray()

    /** Đầu ngựa nhìn nghiêng, mõm hướng +x (ngược chiều kim đồng hồ). */
    private val KNIGHT_HEAD = listOf(
        floatArrayOf(-0.21f, 0.33f), floatArrayOf(0.15f, 0.33f), floatArrayOf(0.15f, 0.40f), floatArrayOf(0.11f, 0.48f),
        floatArrayOf(0.10f, 0.54f), floatArrayOf(0.17f, 0.59f), floatArrayOf(0.27f, 0.64f), floatArrayOf(0.35f, 0.68f),
        floatArrayOf(0.385f, 0.73f), floatArrayOf(0.38f, 0.79f), floatArrayOf(0.33f, 0.83f), floatArrayOf(0.25f, 0.86f),
        floatArrayOf(0.18f, 0.91f), floatArrayOf(0.13f, 0.97f), floatArrayOf(0.09f, 1.03f), floatArrayOf(0.055f, 1.09f),
        floatArrayOf(0.015f, 1.04f), floatArrayOf(-0.04f, 1.01f), floatArrayOf(-0.12f, 0.97f), floatArrayOf(-0.19f, 0.90f),
        floatArrayOf(-0.24f, 0.80f), floatArrayOf(-0.26f, 0.67f), floatArrayOf(-0.255f, 0.54f), floatArrayOf(-0.235f, 0.42f),
    )

    /**
     * Khối "gối" bo cạnh: các vòng đa giác co dần ([rings]: hệ số co, nửa độ dày z) nối bằng dải tam giác, hai mặt trước/sau
     * đậy bằng vòng trong cùng; vòng ngoài cùng nối trước-sau làm thành bên.
     */
    private fun pillow(b: Builder, poly: List<FloatArray>, rings: List<Pair<Float, Float>>, col: FloatArray, mat: Float) {
        val rs = rings.map { inset(poly, it.first) }
        val n = poly.size
        fun tri(p0: FloatArray, p1: FloatArray, p2: FloatArray) {
            val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
            val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9f); nx /= l; ny /= l; nz /= l
            for (p in arrayOf(p0, p1, p2)) b.vertex(p[0], p[1], p[2], nx, ny, nz, col, mat)
        }
        fun pt(k: Int, i: Int, sgn: Float) = floatArrayOf(rs[k][i][0], rs[k][i][1], sgn * rings[k].second)
        // thành bên
        for (i in 0 until n) { val j = (i + 1) % n
            tri(pt(0, i, -1f), pt(0, j, -1f), pt(0, j, 1f)); tri(pt(0, i, -1f), pt(0, j, 1f), pt(0, i, 1f)) }
        // các dải bo, mặt trước (z+) và sau (z-)
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val j = (i + 1) % n
            tri(pt(k, i, 1f), pt(k, j, 1f), pt(k + 1, j, 1f)); tri(pt(k, i, 1f), pt(k + 1, j, 1f), pt(k + 1, i, 1f))
            tri(pt(k, i, -1f), pt(k + 1, j, -1f), pt(k, j, -1f)); tri(pt(k, i, -1f), pt(k + 1, i, -1f), pt(k + 1, j, -1f)) }
        // nắp
        val last = rings.size - 1
        for (t in earClip(rs[last])) {
            tri(pt(last, t[0], 1f), pt(last, t[1], 1f), pt(last, t[2], 1f))
            tri(pt(last, t[2], -1f), pt(last, t[1], -1f), pt(last, t[0], -1f))
        }
    }

    /** Đa giác co lại quanh trọng tâm (để xếp lớp đầu ngựa cho tròn cạnh). */
    private fun inset(poly: List<FloatArray>, s: Float): List<FloatArray> {
        val cx = poly.map { it[0] }.average().toFloat(); val cy = poly.map { it[1] }.average().toFloat()
        return poly.map { floatArrayOf(cx + (it[0] - cx) * s, maxOf(0.34f, cy + (it[1] - cy) * s)) }
    }

    /** Mảng đỉnh của quân [type] (ChessGame.P..K), [white] = quân trắng (bạc) / đen (sơn bóng). */
    fun piece(type: Int, white: Boolean): FloatArray {
        val main = if (white) PEARL else LACQUER
        val mat = if (white) M_PEARL else M_LACQUER
        val b = Builder()
        b.yScale = PIECE_Y
        when (type) {
            1 -> { // tốt
                b.lathe(base(0.33f), main, mat)
                flutedBulge(b, bulge(0.33f, 0.27f, 0.17f))
                b.lathe(listOf(P(0.17f, 0.27f), P(0.155f, 0.30f), P(0.15f, 0.33f), P(0.17f, 0.345f, true), P(0.17f, 0.365f, true), P(0.12f, 0.37f)), main, mat)
                leafCrown(b, 0.36f, 0.16f, 8, 0.12f)
                b.lathe(arc(0.53f, 0.165f, 0.165f, -PI / 2 + 0.45, -0.05, 7) + arc(0.53f, 0.165f, 0.165f, -0.05, 0.16, 3, gold = true) +
                    arc(0.53f, 0.165f, 0.165f, 0.16, PI / 2 - 0.3, 6) + listOf(P(0.03f, 0.70f), P(0f, 0.735f)), main, mat)
            }
            2 -> { // mã
                b.lathe(base(0.35f), main, mat)
                flutedBulge(b, bulge(0.35f, 0.27f, 0.22f))
                b.lathe(listOf(P(0.22f, 0.27f), P(0.21f, 0.30f), P(0.20f, 0.33f), P(0f, 0.34f)), main, mat)
                leafCrown(b, 0.31f, 0.205f, 9, 0.12f, 0.48f)
                // đầu ngựa: mặt bo liền từ viền (dày 0.15) vào giữa (dày 0.30)
                pillow(b, KNIGHT_HEAD, listOf(1f to 0.075f, 0.975f to 0.105f, 0.94f to 0.125f, 0.89f to 0.140f, 0.82f to 0.150f), main, mat)
                // bờm: các gờ cùng màu dọc gáy
                val mane = listOf(floatArrayOf(-0.245f, 0.50f), floatArrayOf(-0.26f, 0.61f), floatArrayOf(-0.255f, 0.71f),
                    floatArrayOf(-0.23f, 0.80f), floatArrayOf(-0.19f, 0.88f), floatArrayOf(-0.12f, 0.95f), floatArrayOf(-0.04f, 1.0f))
                for ((i, m) in mane.withIndex()) {
                    val ang = (2.35 + i * 0.13).toFloat()
                    val dir = floatArrayOf(cos(ang), sin(ang), 0f)
                    val side = floatArrayOf(-dir[1], dir[0], 0f)
                    placed(b, leafPoly(0.08f, 0.04f), 0.10f, floatArrayOf(m[0] + 0.035f, m[1], 0f), side, dir, floatArrayOf(0f, 0f, 1f), main, mat)
                }
                // tai vàng, mắt
                placed(b, leafPoly(0.09f, 0.035f), 0.06f, floatArrayOf(0.05f, 1.03f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0.2f, 0.98f, 0f), floatArrayOf(0f, 0f, 1f), GOLD, M_GOLD)
                for (z in floatArrayOf(0.15f, -0.15f)) b.sphere(0.21f, 0.82f, z, 0.024f, GOLD, M_GOLD, 10)
            }
            3 -> { // tượng
                b.lathe(base(0.34f), main, mat)
                flutedBulge(b, bulge(0.34f, 0.29f, 0.17f))
                b.lathe(listOf(P(0.17f, 0.29f), P(0.155f, 0.33f), P(0.15f, 0.39f), P(0.17f, 0.405f, true), P(0.17f, 0.425f, true), P(0.12f, 0.43f)), main, mat)
                leafCrown(b, 0.42f, 0.16f, 8, 0.15f)
                b.lathe(arc(0.63f, 0.15f, 0.21f, -PI / 2 + 0.6, -0.1, 7) + arc(0.63f, 0.15f, 0.21f, -0.1, 0.08, 2, gold = true) +
                    arc(0.63f, 0.15f, 0.21f, 0.08, PI / 2, 9) + listOf(P(0f, 0.84f)), main, mat)
                b.sphere(0f, 0.875f, 0f, 0.04f, GOLD, M_GOLD, 12)
            }
            4 -> { // xe
                b.lathe(base(0.36f), main, mat)
                flutedBulge(b, bulge(0.36f, 0.29f, 0.21f))
                b.lathe(listOf(P(0.21f, 0.29f), P(0.20f, 0.34f), P(0.20f, 0.47f), P(0.215f, 0.49f, true), P(0.215f, 0.51f, true), P(0.17f, 0.515f)), main, mat)
                leafCrown(b, 0.505f, 0.205f, 9, 0.13f)
                b.lathe(listOf(P(0.17f, 0.52f), P(0.20f, 0.60f), P(0.245f, 0.68f), P(0.255f, 0.69f, true), P(0.255f, 0.72f, true),
                    P(0.26f, 0.73f), P(0.26f, 0.79f), P(0.185f, 0.79f), P(0.185f, 0.75f), P(0f, 0.75f)), main, mat)
                for (i in 0 until 6) {
                    val a = (2 * PI * i / 6).toFloat()
                    b.box(0.222f * cos(a), 0.835f, 0.222f * sin(a), 0.075f, 0.09f, 0.11f, main, mat, -a)
                }
            }
            5 -> { // hậu
                b.lathe(base(0.37f), main, mat)
                flutedBulge(b, bulge(0.37f, 0.31f, 0.18f))
                b.lathe(listOf(P(0.18f, 0.31f), P(0.16f, 0.36f), P(0.155f, 0.47f), P(0.175f, 0.485f, true), P(0.175f, 0.505f, true), P(0.13f, 0.51f)), main, mat)
                leafCrown(b, 0.50f, 0.165f, 9, 0.15f)
                b.lathe(listOf(P(0.13f, 0.52f), P(0.16f, 0.62f), P(0.21f, 0.74f), P(0.235f, 0.78f, true), P(0.235f, 0.815f, true),
                    P(0.25f, 0.83f), P(0.25f, 0.87f), P(0.20f, 0.875f), P(0.15f, 0.855f), P(0f, 0.855f)), main, mat)
                beads(b, 0.89f, 0.225f, 14, 0.026f)
                b.sphere(0f, 0.91f, 0f, 0.07f, main, mat, 16)
                b.sphere(0f, 0.99f, 0f, 0.022f, GOLD, M_GOLD, 10)
            }
            else -> { // vua
                b.lathe(base(0.38f), main, mat)
                flutedBulge(b, bulge(0.38f, 0.32f, 0.19f))
                b.lathe(listOf(P(0.19f, 0.32f), P(0.165f, 0.37f), P(0.16f, 0.53f), P(0.18f, 0.545f, true), P(0.18f, 0.565f, true), P(0.13f, 0.57f)), main, mat)
                leafCrown(b, 0.56f, 0.17f, 9, 0.17f)
                b.lathe(listOf(P(0.13f, 0.58f), P(0.17f, 0.70f), P(0.22f, 0.83f), P(0.245f, 0.86f, true), P(0.245f, 0.895f, true),
                    P(0.23f, 0.91f), P(0.18f, 0.94f), P(0.09f, 0.965f), P(0f, 0.97f)), main, mat)
                b.lathe(listOf(P(0f, 0.955f), P(0.06f, 0.955f, true), P(0.06f, 0.985f, true), P(0f, 0.985f, true)), main, mat)
                b.box(0f, 1.10f, 0f, 0.065f, 0.24f, 0.065f, main, mat)
                b.box(0f, 1.13f, 0f, 0.20f, 0.065f, 0.065f, main, mat)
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
        // chỉ vàng chạy quanh thành bàn (mặt bên), như ảnh mẫu
        for (yy in floatArrayOf(-0.10f, -0.13f)) {
            b.box(0f, yy, outer + 0.004f, outer * 2 + 0.02f, 0.012f, 0.008f, GOLD, M_GOLD)
            b.box(0f, yy, -outer - 0.004f, outer * 2 + 0.02f, 0.012f, 0.008f, GOLD, M_GOLD)
            b.box(outer + 0.004f, yy, 0f, 0.008f, 0.012f, outer * 2 + 0.02f, GOLD, M_GOLD)
            b.box(-outer - 0.004f, yy, 0f, 0.008f, 0.012f, outer * 2 + 0.02f, GOLD, M_GOLD)
        }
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
