package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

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

/** Bàn Mã đi tuần 3D Filament: hộp sơn mài đen viền vàng, mọi ô trắng ngọc, ô đã đi phủ đỏ, quân mã đen của cờ vua 3D. */
@SuppressLint("ViewConstructor")
internal class KnightBoardView3D(ctx: Context, private val sc: KnightLogic) : FilamentSceneView(ctx, sc) {
    override fun buildMeshes() = SceneMeshes(
        statics = listOf(MeshSrc(Models.board(withFloor = false, allLight = true)), MeshSrc(Models.floor(), cast = false)),
        dynamic = listOf(MeshSrc(Models.piece(2, false), FilamentBoardView.PIECE)),
    )

    override fun fill(f: Frame) {
        val t = sc.tour
        fun overlay(sq: Int, half: Float, shape: Float, red: Float, g: Float, b: Float, a: Float) {
            val c = KnightLogic.toChess(sq)
            val x = (c and 7) - 3.5f; val z = 3.5f - (c shr 3)
            f.overlay(at(x, Board3DLogic.TOP + 0.004f, z, 0f, half, 1f, half), shape, red, g, b, a)
        }
        for (sq in 0 until 64) if (t.order[sq] > 0) overlay(sq, 0.494f, 0f, 0.80f, 0.07f, 0.07f, 0.92f)
        for (sq in t.targets) overlay(sq, 0.5f, 1f, 0.20f, 0.55f, 0.95f, 0.85f)
        if (t.hint >= 0) { overlay(t.hint, 0.5f, 0f, 0.15f, 0.75f, 0.35f, 0.55f); overlay(t.hint, 0.5f, 4f, 0.10f, 0.60f, 0.25f, 0.95f) }
        if (t.knight >= 0) {
            val p = sc.position(KnightLogic.toChess(t.knight), sc.progress())
            f.place(0, at(p[0], p[1] + Board3DLogic.TOP, p[2], 0f))
        }
    }
}

fun knight3dSupported(ctx: Context): Boolean = FilamentSceneView.supported(ctx)

/** Bàn Mã đi tuần 3D. [onTap] nhận ô (0..63, hàng 0 ở xa); null = chỉ xem. [fallback] khi máy không vẽ được. */
@Composable
fun Knight3DBoard(
    state: Knight3DState, onTap: ((Int) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false,
    fallback: @Composable () -> Unit = {},
) = Toy3DHost({ KnightBoardView3D(it, KnightLogic()) }, modifier, autoRotate, onTap?.let { cb -> { t: Tap3D -> if (t.sq >= 0) cb(t.sq) } }, { v ->
    (v.logic as KnightLogic).tour = state
}, fallback, { knight3dSupported(it) })
