package com.fws.playmind.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Toàn bộ phần VẼ bàn cờ và quân cờ của 3 game (hàm thuần trên DrawScope, không phụ thuộc Compose runtime).
 * Phong cách theo ảnh tham chiếu:
 *  - Cờ vua: quân tiện bạc/đen viền vàng, bàn đen - trắng ngọc trai có khung đen khảm vàng.
 *  - Cờ tướng: bàn lá vàng khắc bản đồ, khung gỗ đỏ thẫm, quân là đĩa kính trong suốt.
 *  - Caro: bàn gỗ sồi sáng vô hạn, X gỗ sẫm, O vòng gỗ sáng.
 */
internal object Lux {
    val goldHi = Color(0xFFFFE9A6); val gold = Color(0xFFD9A93A); val goldLo = Color(0xFF8C6414)
    val goldBright = Color(0xFFE3B64E)
    fun goldBrush(a: Offset, b: Offset) = Brush.linearGradient(0f to goldHi, .45f to gold, 1f to goldLo, start = a, end = b)
}

/** Số ngẫu nhiên xác định (để vân gỗ, hạt vàng... luôn giống nhau giữa các lần vẽ). */
internal fun hash01(a: Int, b: Int = 0): Float {
    var h = a * 374761393 + b * 668265263 + 0x2545F491
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777216f
}

// ═════════════════════════════ CỜ VUA ═════════════════════════════

fun DrawScope.drawChessPiece(type: Int, white: Boolean, topLeft: Offset, cell: Float) {
    val sc = cell * 0.98f / 100f
    val tx = topLeft.x + (cell - 100f * sc) / 2f
    val ty = topLeft.y + cell * 0.03f
    // bóng đổ mềm dưới chân
    drawOval(Color.Black.copy(alpha = .16f), Offset(topLeft.x + cell * .17f, topLeft.y + cell * .83f), Size(cell * .66f, cell * .13f))
    drawOval(Color.Black.copy(alpha = .16f), Offset(topLeft.x + cell * .23f, topLeft.y + cell * .855f), Size(cell * .54f, cell * .09f))
    withTransform({ translate(tx, ty); scale(sc, sc, pivot = Offset.Zero) }) {
        drawLayers(ChessArt.layers(type, white))
    }
}

/** Khung + 64 ô. Trả về cạnh một ô. Mọi vị trí ô tính theo [chessSquareOrigin]. */
fun chessFrame(side: Float) = side * 0.052f

fun DrawScope.drawChessBoard(tm: TextMeasurer, flip: Boolean) {
    val side = size.width
    val fr = chessFrame(side)
    val s = (side - 2 * fr) / 8f
    val rr = CornerRadius(side * .035f)
    // khung sơn mài đen
    drawRoundRect(Brush.linearGradient(0f to Color(0xFF34343E), .5f to Color(0xFF0C0C11), 1f to Color(0xFF24242C), start = Offset.Zero, end = Offset(side, side)), Offset.Zero, Size(side, side), rr)
    drawRoundRect(Color.White.copy(alpha = .12f), Offset(side * .004f, side * .004f), Size(side * .992f, side * .992f), rr, style = Stroke(side * .004f))
    // dải vàng khảm
    val inlay = fr * .2f
    drawRoundRect(Lux.goldBrush(Offset.Zero, Offset(side, side)), Offset(inlay, inlay), Size(side - 2 * inlay, side - 2 * inlay), CornerRadius(side * .02f), style = Stroke(fr * .08f))
    drawRoundRect(Lux.gold.copy(alpha = .55f), Offset(fr * .06f, fr * .06f), Size(side - fr * .12f, side - fr * .12f), rr, style = Stroke(fr * .03f))
    // ô cờ
    for (r in 0 until 8) for (c in 0 until 8) {
        val x = fr + c * s; val y = fr + r * s
        val light = (r + c) % 2 == 0
        if (light) {
            drawRect(Brush.linearGradient(0f to Color(0xFFFFFFFF), .6f to Color(0xFFF3EFE3), 1f to Color(0xFFE2DCCB), start = Offset(x, y), end = Offset(x + s, y + s)), Offset(x, y), Size(s, s))
            drawRect(Color.White.copy(alpha = .7f), Offset(x, y), Size(s, s * .04f))
        } else {
            drawRect(Brush.linearGradient(0f to Color(0xFF3A3A46), .55f to Color(0xFF1B1B23), 1f to Color(0xFF0E0E13), start = Offset(x, y), end = Offset(x + s, y + s)), Offset(x, y), Size(s, s))
            drawRect(Color.White.copy(alpha = .16f), Offset(x, y), Size(s, s * .04f))
        }
    }
    // gờ vàng quanh bàn
    drawRect(Lux.gold.copy(alpha = .9f), Offset(fr, fr), Size(8 * s, 8 * s), style = Stroke(s * .028f))
    // toạ độ trên khung
    val st = TextStyle(color = Lux.gold.copy(alpha = .95f), fontSize = (fr * .55f).toSp(), fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif)
    for (i in 0 until 8) {
        val file = ('a' + (if (flip) 7 - i else i)).toString()
        val rank = ('1' + (if (flip) i else 7 - i)).toString()
        val tf = tm.measure(file, st); val tr = tm.measure(rank, st)
        drawText(tf, topLeft = Offset(fr + i * s + (s - tf.size.width) / 2f, side - fr + (fr - tf.size.height) / 2f))
        drawText(tr, topLeft = Offset((fr - tr.size.width) / 2f, fr + i * s + (s - tr.size.height) / 2f))
    }
}

// ═════════════════════════════ CỜ TƯỚNG ═════════════════════════════

/** Tỉ lệ bàn cờ tướng (rộng/cao) và lề từ mép đến đường kẻ ngoài cùng, tính theo bước lưới. */
const val XQ_MARGIN = 0.86f
const val XQ_ASPECT = (8f + 2 * XQ_MARGIN) / (9f + 2 * XQ_MARGIN)

private fun xqSpiral(cx: Float, cy: Float, r0: Float, turns: Float, sx: Float, sy: Float, rot: Float): Path {
    val p = Path()
    val n = 46
    for (i in 0..n) {
        val t = i / n.toFloat()
        val a = rot + t * turns * 2f * PI.toFloat()
        val r = r0 * (1f - t * .92f)
        val x = cx + sx * r * cos(a); val y = cy + sy * r * sin(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    return p
}

/**
 * Bàn cờ tướng theo ảnh bộ cờ gỗ thật: khung gỗ hồng sẫm vát cạnh, mặt gỗ đỏ cam có vân, đường kẻ khắc chìm (lòng rãnh sáng
 * màu gỗ mộc, mép dưới tối), chữ "楚河 漢界" khắc thư pháp. [framed] = false: chỉ mặt bàn (làm vân mặt bàn 3D, khung do bàn trà 3D lo).
 */
fun DrawScope.drawXiangqiBoard(tm: TextMeasurer, flip: Boolean, framed: Boolean = true) {
    val w = size.width; val h = size.height
    val s = w / (8f + 2 * XQ_MARGIN)
    val m = XQ_MARGIN * s
    val fr = if (framed) s * .30f else 0f      // độ dày khung gỗ
    val rr = CornerRadius(s * .22f)
    if (framed) {
        // khung gỗ hồng sẫm, vát sáng mép trên trái, tối mép dưới phải
        drawRoundRect(Brush.linearGradient(0f to Color(0xFFA25A35), .5f to Color(0xFF85432A), 1f to Color(0xFF5E2C1A), start = Offset.Zero, end = Offset(w, h)), Offset.Zero, size, rr)
        drawRoundRect(Color(0xFFFFD9B0).copy(alpha = .30f), Offset(s * .02f, s * .02f), Size(w - s * .04f, h - s * .04f), rr, style = Stroke(s * .035f))
        drawRoundRect(Color.Black.copy(alpha = .35f), Offset(fr - s * .03f, fr - s * .03f), Size(w - 2 * fr + s * .06f, h - 2 * fr + s * .06f), CornerRadius(s * .1f), style = Stroke(s * .05f))
    }
    // mặt gỗ đỏ cam
    val px = fr; val py = fr; val pw = w - 2 * fr; val ph = h - 2 * fr
    val prr = CornerRadius(if (framed) s * .08f else 0f)
    drawRoundRect(Brush.linearGradient(0f to Color(0xFFDDA273), .5f to Color(0xFFCB8857), 1f to Color(0xFFBC7646), start = Offset(px, py), end = Offset(px + pw, py + ph)), Offset(px, py), Size(pw, ph), prr)
    // vân gỗ dọc (thớ chạy theo chiều dài bàn) lượn sóng, đậm nhạt xen kẽ
    val grain = Color(0xFF7A3E1C)
    for (k in 0 until 60) {
        val x0 = px + pw * (k + hash01(k, 21) * .8f) / 60f
        val p = Path(); p.moveTo(x0, py)
        var y = py
        while (y < py + ph) {
            val ny = min(y + s * (1.4f + hash01(k, (y / s).toInt() + 5) * 1.3f), py + ph)
            p.quadraticTo(x0 + (hash01(k, (y / s).toInt() + 9) - .5f) * s * .26f, (y + ny) / 2f, x0 + (hash01(k, (ny / s).toInt() + 13) - .5f) * s * .12f, ny)
            y = ny
        }
        val light = hash01(k, 33) > .7f
        drawPath(p, (if (light) Color(0xFFF2C08E) else grain).copy(alpha = (if (light) .10f else .06f) + hash01(k, 30) * .10f), style = Stroke(s * (.012f + hash01(k, 31) * .03f), cap = StrokeCap.Round))
    }
    for (i in 0 until 4) {
        val kx = px + pw * (.12f + hash01(i, 41) * .76f); val ky = py + ph * (.10f + hash01(i, 42) * .80f)
        for (j in 0..2) drawOval(grain.copy(alpha = .09f), Offset(kx - s * (.06f + j * .06f), ky - s * (.18f + j * .14f)), Size(s * (.12f + j * .12f), s * (.36f + j * .28f)), style = Stroke(s * .012f))
    }
    // lớp sơn bóng: ánh sáng mềm từ góc trên trái
    drawRoundRect(Brush.radialGradient(0f to Color.White.copy(alpha = .16f), 1f to Color.Transparent, center = Offset(px + pw * .25f, py + ph * .2f), radius = pw * .9f), Offset(px, py), Size(pw, ph), prr)
    // lưới khắc chìm: mép tối lệch xuống dưới phải + lòng rãnh sáng
    val dark = Color(0xFF5A2A12).copy(alpha = .55f)
    val pale = Color(0xFFF7E2C2).copy(alpha = .92f)
    val lw = max(s * .028f, 1.2f)
    val sh = Offset(lw * .45f, lw * .55f)
    fun P(f: Int, r: Int) = Offset(m + f * s, m + r * s)
    fun ln(a: Offset, b: Offset, k: Float = 1f) { drawLine(dark, a + sh, b + sh, lw * k * 1.15f, StrokeCap.Round); drawLine(pale, a, b, lw * k, StrokeCap.Round) }
    ln(P(0, 0), P(8, 0), 1.6f); ln(P(0, 9), P(8, 9), 1.6f); ln(P(0, 0), P(0, 9), 1.6f); ln(P(8, 0), P(8, 9), 1.6f)
    for (r in 1..8) ln(P(0, r), P(8, r))
    for (f in 1..7) { ln(P(f, 0), P(f, 4)); ln(P(f, 5), P(f, 9)) }
    for (r0 in intArrayOf(0, 7)) { ln(P(3, r0), P(5, r0 + 2)); ln(P(5, r0), P(3, r0 + 2)) }
    // viền kép quanh lưới như bàn khắc
    val o = s * .13f
    drawRect(dark, P(0, 0) - Offset(o, o) + sh, Size(8 * s + 2 * o, 9 * s + 2 * o), style = Stroke(lw * 1.1f))
    drawRect(pale, P(0, 0) - Offset(o, o), Size(8 * s + 2 * o, 9 * s + 2 * o), style = Stroke(lw * .9f))
    // dấu góc ở vị trí pháo và tốt
    val tk = s * .10f; val gp = s * .08f
    fun tick(f: Int, r: Int) {
        val c = P(f, r)
        for (dx in intArrayOf(-1, 1)) for (dy in intArrayOf(-1, 1)) {
            if (f == 0 && dx < 0) continue
            if (f == 8 && dx > 0) continue
            val x = c.x + dx * gp; val y = c.y + dy * gp
            ln(Offset(x, y), Offset(x + dx * tk, y), .8f)
            ln(Offset(x, y), Offset(x, y + dy * tk), .8f)
        }
    }
    for (f in intArrayOf(1, 7)) { tick(f, 2); tick(f, 7) }
    for (f in intArrayOf(0, 2, 4, 6, 8)) { tick(f, 3); tick(f, 6) }
    // sông: chữ thư pháp khắc chìm màu nâu sẫm, mỗi bên quay về phía người ngồi bên đó
    val rs = TextStyle(color = Color(0xFF3E1C0B).copy(alpha = .86f), fontSize = (s * .62f).toSp(), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = (s * .25f).toSp(),
        shadow = Shadow(Color(0xFFFFE2BC).copy(alpha = .45f), Offset(s * .015f, s * .025f), s * .015f))
    val l = if (flip) "漢界" else "楚河"; val r = if (flip) "楚河" else "漢界"
    val ml = tm.measure(l, rs); val mr = tm.measure(r, rs)
    val ry = m + 4.5f * s - ml.size.height / 2f
    drawText(ml, topLeft = Offset(m + 1.0f * s, ry))
    // chữ bên phải quay ngược (đọc từ phía đối diện), như bàn cờ thật
    val rc = Offset(m + 7.0f * s - mr.size.width / 2f + mr.size.width / 2f, m + 4.5f * s)
    withTransform({ rotate(180f, rc) }) { drawText(mr, topLeft = Offset(rc.x - mr.size.width / 2f, rc.y - mr.size.height / 2f)) }
}

private val RED_CHARS = arrayOf("", "帥", "仕", "相", "傌", "俥", "炮", "兵")
private val BLK_CHARS = arrayOf("", "將", "士", "象", "馬", "車", "砲", "卒")

/** Chữ quân cờ tướng ([type] 1..7). */
fun xiangqiChar(red: Boolean, type: Int): String = (if (red) RED_CHARS else BLK_CHARS)[type]

/** Mực chữ: đỏ son (Đỏ) hoặc đen (Đen). */
fun xiangqiInk(red: Boolean): Color = if (red) Color(0xFFB8141F) else Color(0xFF17110C)

/**
 * Mặt khắc của quân cờ tướng: vòng khắc mảnh và chữ khắc chìm (bóng tối lệch lên trên trái, viền sáng dưới phải).
 * Dùng cho quân 2D và bản đồ chữ của quân 3D ([plain] = true: chỉ nét mực, không bóng, để làm mặt nạ chữ).
 */
fun DrawScope.drawXiangqiGlyph(c: Offset, rad: Float, red: Boolean, type: Int, tm: TextMeasurer, ink: Color = xiangqiInk(red), plain: Boolean = false) {
    if (!plain) drawCircle(Color(0xFFFFF4DE).copy(alpha = .55f), rad * .80f, c + Offset(rad * .012f, rad * .02f), style = Stroke(rad * .03f))
    drawCircle(ink.copy(alpha = if (plain) 1f else .70f), rad * .80f, c, style = Stroke(rad * .03f))
    val st = TextStyle(fontSize = (rad * 1.12f).toSp(), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
    val r = tm.measure(xiangqiChar(red, type), st)
    val tl = c - Offset(r.size.width / 2f, r.size.height / 2f + rad * .03f)
    if (!plain) drawText(r, color = Color(0xFFFFF1D6).copy(alpha = .7f), topLeft = tl + Offset(rad * .025f, rad * .035f))
    drawText(r, color = ink, topLeft = tl)
}

/** Quân cờ tướng 2D: đĩa gỗ dẻ sáng màu dày, cạnh vát tròn, chữ khắc đỏ / đen. [rad] = bán kính ngoài. */
fun DrawScope.drawXiangqiPiece(c: Offset, rad: Float, red: Boolean, type: Int, tm: TextMeasurer) {
    val edge = rad * .17f                    // độ dày nhìn thấy của thân đĩa
    drawOval(Color.Black.copy(alpha = .30f), Offset(c.x - rad * .98f, c.y + rad * .55f), Size(rad * 1.96f, rad * .62f))
    // thân đĩa (gỗ sẫm hơn ở dưới), rồi mặt đĩa
    drawCircle(Brush.verticalGradient(0f to Color(0xFFD9B27A), 1f to Color(0xFF9E7140), startY = c.y, endY = c.y + rad + edge), rad, c + Offset(0f, edge))
    drawCircle(Brush.radialGradient(0f to Color(0xFFFBEBCB), .7f to Color(0xFFEFD3A2), 1f to Color(0xFFDDB57D), center = c - Offset(rad * .30f, rad * .34f), radius = rad * 1.55f), rad, c)
    // cạnh vát: viền sáng phía trên, tối phía dưới
    drawCircle(Brush.verticalGradient(0f to Color.White.copy(alpha = .55f), .5f to Color.Transparent, 1f to Color(0xFF7A4E22).copy(alpha = .45f), startY = c.y - rad, endY = c.y + rad), rad * .965f, c, style = Stroke(rad * .07f))
    // vân gỗ mờ
    for (k in 0 until 5) {
        val yy = c.y - rad * .7f + rad * .35f * k
        drawLine(Color(0xFF9A6A35).copy(alpha = .07f), Offset(c.x - rad * .75f, yy), Offset(c.x + rad * .75f, yy + rad * .08f), rad * .035f)
    }
    drawXiangqiGlyph(c, rad, red, type, tm)
}

// ═════════════════════════════ CARO (bàn gỗ vô hạn) ═════════════════════════════

/**
 * Nền bàn caro vô hạn. Ô (x, y) chiếm [x, x+1) x [y, y+1) trong toạ độ thế giới; màn hình = offset + toạ độ * cell.
 * Vân gỗ và đường kẻ gắn với toạ độ thế giới nên khi kéo bàn cờ chúng trượt theo, không bị "bơi".
 */
fun DrawScope.drawCaroBoard(cell: Float, offX: Float, offY: Float) {
    val w = size.width; val h = size.height
    drawRect(Brush.linearGradient(0f to Color(0xFFF6ECDA), .5f to Color(0xFFEFE1C7), 1f to Color(0xFFE6D5B4), start = Offset.Zero, end = Offset(w, h)), Offset.Zero, size)
    // vân gỗ chạy ngang, neo theo toạ độ thế giới
    val gStep = .16f
    val k0 = floor(-offY / cell / gStep).toInt() - 1
    val k1 = floor((h - offY) / cell / gStep).toInt() + 1
    for (k in k0..k1) {
        val seed = hash01(k, 91)
        val a = .035f + hash01(k, 92) * .075f
        val col = if (hash01(k, 93) > .35f) Color(0xFF9A7A45) else Color(0xFFFFFFFF)
        val amp = (.05f + hash01(k, 94) * .14f) * cell
        val fr = .35f + hash01(k, 95) * .6f
        val ph = seed * 6.28f
        val wy = k * gStep
        val path = Path()
        var wx = floor(-offX / cell).toInt() - 1f
        val endX = (w - offX) / cell + 1f
        var first = true
        while (wx <= endX) {
            val x = offX + wx * cell
            val y = offY + wy * cell + sin(wx * fr + ph) * amp
            if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            wx += .8f
        }
        drawPath(path, col.copy(alpha = if (col == Color(0xFFFFFFFF)) a * 2.2f else a), style = Stroke(max(1f, cell * (.012f + hash01(k, 96) * .02f))))
    }
    // đường kẻ
    val x0 = floor(-offX / cell).toInt() - 1; val x1 = floor((w - offX) / cell).toInt() + 1
    val y0 = floor(-offY / cell).toInt() - 1; val y1 = floor((h - offY) / cell).toInt() + 1
    val base = Color(0xFF6B4F2C)
    val thin = max(1f, cell * .018f)
    for (x in x0..x1) {
        val sx = offX + x * cell
        val major = Math.floorMod(x, 5) == 0
        drawLine(base.copy(alpha = if (major) .62f else .36f), Offset(sx, 0f), Offset(sx, h), if (major) thin * 1.5f else thin)
    }
    for (y in y0..y1) {
        val sy = offY + y * cell
        val major = Math.floorMod(y, 5) == 0
        drawLine(base.copy(alpha = if (major) .62f else .36f), Offset(0f, sy), Offset(w, sy), if (major) thin * 1.5f else thin)
    }
    // dấu gốc toạ độ (ô đầu tiên)
    drawCircle(Lux.goldLo.copy(alpha = .35f), cell * .06f, Offset(offX + .5f * cell, offY + .5f * cell))
    // tối nhẹ ở mép để bàn như một vật thể
    drawRect(Brush.radialGradient(0f to Color.Transparent, .72f to Color.Transparent, 1f to Color(0xFF5A4020).copy(alpha = .20f), center = Offset(w / 2f, h / 2f), radius = max(w, h) * .72f), Offset.Zero, size)
}

fun DrawScope.drawCaroPiece(c: Offset, cell: Float, isX: Boolean) {
    val sc = cell * (if (isX) 1.0f else .94f) / 100f
    // bóng đổ mềm
    if (isX) {
        // bóng của chữ X cũng phải là hình chữ X (trước đây là hình bầu dục nên trông như bóng của quân O)
        val k = cell * .27f; val off = Offset(cell * .035f, cell * .07f); val sw = cell * .17f
        drawLine(Color.Black.copy(alpha = .14f), Offset(c.x - k, c.y - k) + off, Offset(c.x + k, c.y + k) + off, sw, StrokeCap.Round)
        drawLine(Color.Black.copy(alpha = .14f), Offset(c.x + k, c.y - k) + off, Offset(c.x - k, c.y + k) + off, sw, StrokeCap.Round)
    } else drawCircle(Color.Black.copy(alpha = .12f), cell * .30f, Offset(c.x + cell * .035f, c.y + cell * .07f), style = Stroke(cell * .12f))
    withTransform({ translate(c.x - 50f * sc, c.y - 50f * sc); scale(sc, sc, pivot = Offset.Zero) }) {
        drawLayers(if (isX) CaroArt.x else CaroArt.o)
    }
}

/** Ô đánh dấu nước đi gần nhất: viền vàng bốn góc. */
fun DrawScope.drawCaroLast(c: Offset, cell: Float) {
    val h = cell * .46f; val k = cell * .2f; val lw = max(2f, cell * .05f)
    drawRoundRect(Lux.gold.copy(alpha = .20f), c - Offset(h, h), Size(h * 2, h * 2), CornerRadius(cell * .1f))
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        val cx = c.x + sx * h; val cy = c.y + sy * h
        drawLine(Lux.gold, Offset(cx, cy), Offset(cx - sx * k, cy), lw, StrokeCap.Round)
        drawLine(Lux.gold, Offset(cx, cy), Offset(cx, cy - sy * k), lw, StrokeCap.Round)
    }
}

/** Vạch chiến thắng nối 5 quân. */
fun DrawScope.drawWinLine(a: Offset, b: Offset, cell: Float) {
    drawLine(Lux.gold.copy(alpha = .28f), a, b, cell * .5f, StrokeCap.Round)
    drawLine(Lux.goldLo, a, b, cell * .17f, StrokeCap.Round)
    drawLine(Lux.goldHi, a, b, cell * .10f, StrokeCap.Round)
}

// ═════════════════════════════ HUY HIỆU NHỎ ═════════════════════════════

/** Quân đại diện một bên (thanh người chơi, ô game, thẻ nổi bật). [s] = cạnh vùng vẽ. */
fun DrawScope.drawSideBadge(gameId: String, side: Int, tm: TextMeasurer, s: Float) {
    when (gameId) {
        "chess" -> drawChessPiece(6, side == 0, Offset.Zero, s)
        "xiangqi" -> drawXiangqiPiece(Offset(s / 2f, s / 2f), s * .46f, side == 0, 1, tm)
        "go" -> drawStone(Offset(s / 2f, s / 2f), s * .44f, side == 0)
        "wallgo" -> drawPawn(Offset(s / 2f, s * .56f), s * .27f, playerColor(side))
        "quoridor" -> drawQuoridorPawn(Offset(s / 2f, s * .86f), s * .25f, playerColor(side))
        "morris" -> drawStone(Offset(s / 2f, s / 2f), s * .4f, side == 0)
        "hilo" -> {
            drawCircle(lerp(playerColor(side), Color(0xFF6A3FD0), .3f), s * .38f, Offset(s / 2f, s / 2f))
            drawCircle(Color.White.copy(alpha = .8f), s * .38f, Offset(s / 2f, s / 2f), style = Stroke(s * .06f))
            drawCircle(Color.White.copy(alpha = .55f), s * .22f, Offset(s / 2f, s / 2f), style = Stroke(s * .03f))
        }
        "meadow" -> {
            drawRoundRect(lerp(playerColor(side), Color(0xFF3FA34D), .18f), Offset(s * .14f, s * .14f), Size(s * .72f, s * .72f), CornerRadius(s * .16f))
            drawRoundRect(Color.Black.copy(alpha = .25f), Offset(s * .14f, s * .14f), Size(s * .72f, s * .72f), CornerRadius(s * .16f), style = Stroke(s * .05f))
        }
        else -> drawCaroPiece(Offset(s / 2f, s / 2f), s * 1.05f, side == 0)
    }
}
