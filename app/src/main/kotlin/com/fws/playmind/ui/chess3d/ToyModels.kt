package com.fws.playmind.ui.chess3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hình 3D cho bàn Quoridor và Wall Go (theo ảnh bộ cờ thật người dùng gửi), cùng định dạng đỉnh với [Models].
 * Màu đỉnh là màu tuyến tính; mã vật liệu xem chess.mat (6 nhựa bóng, 7 nhựa in 3D, 8 nhựa mịn, 9 nhựa ánh kim, 10 mặt bàn).
 *
 * Quoridor: đế nhựa xanh nhạt làm rãnh, 81 ô đồng in 3D, quanh bàn là dải ô dài (chỗ dựng tường dự trữ) và bốn ô góc bo tròn;
 * tường là tấm bạc ánh kim dựng đứng, quân dạng chốt: chân loe, cổ mảnh, đầu tròn. Ô cách nhau 1, ô (r, c) ở x = c - 4, z = r - 4.
 *
 * Wall Go: khay nhựa màu be có thành, 49 ô cách nhau bằng khe hẹp, chốt nhỏ trên thành ở đầu mỗi khe; tường là tấm nhựa màu
 * cắm vào khe, quân dạng trụ đầu tròn. Ô (r, c) ở x = c - 3, z = r - 3.
 */
internal object ToyModels {
    const val M_GLOSS = 6f
    const val M_PRINT = 7f
    const val M_SATIN = 8f
    const val M_SILK = 9f
    const val M_TABLE = 10f

    /** Màu sRGB 0xRRGGBB -> tuyến tính. */
    fun srgb(hex: Int): FloatArray = FloatArray(3) { i ->
        val c = ((hex shr (16 - 8 * i)) and 255) / 255.0
        (if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)).toFloat()
    }

    /** Màu bốn bên (đỏ, xanh dương, xanh lá, vàng), như PlayerColors của giao diện 2D. */
    val PLAYER = listOf(0xE5483D, 0x3C7DF0, 0x2FB36A, 0xF2C230).map { srgb(it) }

    // ───────────── Khối cơ bản ─────────────

    /**
     * Viền hình chữ nhật bo góc (nửa cạnh hx, hz) quanh (cx, cz), bán kính từng góc theo thứ tự (+x+z, -x+z, -x-z, +x-z).
     * Mỗi điểm kèm pháp tuyến ngang hướng ra ngoài: (x, z, nx, nz).
     */
    private fun roundRect(cx: Float, cz: Float, hx: Float, hz: Float, radii: FloatArray, seg: Int = 6): List<FloatArray> {
        val out = ArrayList<FloatArray>()
        val sx = floatArrayOf(1f, -1f, -1f, 1f); val sz = floatArrayOf(1f, 1f, -1f, -1f)
        for (k in 0 until 4) {
            val r = radii[k].coerceAtLeast(0.002f)
            val ox = cx + sx[k] * (hx - r); val oz = cz + sz[k] * (hz - r)
            for (i in 0..seg) {
                val a = (PI / 2 * k + PI / 2 * i / seg).toFloat()
                out += floatArrayOf(ox + r * cos(a), oz + r * sin(a), cos(a), sin(a))
            }
        }
        return out
    }

    /**
     * Tấm bo góc đứng từ y0 tới y1, mép trên vát [ch] (vát 45°), mặt trên phẳng. Không có mặt đáy (luôn nằm trên mặt khác).
     */
    fun slab(
        b: Models.Builder, cx: Float, cz: Float, hx: Float, hz: Float, y0: Float, y1: Float,
        col: FloatArray, mat: Float, r: Float = 0.04f, ch: Float = 0.02f, radii: FloatArray? = null, seg: Int = 6,
    ) {
        val rr = radii ?: floatArrayOf(r, r, r, r)
        val outer = roundRect(cx, cz, hx, hz, rr, seg)
        val inner = roundRect(cx, cz, hx - ch, hz - ch, FloatArray(4) { max(rr[it] - ch, 0.002f) }, seg)
        val ym = y1 - ch
        val n = outer.size
        val k = 1f / sqrt(2f)
        for (i in 0 until n) {
            val a = outer[i]; val c = outer[(i + 1) % n]
            // thành đứng
            b.vertex(a[0], y0, a[1], a[2], 0f, a[3], col, mat); b.vertex(c[0], y0, c[1], c[2], 0f, c[3], col, mat); b.vertex(c[0], ym, c[1], c[2], 0f, c[3], col, mat)
            b.vertex(a[0], y0, a[1], a[2], 0f, a[3], col, mat); b.vertex(c[0], ym, c[1], c[2], 0f, c[3], col, mat); b.vertex(a[0], ym, a[1], a[2], 0f, a[3], col, mat)
            // mép vát
            val ia = inner[i]; val ic = inner[(i + 1) % n]
            b.vertex(a[0], ym, a[1], a[2] * k, k, a[3] * k, col, mat); b.vertex(c[0], ym, c[1], c[2] * k, k, c[3] * k, col, mat); b.vertex(ic[0], y1, ic[1], c[2] * k, k, c[3] * k, col, mat)
            b.vertex(a[0], ym, a[1], a[2] * k, k, a[3] * k, col, mat); b.vertex(ic[0], y1, ic[1], c[2] * k, k, c[3] * k, col, mat); b.vertex(ia[0], y1, ia[1], a[2] * k, k, a[3] * k, col, mat)
            // mặt trên (quạt từ tâm)
            b.vertex(cx, y1, cz, 0f, 1f, 0f, col, mat); b.vertex(ia[0], y1, ia[1], 0f, 1f, 0f, col, mat); b.vertex(ic[0], y1, ic[1], 0f, 1f, 0f, col, mat)
        }
    }

    // ───────────── Quoridor ─────────────

    /** Mặt trên các ô Quoridor (quân đứng ở độ cao này). */
    const val Q_TOP = 0.13f
    const val Q_TILE = 0.78f
    /** Độ sâu dải dựng tường dự trữ quanh bàn và tâm của dải (tính từ giữa bàn). */
    const val Q_LANE = 1.45f
    const val Q_LANE_C = 4.5f + (1f - Q_TILE) / 2 + Q_LANE / 2
    const val Q_HALF = 4.5f + (1f - Q_TILE) / 2 + Q_LANE + 0.13f
    const val Q_BASE = 0.22f
    const val Q_WALL_H = 0.60f
    const val Q_WALL_T = 0.15f
    val Q_COPPER = srgb(0xB4673E)
    val Q_BLUE = srgb(0xBFE4EE)
    val Q_SILVER = srgb(0xC9CDD6)
    val Q_TABLE_COL = srgb(0x2B2C2E)

    fun quoridorBoard(): FloatArray {
        val b = Models.Builder()
        // đế xanh nhạt: phần lộ ra giữa các ô chính là rãnh
        slab(b, 0f, 0f, Q_HALF, Q_HALF, -Q_BASE, 0f, Q_BLUE, M_PRINT, r = 0.75f, ch = 0.03f, seg = 10)
        val h = Q_TILE / 2
        fun tile(cx: Float, cz: Float, hx: Float, hz: Float, radii: FloatArray? = null) =
            slab(b, cx, cz, hx, hz, 0f, Q_TOP, Q_COPPER, M_PRINT, r = 0.05f, ch = 0.025f, radii = radii, seg = if (radii != null) 9 else 3)
        for (r in 0 until 9) for (c in 0 until 9) tile(c - 4f, r - 4f, h, h)
        // dải dựng tường bốn phía: mỗi cột / hàng một ô dài
        val lh = Q_LANE / 2
        for (i in 0 until 9) {
            val p = i - 4f
            tile(p, -Q_LANE_C, h, lh); tile(p, Q_LANE_C, h, lh)
            tile(-Q_LANE_C, p, lh, h); tile(Q_LANE_C, p, lh, h)
        }
        // bốn ô góc, bo tròn góc ngoài
        val big = 0.62f; val s = 0.05f
        tile(Q_LANE_C, Q_LANE_C, lh, lh, floatArrayOf(big, s, s, s))
        tile(-Q_LANE_C, Q_LANE_C, lh, lh, floatArrayOf(s, big, s, s))
        tile(-Q_LANE_C, -Q_LANE_C, lh, lh, floatArrayOf(s, s, big, s))
        tile(Q_LANE_C, -Q_LANE_C, lh, lh, floatArrayOf(s, s, s, big))
        return b.toArray()
    }

    fun quoridorFloor(): FloatArray { val b = Models.Builder(); b.quadY(-70f, -70f, 70f, 70f, -Q_BASE, Q_TABLE_COL, M_TABLE); return b.toArray() }

    /** Tường Quoridor: tấm bạc dài 2 ô + rãnh, nằm theo trục x, gốc ở giữa đáy (đáy chạm mặt đế, y = 0). */
    fun quoridorWall(): FloatArray {
        val b = Models.Builder()
        slab(b, 0f, 0f, Q_TILE + (1f - Q_TILE) / 2, Q_WALL_T / 2, 0f, Q_WALL_H, Q_SILVER, M_SILK, r = 0.035f, ch = 0.025f, seg = 3)
        return b.toArray()
    }

    /** Dải màu của người đặt tường, nằm trong rãnh dưới tấm tường. */
    fun quoridorStrip(col: FloatArray): FloatArray {
        val b = Models.Builder()
        slab(b, 0f, 0f, Q_TILE + (1f - Q_TILE) / 2 + 0.02f, (1f - Q_TILE) / 2 - 0.01f, 0f, 0.035f, col, M_GLOSS, r = 0.03f, ch = 0.01f, seg = 2)
        return b.toArray()
    }

    /** Quân Quoridor: chân loe tròn, cổ mảnh, đầu tròn (cao ~0.96), nhựa ánh kim màu [col]. */
    fun quoridorPawn(col: FloatArray): FloatArray {
        val b = Models.Builder()
        val p = ArrayList<Models.P>()
        p += listOf(
            Models.P(0f, 0f), Models.P(0.27f, 0f), Models.P(0.29f, 0.02f), Models.P(0.295f, 0.05f), Models.P(0.28f, 0.095f),
            Models.P(0.24f, 0.14f), Models.P(0.18f, 0.19f), Models.P(0.125f, 0.25f), Models.P(0.092f, 0.32f), Models.P(0.078f, 0.40f),
            Models.P(0.078f, 0.49f),
        )
        val cy = 0.69f; val rad = 0.165f
        for (i in 0..14) {
            val a = (-PI / 3 + (PI / 2 + PI / 3) * i / 14).toFloat()
            p += Models.P(if (i == 14) 0f else rad * cos(a), cy + rad * sin(a))
        }
        val k = 1.12f
        b.lathe(p.map { Models.P(it.r * k, it.y * k) }, col, M_SILK, segs = 36)
        return b.toArray()
    }

    /** Chiều cao quân Quoridor (để chạm chọn). */
    const val Q_PAWN_H = 0.96f

    // ───────────── Wall Go ─────────────

    const val W_GROOVE = 0.08f
    const val W_DEPTH = 0.06f
    const val W_RIM_IN = 3.5f + 0.03f
    const val W_RIM_OUT = W_RIM_IN + 0.26f
    const val W_RIM_TOP = 0.30f
    const val W_BASE = 0.34f
    const val W_WALL_H = 0.44f
    const val W_WALL_T = 0.065f
    const val W_PAWN_H = 0.55f
    val W_TAN = srgb(0xCDB28D)
    val W_SLOT = srgb(0x7A6249)
    val W_NEUTRAL = srgb(0xDDE0EA)
    val W_TABLE_COL = srgb(0xEEEDEB)

    fun wallGoBoard(): FloatArray {
        val b = Models.Builder()
        // thân khay
        slab(b, 0f, 0f, W_RIM_OUT, W_RIM_OUT, -W_BASE, -W_DEPTH, W_TAN, M_SATIN, r = 0.22f, ch = 0.01f, seg = 8)
        // đáy khe (tối hơn)
        b.quadY(-W_RIM_IN, -W_RIM_IN, W_RIM_IN, W_RIM_IN, -W_DEPTH + 0.001f, W_SLOT, M_SATIN)
        // 49 ô
        val h = (1f - W_GROOVE) / 2
        for (r in 0 until 7) for (c in 0 until 7) slab(b, c - 3f, r - 3f, h, h, -W_DEPTH, 0f, W_TAN, M_SATIN, r = 0.03f, ch = 0.012f, seg = 3)
        // thành khay bốn phía
        val t = (W_RIM_OUT - W_RIM_IN) / 2; val mid = W_RIM_IN + t
        slab(b, 0f, mid, W_RIM_OUT, t, -W_DEPTH, W_RIM_TOP, W_TAN, M_SATIN, r = 0.02f, ch = 0.03f, radii = floatArrayOf(0.22f, 0.22f, 0.02f, 0.02f), seg = 8)
        slab(b, 0f, -mid, W_RIM_OUT, t, -W_DEPTH, W_RIM_TOP, W_TAN, M_SATIN, r = 0.02f, ch = 0.03f, radii = floatArrayOf(0.02f, 0.02f, 0.22f, 0.22f), seg = 8)
        slab(b, mid, 0f, t, W_RIM_IN, -W_DEPTH, W_RIM_TOP, W_TAN, M_SATIN, r = 0.01f, ch = 0.03f, seg = 2)
        slab(b, -mid, 0f, t, W_RIM_IN, -W_DEPTH, W_RIM_TOP, W_TAN, M_SATIN, r = 0.01f, ch = 0.03f, seg = 2)
        // chốt nhỏ trên mép trong của thành, ở đầu mỗi khe
        val pin = listOf(Models.P(0f, 0f), Models.P(0.032f, 0f), Models.P(0.032f, 0.13f), Models.P(0.02f, 0.15f), Models.P(0f, 0.15f))
        val pc = W_RIM_IN + 0.06f
        for (k in 1 until 7) {
            val p = k - 3.5f
            b.lathe(pin, W_TAN, M_SATIN, p, W_RIM_TOP - 0.02f, pc, 10); b.lathe(pin, W_TAN, M_SATIN, p, W_RIM_TOP - 0.02f, -pc, 10)
            b.lathe(pin, W_TAN, M_SATIN, pc, W_RIM_TOP - 0.02f, p, 10); b.lathe(pin, W_TAN, M_SATIN, -pc, W_RIM_TOP - 0.02f, p, 10)
        }
        return b.toArray()
    }

    fun wallGoFloor(): FloatArray { val b = Models.Builder(); b.quadY(-60f, -60f, 60f, 60f, -W_BASE, W_TABLE_COL, M_TABLE); return b.toArray() }

    /** Tường Wall Go: tấm nhựa màu dài gần một ô, nằm theo trục x, gốc ở giữa, đáy cắm trong khe (y = -W_DEPTH). */
    fun wallGoWall(col: FloatArray): FloatArray {
        val b = Models.Builder()
        slab(b, 0f, 0f, 0.47f, W_WALL_T / 2, -W_DEPTH, W_WALL_H - W_DEPTH, col, M_SATIN, r = 0.025f, ch = 0.015f, seg = 3)
        return b.toArray()
    }

    /** Quân Wall Go: trụ tròn đầu vòm, nhựa bóng màu [col]. */
    fun wallGoPawn(col: FloatArray): FloatArray {
        val b = Models.Builder()
        val rad = 0.21f; val cyl = W_PAWN_H - rad
        val p = arrayListOf(Models.P(0f, 0f), Models.P(rad - 0.02f, 0f), Models.P(rad - 0.004f, 0.006f), Models.P(rad, 0.022f), Models.P(rad, cyl))
        for (i in 1..12) { val a = (PI / 2 * i / 12).toFloat(); p += Models.P(if (i == 12) 0f else rad * cos(a), cyl + rad * sin(a)) }
        b.lathe(p, col, M_GLOSS, segs = 36)
        return b.toArray()
    }

    // ───────────── Cờ tướng ─────────────

    /** Nửa bề rộng / dài mặt bàn cờ (lưới 8 x 9 bước + lề XQ_MARGIN 0.86, khớp ảnh mặt bàn và xiangqi.mat). */
    const val X_HX = 4.86f
    const val X_HZ = 5.36f
    const val X_LIP = 0.32f
    const val X_LIP_H = 0.07f
    const val X_TOP_HX = X_HX + X_LIP + 0.14f
    const val X_TOP_HZ = X_HZ + X_LIP + 0.14f
    const val X_FLOOR = -1.95f
    const val X_PIECE_R = 0.44f
    const val X_PIECE_H = 0.26f
    const val M_FLOORWOOD = 10f
    const val M_XBOARD = 11f
    const val M_ROSE = 13f
    const val M_BEECH = 14f
    val X_ROSE = srgb(0x8E4A2B)
    val X_ROSE_DARK = srgb(0x6A3220)
    val X_BEECH = srgb(0xE7CD9E)
    val X_FLOOR_COL = srgb(0x7A5A40)

    /** Bàn trà gỗ hồng: mặt bàn cờ (ảnh), gờ khung, mặt bàn dày bo góc, eo thắt có ô chạm, thanh dưới, bốn chân móng ngựa. */
    fun xiangqiTable(): FloatArray {
        val b = Models.Builder()
        b.quadY(-X_HX, -X_HZ, X_HX, X_HZ, 0f, X_ROSE, M_XBOARD)
        // gờ khung quanh mặt bàn cờ
        val lx = X_HX + X_LIP / 2; val lz = X_HZ + X_LIP / 2
        slab(b, 0f, -lz, X_HX + X_LIP, X_LIP / 2, -0.02f, X_LIP_H, X_ROSE, M_ROSE, r = 0.04f, ch = 0.025f, seg = 2)
        slab(b, 0f, lz, X_HX + X_LIP, X_LIP / 2, -0.02f, X_LIP_H, X_ROSE, M_ROSE, r = 0.04f, ch = 0.025f, seg = 2)
        slab(b, -lx, 0f, X_LIP / 2, X_HZ, -0.02f, X_LIP_H, X_ROSE, M_ROSE, r = 0.01f, ch = 0.025f, seg = 2)
        slab(b, lx, 0f, X_LIP / 2, X_HZ, -0.02f, X_LIP_H, X_ROSE, M_ROSE, r = 0.01f, ch = 0.025f, seg = 2)
        // mặt bàn dày
        slab(b, 0f, 0f, X_TOP_HX, X_TOP_HZ, -0.36f, -0.005f, X_ROSE, M_ROSE, r = 0.30f, ch = 0.08f, seg = 8)
        // eo thắt (lùi vào) + gờ chạm nổi chạy quanh
        slab(b, 0f, 0f, X_TOP_HX - 0.30f, X_TOP_HZ - 0.30f, -0.70f, -0.36f, X_ROSE_DARK, M_ROSE, r = 0.12f, ch = 0.01f, seg = 6)
        slab(b, 0f, 0f, X_TOP_HX - 0.24f, X_TOP_HZ - 0.24f, -0.56f, -0.50f, X_ROSE, M_ROSE, r = 0.14f, ch = 0.02f, seg = 6)
        // ô chạm lõm giả: các khung nổi mảnh trên eo, mỗi cạnh 3 ô
        val ex = X_TOP_HX - 0.30f; val ez = X_TOP_HZ - 0.30f
        for (side in 0 until 4) {
            val along = if (side % 2 == 0) ex else ez
            for (k in -1..1) {
                val c = k * along * 0.62f; val half = along * 0.26f
                fun bar(u: Float, hu: Float, y0: Float, y1: Float) {
                    val d = 0.025f
                    when (side) {
                        0 -> b.box(u, (y0 + y1) / 2, ez + d / 2, hu * 2, y1 - y0, d, X_ROSE, M_ROSE)
                        2 -> b.box(u, (y0 + y1) / 2, -ez - d / 2, hu * 2, y1 - y0, d, X_ROSE, M_ROSE)
                        1 -> b.box(ex + d / 2, (y0 + y1) / 2, u, d, y1 - y0, hu * 2, X_ROSE, M_ROSE)
                        else -> b.box(-ex - d / 2, (y0 + y1) / 2, u, d, y1 - y0, hu * 2, X_ROSE, M_ROSE)
                    }
                }
                bar(c, half, -0.66f, -0.635f); bar(c, half, -0.425f, -0.40f)
                bar(c - half, 0.0125f, -0.66f, -0.40f); bar(c + half, 0.0125f, -0.66f, -0.40f)
            }
        }
        // thanh dưới
        slab(b, 0f, 0f, X_TOP_HX - 0.12f, X_TOP_HZ - 0.12f, -0.86f, -0.70f, X_ROSE, M_ROSE, r = 0.22f, ch = 0.04f, seg = 6)
        // chân: thân vuông thon dần + móng ngựa quặp vào trong
        for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) {
            val cx = sx * (X_TOP_HX - 0.48f); val cz = sz * (X_TOP_HZ - 0.48f)
            slab(b, cx, cz, 0.27f, 0.27f, -1.55f, -0.86f, X_ROSE, M_ROSE, r = 0.05f, ch = 0.01f, seg = 2)
            slab(b, cx - sx * 0.04f, cz - sz * 0.04f, 0.24f, 0.24f, -1.80f, -1.55f, X_ROSE, M_ROSE, r = 0.08f, ch = 0.03f, seg = 3)
            slab(b, cx + sx * 0.03f, cz + sz * 0.03f, 0.29f, 0.29f, X_FLOOR, -1.80f, X_ROSE_DARK, M_ROSE, r = 0.10f, ch = 0.04f, seg = 3)
        }
        return b.toArray()
    }

    fun xiangqiFloor(): FloatArray { val b = Models.Builder(); b.quadY(-60f, -60f, 60f, 60f, X_FLOOR, X_FLOOR_COL, M_FLOORWOOD); return b.toArray() }

    /** Quân cờ tướng: đĩa gỗ dẻ dày cạnh bo tròn, mặt trên mang chữ thứ [glyph] (0..13) màu mực [ink]. */
    fun xiangqiPiece(glyph: Int, ink: FloatArray): FloatArray {
        val b = Models.Builder()
        val r = X_PIECE_R; val h = X_PIECE_H; val top = 0.37f
        val prof = listOf(
            Models.P(0f, 0f), Models.P(r - 0.05f, 0f), Models.P(r - 0.012f, 0.012f), Models.P(r, 0.05f), Models.P(r, h - 0.07f),
            Models.P(r - 0.008f, h - 0.035f), Models.P(r - 0.03f, h - 0.01f), Models.P(top + 0.01f, h),
        )
        b.lathe(prof, X_BEECH, M_BEECH, segs = 48)
        val n = 48; val id = 20f + glyph
        for (i in 0 until n) {
            val a0 = (2 * PI * i / n).toFloat(); val a1 = (2 * PI * (i + 1) / n).toFloat()
            val rt = top + 0.01f
            b.vertex(0f, h, 0f, 0f, 1f, 0f, ink, id)
            b.vertex(rt * cos(a1), h, rt * sin(a1), 0f, 1f, 0f, ink, id)
            b.vertex(rt * cos(a0), h, rt * sin(a0), 0f, 1f, 0f, ink, id)
        }
        return b.toArray()
    }
}
