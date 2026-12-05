package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Trạng thái bàn Mã đi tuần 3D: [order] = thứ tự đi tới của mỗi ô (0 = chưa đi; ô = hàng * 8 + cột, hàng 0 ở xa người xem),
 * [knight] = ô mã đang đứng, [targets] = ô đi tới được, [hint] = ô gợi ý (-1 nếu không), [moveSeq] tăng mỗi nước đi.
 */
class Knight3DState(
    val order: IntArray,
    val knight: Int,
    val targets: IntArray = IntArray(0),
    val hint: Int = -1,
    val moveSeq: Int = 0,
)

/** Logic bàn Mã đi tuần: dùng máy quay, tia chạm và hiệu ứng nhảy của bàn cờ vua (ô cờ vua = 63 - ô của game: hàng 0 ở xa). */
internal class KnightLogic : Board3DLogic() {
    @Volatile var tour: Knight3DState = Knight3DState(IntArray(64), -1)
        set(v) {
            val old = field; field = v
            val b = IntArray(64); if (v.knight >= 0) b[toChess(v.knight)] = -2
            // chỉ chạy hiệu ứng nhảy khi vừa đi thêm một nước (không chạy khi lùi nước / mở lại bài đã lưu)
            val forward = old.knight >= 0 && v.moveSeq == old.moveSeq + 1
            val prev = if (forward && v.order[v.knight] > 1) v.order.indexOfFirst { it == v.order[v.knight] - 1 } else -1
            state = Chess3DState(b, false, lastFrom = if (prev >= 0) toChess(prev) else -1, lastTo = if (v.knight >= 0) toChess(v.knight) else -1, moveSeq = v.moveSeq)
        }
    fun progress() = animProgress()
    fun position(sq: Int, anim: Float) = piecePos(sq, anim)

    override fun pickAt(px: Float, py: Float): Tap3D? {
        val sq = pick(px, py, state.board)
        return if (sq >= 0) Tap3D(toChess(sq), 0f, 0f) else null   // toChess tự nghịch đảo
    }

    companion object {
        /** Ô của game (hàng 0 ở trên / xa) <-> ô cờ vua (hàng 0 ở gần người chơi trắng). */
        fun toChess(sq: Int) = (7 - sq / 8) * 8 + sq % 8
    }
}

/**
 * Bàn Mã đi tuần 3D Filament: hộp sơn mài đen viền vàng, lòng bàn là 64 khối kính trong suốt (vật liệu knightglass) trên nền
 * trắng; ô mã đã đi thành kính đỏ phát sáng từ trong kèm số thứ tự, ô mã đứng sáng rực nhất; quân mã đen của cờ vua 3D.
 * Trạng thái ô đưa lên GPU qua ảnh 8 x 8 ([stateTex]), số 1..64 lấy từ bản đồ chữ vẽ một lần.
 */
@SuppressLint("ViewConstructor")
internal class KnightBoardView3D(ctx: Context, private val sc: KnightLogic) : FilamentSceneView(ctx, sc) {
    override val altMaterialName get() = MATERIAL
    override val bloomStrength get() = 0.14f

    private var engine: Engine? = null
    private var stateTex: Texture? = null
    private var shown: Knight3DState? = null

    override fun prepareAlt(engine: Engine, mi: MaterialInstance, textures: MutableList<Texture>) {
        this.engine = engine; shown = null
        // bản đồ số 1..64: 8 x 8 ô, chữ trắng đậm (dùng kênh alpha)
        val cell = 128
        val atlas = Bitmap.createBitmap(cell * 8, cell * 8, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(atlas)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = cell * 0.42f
        }
        val fm = paint.fontMetrics
        for (n in 1..64) {
            val cx = ((n - 1) % 8 + 0.5f) * cell; val cy = ((n - 1) / 8 + 0.5f) * cell - (fm.ascent + fm.descent) / 2
            cv.drawText(n.toString(), cx, cy, paint)
        }
        val gt = bitmapTexture(engine, atlas, srgb = false); textures += gt
        atlas.recycle()
        val st = Texture.Builder().width(8).height(8).levels(1).sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.RGBA8).build(engine)
        textures += st; stateTex = st
        upload(sc.tour)
        val smp = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE)
        smp.anisotropy = 4f
        mi.setParameter("glyphTex", gt, smp)
        mi.setParameter("stateTex", st, TextureSampler(TextureSampler.MinFilter.NEAREST, TextureSampler.MagFilter.NEAREST, TextureSampler.WrapMode.CLAMP_TO_EDGE))
        mi.setParameter("pulse", 0.6f)
    }

    /** Đưa trạng thái ô lên ảnh 8 x 8 (R = thứ tự đi tới, G = ô mã đứng). */
    private fun upload(t: Knight3DState) {
        val e = engine ?: return; val tex = stateTex ?: return
        val buf = ByteBuffer.allocateDirect(64 * 4).order(ByteOrder.nativeOrder())
        for (sq in 0 until 64) {
            buf.put(t.order[sq].coerceIn(0, 255).toByte()); buf.put((if (sq == t.knight) 255 else 0).toByte())
            buf.put(0.toByte()); buf.put(255.toByte())
        }
        buf.flip()
        tex.setImage(e, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
        shown = t
    }

    override fun buildMeshes() = SceneMeshes(
        statics = listOf(
            MeshSrc(Models.board(withFloor = false, tiles = false)), MeshSrc(Models.floor(), cast = false),
            MeshSrc(Models.glassTiles(), cast = false, alt = true),
        ),
        dynamic = listOf(MeshSrc(Models.piece(2, false), FilamentBoardView.PIECE)),
    )

    override fun fill(f: Frame) {
        val t = sc.tour
        if (t !== shown) upload(t)
        fun overlay(sq: Int, half: Float, shape: Float, red: Float, g: Float, b: Float, a: Float) {
            val c = KnightLogic.toChess(sq)
            val x = (c and 7) - 3.5f; val z = 3.5f - (c shr 3)
            f.overlay(at(x, Board3DLogic.TOP + 0.004f, z, 0f, half, 1f, half), shape, red, g, b, a)
        }
        for (sq in t.targets) { overlay(sq, 0.5f, 3f, 0.25f, 0.62f, 1f, 0.55f); overlay(sq, 0.5f, 1f, 0.20f, 0.55f, 0.98f, 0.95f) }
        if (t.hint >= 0) { overlay(t.hint, 0.5f, 0f, 0.15f, 0.75f, 0.35f, 0.45f); overlay(t.hint, 0.5f, 4f, 0.10f, 0.70f, 0.30f, 0.95f) }
        if (t.knight >= 0) {
            val p = sc.position(KnightLogic.toChess(t.knight), sc.progress())
            f.place(0, at(p[0], p[1] + Board3DLogic.TOP, p[2], 0f))
        }
    }

    companion object {
        const val MATERIAL = "knightglass"
    }
}

fun knight3dSupported(ctx: Context): Boolean = FilamentSceneView.supported(ctx, KnightBoardView3D.MATERIAL)

/** Bàn Mã đi tuần 3D. [onTap] nhận ô (0..63, hàng 0 ở xa); null = chỉ xem. [fallback] khi máy không vẽ được. */
@Composable
fun Knight3DBoard(
    state: Knight3DState, onTap: ((Int) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false,
    fallback: @Composable () -> Unit = {},
) = Toy3DHost({ KnightBoardView3D(it, KnightLogic()) }, modifier, autoRotate, onTap?.let { cb -> { t: Tap3D -> if (t.sq >= 0) cb(t.sq) } }, { v ->
    (v.logic as KnightLogic).tour = state
}, fallback, { knight3dSupported(it) })
