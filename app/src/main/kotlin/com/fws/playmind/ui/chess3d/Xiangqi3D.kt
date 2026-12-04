package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.fws.playmind.ui.XQ_ASPECT
import com.fws.playmind.ui.drawXiangqiBoard
import com.fws.playmind.ui.drawXiangqiGlyph
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Bàn cờ tướng 3D. [board] theo XiangqiGame (ô = hàng * 9 + cột, hàng 0 phía Đỏ; dương = Đỏ, giá trị tuyệt đối = loại 1..7).
 */
class Xiangqi3DState(
    val board: IntArray = IntArray(90),
    val flip: Boolean = false,
    val selected: Int = -1,
    val targets: IntArray = IntArray(0),
    val captures: IntArray = IntArray(0),
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val checkSq: Int = -1,
    val moveSeq: Int = 0,
)

internal class XiangqiLogic : ToyLogic() {
    @Volatile var state = Xiangqi3DState()
        set(v) {
            val old = field; field = v
            if (fresh) { fresh = false; return }
            if (v.moveSeq != old.moveSeq && v.lastTo >= 0 && v.board[v.lastTo] != 0) startAnim()
        }

    override val span get() = 2 * ToyModels.X_TOP_HZ * 0.92f
    override val baseYaw get() = if (state.flip) 180f else 0f

    override fun pickAt(px: Float, py: Float): Tap3D? {
        val r = ray(px, py) ?: return null
        val s = state
        var best = -1; var bestT = Float.MAX_VALUE
        for (sq in 0 until 90) {
            if (s.board[sq] == 0) continue
            val t = cylinderHit(r, sqX(sq), sqZ(sq), ToyModels.X_PIECE_R, 0f, ToyModels.X_PIECE_H + 0.02f)
            if (t < bestT) { bestT = t; best = sq }
        }
        val h = planeHit(r, 0f) ?: return null
        if (best < 0) {
            val f = (h[0] + 4f).roundToInt(); val rk = (4.5f - h[1]).roundToInt()
            if (f in 0..8 && rk in 0..9 && abs(h[0] + 4f - f) < 0.55f && abs(4.5f - h[1] - rk) < 0.55f) best = rk * 9 + f
        }
        return Tap3D(best, h[0], h[1])
    }

    companion object {
        fun sqX(sq: Int) = sq % 9 - 4f
        fun sqZ(sq: Int) = 4.5f - sq / 9
    }
}

/**
 * Bàn cờ tướng 3D vẽ bằng Filament theo ảnh bộ cờ gỗ thật: bàn trà gỗ hồng có chân, mặt bàn là chính hình bàn 2D
 * (vẽ ra ảnh bằng [drawXiangqiBoard]), quân gỗ dẻ dày mang chữ khắc lấy từ bản đồ chữ vẽ bằng [drawXiangqiGlyph].
 * Lưới quân: chỉ số k = loại - 1 (Đỏ) hoặc 7 + loại - 1 (Đen).
 */
@SuppressLint("ViewConstructor")
internal class XiangqiBoardView3D(ctx: Context, private val lg: XiangqiLogic) : FilamentSceneView(ctx, lg) {
    override val litMaterialName get() = MATERIAL

    override fun prepareMaterial(engine: Engine, mi: MaterialInstance, textures: MutableList<Texture>) {
        val density = Density(1f)
        val tm = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
        // mặt bàn: hình bàn 2D không khung
        val bw = 1536; val bh = (bw / XQ_ASPECT).roundToInt()
        val board = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(android.graphics.Canvas(board)), Size(bw.toFloat(), bh.toFloat())) {
            drawXiangqiBoard(tm, flip = false, framed = false)
        }
        // bản đồ chữ 4 x 4 ô (dùng kênh alpha): ô k có tâm giữa ô, bán kính quân = nửa ô
        val cell = 256
        val atlas = Bitmap.createBitmap(cell * 4, cell * 4, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(android.graphics.Canvas(atlas)), Size(cell * 4f, cell * 4f)) {
            for (k in 0 until 14) {
                val c = Offset((k % 4 + 0.5f) * cell, (k / 4 + 0.5f) * cell)
                drawXiangqiGlyph(c, cell / 2f, k < 7, k % 7 + 1, tm, ink = Color.White, plain = true)
            }
        }
        val bt = bitmapTexture(engine, board, srgb = true); textures += bt
        val gt = bitmapTexture(engine, atlas, srgb = false); textures += gt
        board.recycle(); atlas.recycle()
        val smp = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE)
        smp.anisotropy = 4f
        mi.setParameter("boardTex", bt, smp)
        mi.setParameter("glyphTex", gt, smp)
    }

    override fun buildMeshes(): SceneMeshes {
        val T = ToyModels
        val red = T.srgb(0xB8141F); val black = T.srgb(0x17110C)
        val dyn = List(14) { k -> MeshSrc(T.xiangqiPiece(k, if (k < 7) red else black), PIECE) }
        return SceneMeshes(listOf(MeshSrc(T.xiangqiTable()), MeshSrc(T.xiangqiFloor(), cast = false)), dyn)
    }

    override fun fill(f: Frame) {
        val s = lg.state
        val a = lg.anim(); val raw = lg.rawAnim()
        val rot = if (s.flip) 180f else 0f      // chữ quay về phía người xem
        fun ov(sq: Int, half: Float, shape: Float, red: Float, g: Float, b: Float, al: Float, y: Float = 0.004f) =
            f.overlay(at(XiangqiLogic.sqX(sq), y, XiangqiLogic.sqZ(sq), 0f, half, 1f, half), shape, red, g, b, al)
        if (s.lastFrom >= 0) ov(s.lastFrom, 0.5f, 2f, 1f, 0.80f, 0.30f, 0.80f)
        if (s.lastTo >= 0) ov(s.lastTo, 0.62f, 3f, 1f, 0.85f, 0.40f, 0.55f)
        if (s.checkSq >= 0) ov(s.checkSq, 0.80f, 3f, 0.95f, 0.04f, 0.02f, 0.90f)
        for (t in s.targets) ov(t, 0.5f, 1f, 1f, 0.70f, 0.12f, 0.95f)
        for (sq in 0 until 90) {
            val v = s.board[sq]; if (v == 0) continue
            val k = (if (v > 0) 0 else 7) + abs(v) - 1
            var x = XiangqiLogic.sqX(sq); var z = XiangqiLogic.sqZ(sq); var y = 0f
            if (sq == s.lastTo && s.lastFrom >= 0 && raw < 1f) {
                val fx = XiangqiLogic.sqX(s.lastFrom); val fz = XiangqiLogic.sqZ(s.lastFrom)
                val d = hypot(x - fx, z - fz)
                x = fx + (x - fx) * a; z = fz + (z - fz) * a
                y = (0.25f + 0.06f * d) * 4f * raw * (1f - raw)
            }
            f.place(k, at(x, y, z, rot))
        }
        // vòng chọn / vòng ăn quân nằm trên mặt quân
        val topY = ToyModels.X_PIECE_H + 0.006f
        if (s.selected >= 0) ov(s.selected, 0.56f, 2f, 1f, 0.78f, 0.22f, 1f, topY)
        for (t in s.captures) ov(t, 0.56f, 2f, 0.92f, 0.10f, 0.06f, 1f, topY)
    }

    companion object {
        const val PIECE = 100f
        const val MATERIAL = "xiangqi"
    }
}

/** Máy có chạy được bàn cờ tướng 3D (chỉ có bản Filament). */
fun xiangqi3dSupported(ctx: Context): Boolean = FilamentSceneView.supported(ctx, XiangqiBoardView3D.MATERIAL)

/** Bàn cờ tướng 3D. [onTap] nhận ô (0..89); null = chỉ xem. [fallback] khi máy không vẽ được. */
@Composable
fun Xiangqi3DBoard(
    state: Xiangqi3DState, onTap: ((Int) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false,
    fallback: @Composable () -> Unit = {},
) = Toy3DHost({ XiangqiBoardView3D(it, XiangqiLogic()) }, modifier, autoRotate, onTap?.let { cb -> { t: Tap3D -> if (t.sq >= 0) cb(t.sq) } }, { v ->
    (v.logic as XiangqiLogic).state = state
}, fallback, { xiangqi3dSupported(it) })
