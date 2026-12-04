package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import kotlin.math.abs

/** Phần logic bàn cờ vua cho bộ vẽ Filament (mở tiến độ hiệu ứng và vị trí quân). */
internal class FilamentLogic : Board3DLogic() {
    fun progress() = animProgress()
    fun position(sq: Int, anim: Float) = piecePos(sq, anim)
}

/**
 * Bàn cờ vua 3D vẽ bằng Filament: hộp sơn mài đen viền vàng, ô trắng ngọc / đen bóng, quân bạc xước và đen bóng
 * có chuông vàng (xem [Models]). Lưới quân theo chỉ số loại * 2 + (trắng 0 / đen 1) - 1.
 */
@SuppressLint("ViewConstructor")
internal class FilamentBoardView(ctx: Context, private val sc: FilamentLogic) : FilamentSceneView(ctx, sc) {

    override fun buildMeshes() = SceneMeshes(
        statics = listOf(MeshSrc(Models.board(withFloor = false)), MeshSrc(Models.floor(), cast = false)),
        dynamic = List(13) { i -> if (i == 0) null else MeshSrc(Models.piece((i + 1) / 2, i % 2 == 1), PIECE) },
    )

    override fun fill(f: Frame) {
        val s = sc.state
        val anim = sc.progress()
        for (sq in 0 until 64) {
            val v = s.board[sq]; if (v == 0) continue
            val t = abs(v); val white = v > 0
            val p = sc.position(sq, anim)
            // ngựa nhìn nghiêng về phía người chơi: trắng quay mõm sang trái, đen sang phải
            f.place(t * 2 + (if (white) 0 else 1) - 1, at(p[0], p[1] + Board3DLogic.TOP, p[2], if (t == 2 && white) 180f else 0f))
        }
        // lớp phủ ô: nước vừa đi, ô chọn, chiếu tướng, ô đích
        fun overlay(sq: Int, half: Float, shape: Float, red: Float, g: Float, b: Float, a: Float) {
            val x = (sq and 7) - 3.5f; val z = 3.5f - (sq shr 3)
            f.overlay(at(x, Board3DLogic.TOP + 0.004f, z, 0f, half, 1f, half), shape, red, g, b, a)
        }
        if (s.lastFrom >= 0) overlay(s.lastFrom, 0.5f, 0f, 0.95f, 0.62f, 0.12f, 0.28f)
        if (s.lastTo >= 0) overlay(s.lastTo, 0.5f, 0f, 0.95f, 0.62f, 0.12f, 0.36f)
        if (s.selected >= 0) { overlay(s.selected, 0.5f, 0f, 1f, 0.70f, 0.16f, 0.50f); overlay(s.selected, 0.5f, 4f, 1f, 0.82f, 0.30f, 0.95f) }
        if (s.checkSq >= 0) overlay(s.checkSq, 0.72f, 3f, 0.95f, 0.04f, 0.02f, 0.85f)
        for (t in s.targets) overlay(t, 0.5f, 1f, 1f, 0.66f, 0.10f, 0.95f)
        for (t in s.captures) overlay(t, 0.5f, 2f, 1f, 0.66f, 0.10f, 0.95f)
    }

    companion object {
        /** Cộng vào mã vật liệu của quân cờ (shader làm tối dần sát chân). */
        const val PIECE = 100f
    }
}
