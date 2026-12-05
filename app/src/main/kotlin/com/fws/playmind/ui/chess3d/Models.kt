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
 * Vật liệu (shader trong [ChessRenderer]): 0 mờ, 1 vàng kim loại, 2 ngọc trai, 3 sơn mài đen, 4 ô trắng ngọc, 5 sàn xám.
 * Đơn vị: 1 = cạnh một ô cờ; trục y hướng lên, mặt bàn cờ ở y = 0.
 */
internal object Models {
    const val STRIDE = 10

    const val M_MATTE = 0f
    const val M_GOLD = 1f
    const val M_PEARL = 2f
    const val M_LACQUER = 3f
    const val M_MARBLE = 4f
    const val M_FLOOR = 5f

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
    private fun flutedBulge(b: Builder, shape: List<FloatArray>, flutes: Int = 16, turns: Double = 0.30, amp: Float = 0.035f) {
        val y0 = shape.first()[0]; val y1 = shape.last()[0]
        val pos = { u: Double, v: Double ->
            val th = 2 * PI * u; val y = y0 + (y1 - y0) * v.toFloat()
            val edge = (sin(PI * v)).toFloat().coerceAtLeast(0f)            // rãnh mờ dần ở hai mép
            // sợi thừng tròn, khe chữ V, xoắn chéo
            val x = (flutes * th + 2 * PI * turns * flutes * v) / 2
            val strand = abs(sin(x)).toFloat() * 2f - 1f
            val r = interp(shape, y) * (1f + amp * edge * strand)
            floatArrayOf((r * cos(th)).toFloat(), y, (r * sin(th)).toFloat())
        }
        surface(b, flutes * 8, 12, GOLD, M_GOLD, pos) { u, _ -> val th = 2 * PI * u; floatArrayOf(cos(th).toFloat(), 0f, sin(th).toFloat()) }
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

    // ───────────── Quân cờ (theo ảnh mẫu) ─────────────

    private fun arc(cy: Float, rx: Float, ry: Float, from: Double, to: Double, steps: Int, gold: Boolean = false) =
        (0..steps).map { val a = from + (to - from) * it / steps; P((rx * cos(a)).toFloat().coerceAtLeast(0f), (cy + ry * sin(a)).toFloat(), gold) }

    /**
     * Phần dưới chung của mọi quân (ảnh mẫu): chân trụ bạc bán kính [r] có hai chỉ vàng, chuông vàng loe xoắn thừng,
     * cổ bạc bán kính [neck] tới độ cao [neckTop]. Trả về độ cao đỉnh cổ.
     */
    private fun lower(b: Builder, r: Float, neck: Float, neckTop: Float, main: FloatArray, mat: Float) {
        b.lathe(listOf(
            P(0f, 0f), P(r, 0f), P(r, 0.035f), P(r + 0.005f, 0.04f, true), P(r + 0.005f, 0.056f, true), P(r, 0.061f),
            P(r, 0.10f), P(r + 0.004f, 0.104f, true), P(r + 0.004f, 0.118f, true), P(r, 0.122f),
            P(r - 0.004f, 0.15f), P(r - 0.02f, 0.168f), P(r - 0.045f, 0.176f), P(0f, 0.176f),
        ), main, mat)
        // chuông vàng: loe ở dưới, thắt dần lên cổ, mặt lõm; sợi thừng xoắn chéo
        flutedBulge(b, listOf(
            floatArrayOf(0.170f, r - 0.040f), floatArrayOf(0.205f, r - 0.058f), floatArrayOf(0.25f, r * 0.70f),
            floatArrayOf(0.30f, neck + 0.06f), floatArrayOf(0.345f, neck + 0.02f), floatArrayOf(0.365f, neck + 0.004f),
        ))
        b.lathe(listOf(P(0f, 0.36f), P(neck + 0.012f, 0.36f, true), P(neck + 0.012f, 0.375f, true), P(neck, 0.38f),
            P(neck - 0.01f, (0.38f + neckTop) / 2), P(neck, neckTop), P(0f, neckTop)), main, mat)
    }

    /**
     * Vương miện vàng răng nhọn liền khối (ảnh mẫu): vành vàng cao [band] rồi [n] răng tam giác cao [h],
     * bán kính loe từ [r0] (chân) tới [r1] (đỉnh răng), dày 0.02.
     */
    private fun crown(b: Builder, y: Float, r0: Float, r1: Float, n: Int, h: Float, band: Float = 0.035f) {
        val total = band + h
        fun top(u: Double): Float { val f = (u * n) % 1.0; val t = 1.0 - abs(2 * f - 1); return band + h * (t * (0.55 + 0.45 * t)).toFloat() }
        fun rad(hh: Float) = r0 + (r1 - r0) * (hh / total)
        val thick = 0.02f
        val nu = n * 10
        surface(b, nu, 5, GOLD, M_GOLD, { u, v ->
            val th = 2 * PI * u; val hh = top(u) * v.toFloat(); val r = rad(hh)
            floatArrayOf((r * cos(th)).toFloat(), y + hh, (r * sin(th)).toFloat())
        }) { u, _ -> val th = 2 * PI * u; floatArrayOf(cos(th).toFloat(), -0.3f, sin(th).toFloat()) }
        surface(b, nu, 5, GOLD, M_GOLD, { u, v ->
            val th = 2 * PI * u; val hh = top(u) * v.toFloat(); val r = rad(hh) - thick
            floatArrayOf((r * cos(th)).toFloat(), y + hh, (r * sin(th)).toFloat())
        }) { u, _ -> val th = 2 * PI * u; floatArrayOf(-cos(th).toFloat(), 0f, -sin(th).toFloat()) }
        surface(b, nu, 1, GOLD, M_GOLD, { u, v ->
            val th = 2 * PI * u; val hh = top(u); val r = rad(hh) - thick * v.toFloat()
            floatArrayOf((r * cos(th)).toFloat(), y + hh, (r * sin(th)).toFloat())
        }) { _, _ -> floatArrayOf(0f, 1f, 0f) }
        // gờ tròn ở chân vương miện
        b.lathe(listOf(P(r0 - 0.03f, y - 0.012f), P(r0 + 0.008f, y - 0.008f, true), P(r0 + 0.012f, y + 0.012f, true), P(r0 - 0.01f, y + 0.02f, true)), GOLD, M_GOLD)
    }

    /** Vòng hạt vàng. */
    private fun beads(b: Builder, y: Float, r: Float, n: Int, size: Float) {
        for (i in 0 until n) { val a = (2 * PI * i / n).toFloat(); b.sphere(r * cos(a), y, r * sin(a), size, GOLD, M_GOLD, 10) }
    }

    /** Chiều cao quân (để chọn quân bằng tia chạm). Chỉ số = loại quân (1..6). */
    val HEIGHT = floatArrayOf(0f, 1.15f, 1.48f, 1.30f, 1.27f, 1.42f, 1.74f)

    /** Đầu ngựa nhìn nghiêng, mõm hướng +x (ngược chiều kim đồng hồ). */
    private val KNIGHT_HEAD = listOf(
        floatArrayOf(-0.21f, 0.33f), floatArrayOf(0.15f, 0.33f), floatArrayOf(0.15f, 0.40f), floatArrayOf(0.11f, 0.48f),
        floatArrayOf(0.10f, 0.54f), floatArrayOf(0.17f, 0.59f), floatArrayOf(0.27f, 0.64f), floatArrayOf(0.35f, 0.68f),
        floatArrayOf(0.385f, 0.73f), floatArrayOf(0.38f, 0.79f), floatArrayOf(0.33f, 0.83f), floatArrayOf(0.25f, 0.86f),
        floatArrayOf(0.18f, 0.91f), floatArrayOf(0.13f, 0.97f), floatArrayOf(0.09f, 1.03f), floatArrayOf(0.055f, 1.09f),
        floatArrayOf(0.015f, 1.04f), floatArrayOf(-0.04f, 1.01f), floatArrayOf(-0.12f, 0.97f), floatArrayOf(-0.19f, 0.90f),
        floatArrayOf(-0.24f, 0.80f), floatArrayOf(-0.26f, 0.67f), floatArrayOf(-0.255f, 0.54f), floatArrayOf(-0.235f, 0.42f),
    ).map { floatArrayOf(it[0] * 1.08f, (it[1] - 0.33f) * 1.18f + 0.52f) }

    /**
     * Khối "gối" bo cạnh: các vòng đa giác co dần ([rings]: hệ số co, nửa độ dày z) nối bằng dải tam giác, hai mặt trước/sau
     * đậy bằng vòng trong cùng; vòng ngoài cùng nối trước-sau làm thành bên.
     */
    private fun pillow(b: Builder, poly: List<FloatArray>, rings: List<Pair<Float, Float>>, col: FloatArray, mat: Float, floor: Float) {
        val rs = rings.map { inset(poly, it.first, floor) }
        val n = poly.size
        fun tri(p0: FloatArray, p1: FloatArray, p2: FloatArray) {
            val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
            val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9f); nx /= l; ny /= l; nz /= l
            for (p in arrayOf(p0, p1, p2)) b.vertex(p[0], p[1], p[2], nx, ny, nz, col, mat)
        }
        fun pt(k: Int, i: Int, sgn: Float) = floatArrayOf(rs[k][i][0], rs[k][i][1], sgn * rings[k].second)
        for (i in 0 until n) { val j = (i + 1) % n
            tri(pt(0, i, -1f), pt(0, j, -1f), pt(0, j, 1f)); tri(pt(0, i, -1f), pt(0, j, 1f), pt(0, i, 1f)) }
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val j = (i + 1) % n
            tri(pt(k, i, 1f), pt(k, j, 1f), pt(k + 1, j, 1f)); tri(pt(k, i, 1f), pt(k + 1, j, 1f), pt(k + 1, i, 1f))
            tri(pt(k, i, -1f), pt(k + 1, j, -1f), pt(k, j, -1f)); tri(pt(k, i, -1f), pt(k + 1, i, -1f), pt(k + 1, j, -1f)) }
        val last = rings.size - 1
        for (t in earClip(rs[last])) {
            tri(pt(last, t[0], 1f), pt(last, t[1], 1f), pt(last, t[2], 1f))
            tri(pt(last, t[2], -1f), pt(last, t[1], -1f), pt(last, t[0], -1f))
        }
    }

    /** Đa giác co lại quanh trọng tâm (để xếp lớp đầu ngựa cho tròn cạnh); không xuống dưới [floor]. */
    private fun inset(poly: List<FloatArray>, s: Float, floor: Float): List<FloatArray> {
        val cx = poly.map { it[0] }.average().toFloat(); val cy = poly.map { it[1] }.average().toFloat()
        return poly.map { floatArrayOf(cx + (it[0] - cx) * s, maxOf(floor, cy + (it[1] - cy) * s)) }
    }

    /** Thánh giá bốn cánh loe (vua), trong mặt phẳng xy, tâm (0, cy). */
    private fun crossPoly(cy: Float): List<FloatArray> {
        val a = 0.035f; val w = 0.07f; val l = 0.13f
        val q = listOf(floatArrayOf(a, a), floatArrayOf(l, w), floatArrayOf(l, -w), floatArrayOf(a, -a),
            floatArrayOf(w, -l), floatArrayOf(-w, -l), floatArrayOf(-a, -a), floatArrayOf(-l, -w), floatArrayOf(-l, w),
            floatArrayOf(-a, a), floatArrayOf(-w, l), floatArrayOf(w, l))
        // ngược chiều kim đồng hồ
        return q.reversed().map { floatArrayOf(it[0], cy + it[1]) }
    }

    /** Mảng đỉnh của quân [type] (ChessGame.P..K), [white] = quân trắng (bạc) / đen (sơn bóng). */
    fun piece(type: Int, white: Boolean): FloatArray {
        val main = if (white) PEARL else LACQUER
        val mat = if (white) M_PEARL else M_LACQUER
        val b = Builder()
        when (type) {
            1 -> { // tốt: đầu cầu lớn có đai vàng, chóp nhọn
                lower(b, 0.35f, 0.14f, 0.46f, main, mat)
                crown(b, 0.47f, 0.165f, 0.215f, 7, 0.10f)
                val cy = 0.80f; val rr = 0.275f
                b.lathe(arc(cy, rr, rr, -PI / 2 + 0.75, -0.42, 6) + arc(cy, rr, rr, -0.42, -0.27, 2, gold = true) +
                    arc(cy, rr, rr, -0.27, 1.12, 10) + listOf(P(0.07f, 1.10f), P(0.03f, 1.125f), P(0f, 1.14f)), main, mat)
            }
            2 -> { // mã
                lower(b, 0.38f, 0.19f, 0.47f, main, mat)
                crown(b, 0.48f, 0.21f, 0.260f, 8, 0.13f)
                b.lathe(listOf(P(0.20f, 0.47f), P(0.19f, 0.56f), P(0f, 0.57f)), main, mat)
                pillow(b, KNIGHT_HEAD, listOf(1f to 0.09f, 0.975f to 0.125f, 0.94f to 0.15f, 0.89f to 0.168f, 0.82f to 0.18f), main, mat, 0.52f)
                // bờm: các ngọn lửa nhọn dọc gáy (vàng ở quân đen, cùng màu ở quân trắng như ảnh mẫu)
                val mc = if (white) main else GOLD; val mm = if (white) mat else M_GOLD
                // các ngọn bờm mọc ra từ cạnh gáy (đoạn 15..22 của đa giác đầu ngựa), hướng ra ngoài và hơi lên
                val k = KNIGHT_HEAD
                for (i in 15 until 22) {
                    val p0 = k[i]; val p1 = k[i + 1]
                    val ex = p1[0] - p0[0]; val ey = p1[1] - p0[1]; val el = sqrt(ex * ex + ey * ey)
                    var nx = ey / el; var ny = -ex / el            // pháp tuyến ngoài (đa giác ngược chiều kim đồng hồ)
                    nx += 0.15f; ny += 0.35f; val nl = sqrt(nx * nx + ny * ny); nx /= nl; ny /= nl
                    val mx = (p0[0] + p1[0]) / 2 - nx * 0.05f; val my = (p0[1] + p1[1]) / 2 - ny * 0.05f
                    placed(b, leafPoly(0.17f, 0.06f), 0.11f, floatArrayOf(mx, my, 0f), floatArrayOf(-ny, nx, 0f), floatArrayOf(nx, ny, 0f), floatArrayOf(0f, 0f, 1f), mc, mm)
                }
                // tai vàng nhọn
                for (z in floatArrayOf(0.06f, -0.06f))
                    placed(b, leafPoly(0.13f, 0.04f), 0.05f, floatArrayOf(0.05f, 1.42f, z), floatArrayOf(1f, 0f, 0f), floatArrayOf(0.25f, 0.97f, 0f), floatArrayOf(0f, 0f, 1f), GOLD, M_GOLD)
                for (z in floatArrayOf(0.185f, -0.185f)) b.sphere(0.24f, 1.07f, z, 0.022f, if (white) LACQUER else GOLD, if (white) M_LACQUER else M_GOLD, 10)
            }
            3 -> { // tượng: quả trứng cao có đai vàng, hạt vàng trên đỉnh
                lower(b, 0.37f, 0.15f, 0.50f, main, mat)
                crown(b, 0.51f, 0.175f, 0.225f, 7, 0.11f)
                val cy = 0.87f; val rx = 0.235f; val ry = 0.34f
                b.lathe(arc(cy, rx, ry, -PI / 2 + 0.7, -0.30, 6) + arc(cy, rx, ry, -0.30, -0.18, 2, gold = true) +
                    arc(cy, rx, ry, -0.18, 1.18, 11) + listOf(P(0.04f, 1.205f), P(0.03f, 1.225f), P(0f, 1.23f)), main, mat)
                b.sphere(0f, 1.265f, 0f, 0.038f, GOLD, M_GOLD, 12)
            }
            4 -> { // xe: thân trụ, đai vàng, đầu tháp có răng
                lower(b, 0.38f, 0.19f, 0.62f, main, mat)
                crown(b, 0.63f, 0.205f, 0.255f, 8, 0.10f)
                b.lathe(listOf(P(0.19f, 0.62f), P(0.20f, 0.76f), P(0.245f, 0.90f), P(0.275f, 0.96f), P(0.28f, 0.965f, true), P(0.28f, 1.005f, true),
                    P(0.30f, 1.01f), P(0.30f, 1.17f), P(0.215f, 1.17f), P(0.215f, 1.11f), P(0f, 1.11f)), main, mat)
                for (i in 0 until 6) {
                    val a = (2 * PI * i / 6).toFloat()
                    b.box(0.258f * cos(a), 1.215f, 0.258f * sin(a), 0.085f, 0.10f, 0.15f, main, mat, -a)
                }
            }
            5 -> { // hậu: chén loe, vành hạt vàng, vòm nhỏ ở giữa
                lower(b, 0.40f, 0.17f, 0.66f, main, mat)
                crown(b, 0.67f, 0.185f, 0.235f, 8, 0.12f)
                b.lathe(listOf(P(0.17f, 0.66f), P(0.175f, 0.80f), P(0.22f, 0.96f), P(0.28f, 1.09f), P(0.295f, 1.11f, true), P(0.30f, 1.155f, true),
                    P(0.32f, 1.17f), P(0.32f, 1.215f), P(0.26f, 1.22f), P(0.20f, 1.19f), P(0f, 1.19f)), main, mat)
                beads(b, 1.245f, 0.29f, 16, 0.034f)
                b.sphere(0f, 1.21f, 0f, 0.13f, main, mat, 18)
                b.sphere(0f, 1.375f, 0f, 0.04f, GOLD, M_GOLD, 12)
            }
            else -> { // vua: thân loe, đai vàng lớn, nắp tròn, thánh giá
                lower(b, 0.40f, 0.17f, 0.72f, main, mat)
                crown(b, 0.73f, 0.19f, 0.240f, 8, 0.13f)
                b.lathe(listOf(P(0.17f, 0.72f), P(0.18f, 0.86f), P(0.235f, 1.04f), P(0.28f, 1.17f), P(0f, 1.17f)), main, mat)
                flutedBulge(b, listOf(floatArrayOf(1.165f, 0.27f), floatArrayOf(1.20f, 0.325f), floatArrayOf(1.25f, 0.335f), floatArrayOf(1.30f, 0.30f), floatArrayOf(1.325f, 0.24f)), flutes = 18, turns = 0.25, amp = 0.025f)
                b.lathe(arc(1.32f, 0.24f, 0.12f, 0.0, PI / 2, 8), main, mat)
                b.lathe(listOf(P(0f, 1.43f), P(0.05f, 1.43f), P(0.045f, 1.49f), P(0f, 1.49f)), main, mat)
                val cross = Builder(); cross.extrude(crossPoly(1.60f), 0.085f, main, mat)
                val d = cross.toArray(); var i = 0
                while (i < d.size) { b.vertex(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5], main, mat); i += STRIDE }
            }
        }
        return b.toArray()
    }

    /** Màu nền sàn xám sáng (studio như ảnh mẫu). */
    val FLOOR = floatArrayOf(0.80f, 0.80f, 0.81f)
    /** Độ dày hộp bàn cờ (đáy bàn ở y = -BOARD_DEPTH). */
    const val BOARD_DEPTH = 0.85f

    /** Bàn cờ: hộp sơn mài đen dày, chỉ vàng trên mặt khung và quanh thành, 64 ô (trắng ngọc / đen bóng), sàn xám. */
    /** Bàn cờ vua 3D; [allLight] = mọi ô trắng ngọc; [tiles] = false: không dựng ô, thay bằng nền trắng dưới ô kính (bàn Mã đi tuần). */
    fun board(withFloor: Boolean = true, allLight: Boolean = false, tiles: Boolean = true): FloatArray {
        val b = Builder()
        val top = 0.0f
        val frameTop = 0.02f      // thấp hơn mặt ô (0.027) để khung không che ô
        val outer = 4.55f
        val depth = BOARD_DEPTH
        if (withFloor) b.quadY(-40f, -40f, 40f, 40f, -depth, FLOOR, M_FLOOR)
        // nắp trên (dày 0.22) và thân hộp hơi lùi vào 0.02, giữa hai phần là chỉ vàng
        if (tiles) b.box(0f, (frameTop - 0.22f) / 2 + 0f, 0f, outer * 2, frameTop + 0.22f, outer * 2, LACQUER, M_LACQUER)
        else {
            // nắp có lòng sâu 8 x 8 (đáy ở GLASS_BED) để đặt ô kính dày
            val w = outer - 4f; val cy = (frameTop - 0.22f) / 2; val h = frameTop + 0.22f
            b.box(0f, cy, 4f + w / 2, outer * 2, h, w, LACQUER, M_LACQUER); b.box(0f, cy, -4f - w / 2, outer * 2, h, w, LACQUER, M_LACQUER)
            b.box(4f + w / 2, cy, 0f, w, h, 8f, LACQUER, M_LACQUER); b.box(-4f - w / 2, cy, 0f, w, h, 8f, LACQUER, M_LACQUER)
            b.box(0f, (GLASS_BED - 0.22f) / 2, 0f, 8f, GLASS_BED + 0.22f, 8f, LACQUER, M_LACQUER)
        }
        val inner = outer - 0.02f
        b.box(0f, (-0.25f - depth) / 2, 0f, inner * 2, depth - 0.25f, inner * 2, LACQUER, M_LACQUER)
        fun band(y0: Float, y1: Float, half: Float) {
            val cy = (y0 + y1) / 2; val h = y1 - y0
            b.box(0f, cy, half, half * 2 + 0.016f, h, 0.016f, GOLD, M_GOLD); b.box(0f, cy, -half, half * 2 + 0.016f, h, 0.016f, GOLD, M_GOLD)
            b.box(half, cy, 0f, 0.016f, h, half * 2 + 0.016f, GOLD, M_GOLD); b.box(-half, cy, 0f, 0.016f, h, half * 2 + 0.016f, GOLD, M_GOLD)
        }
        band(-0.25f, -0.19f, outer - 0.005f)       // chỉ vàng giữa nắp và thân
        band(-0.31f, -0.285f, inner)               // chỉ mảnh ngay dưới
        fun ring(r0: Float, r1: Float, y: Float) {
            b.quadY(-r1, -r1, r1, -r0, y, GOLD, M_GOLD); b.quadY(-r1, r0, r1, r1, y, GOLD, M_GOLD)
            b.quadY(-r1, -r0, -r0, r0, y, GOLD, M_GOLD); b.quadY(r0, -r0, r1, r0, y, GOLD, M_GOLD)
        }
        ring(4.04f, 4.10f, frameTop + 0.001f)
        ring(4.42f, 4.47f, frameTop + 0.001f)
        // ô cờ: hơi thấp hơn khung, mỗi ô là một tấm có khe mảnh
        val gap = 0.012f
        if (!tiles) { b.quadY(-4f, -4f, 4f, 4f, GLASS_BED + 0.001f, GLASS_BED_COLOR, 6f); return b.toArray() }
        for (f in 0 until 8) for (r in 0 until 8) {
            val x0 = f - 4f; val z0 = 3f - r
            val light = allLight || (f + r) % 2 == 1
            b.box(x0 + 0.5f, top + 0.012f, z0 + 0.5f, 1f - gap, 0.03f, 1f - gap, if (light) MARBLE else LACQUER, if (light) M_MARBLE else M_LACQUER)
        }
        return b.toArray()
    }

    /** Mặt nền dưới ô kính (bàn Mã đi tuần). */
    const val GLASS_BED = -0.06f
    /** Nền xám lạnh bóng dưới ô kính (cho kính có chiều sâu, ô đỏ không bị loãng thành hồng). */
    val GLASS_BED_COLOR = floatArrayOf(0.42f, 0.46f, 0.52f)
    /** Mã vật liệu ô kính (vật liệu knightglass). */
    const val M_GLASS = 11f

    /** 64 khối kính dày của bàn Mã đi tuần (mặt trên ở mặt ô cờ 0.027, đáy ở [GLASS_BED]), khe giữa ô rộng để thấy cạnh kính. */
    fun glassTiles(): FloatArray {
        val b = Builder()
        val top = 0.027f; val gap = 0.05f
        for (f in 0 until 8) for (r in 0 until 8)
            b.box(f - 3.5f, (top + GLASS_BED) / 2, 3.5f - r, 1f - gap, top - GLASS_BED - 0.002f, 1f - gap, MARBLE, M_GLASS)
        return b.toArray()
    }

    /** Sàn phòng chụp (riêng để bộ vẽ Filament không cho sàn đổ bóng). */
    fun floor(): FloatArray { val b = Builder(); b.quadY(-60f, -60f, 60f, 60f, -BOARD_DEPTH, FLOOR, M_FLOOR); return b.toArray() }
}
