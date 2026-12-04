package com.fws.playmind.ui.chess3d

import android.opengl.Matrix
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Trạng thái bàn cờ để vẽ (tạo trên luồng giao diện, đọc trên luồng vẽ). */
class Chess3DState(
    val board: IntArray,
    val flip: Boolean,
    val selected: Int = -1,
    val targets: IntArray = IntArray(0),
    val captures: IntArray = IntArray(0),
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val checkSq: Int = -1,
    /** Tăng mỗi khi có nước đi mới (để chạy hiệu ứng quân di chuyển từ lastFrom tới lastTo). */
    val moveSeq: Int = 0,
)

/**
 * Phần chung của hai bộ vẽ bàn 3D (Filament và OpenGL ES 2.0 dự phòng): trạng thái, góc nhìn, hiệu ứng nước đi,
 * máy quay và chọn ô bằng tia chạm. Hai bộ vẽ dùng cùng máy quay nên chạm chọn ô giống hệt nhau.
 */
abstract class Board3DLogic {
    @Volatile var state: Chess3DState = Chess3DState(IntArray(64), false)
        set(v) {
            val old = field; field = v
            if (v.moveSeq != old.moveSeq && v.lastFrom >= 0 && v.lastTo >= 0 && v.board[v.lastTo] != 0) {
                animTo = v.lastTo; animFrom = v.lastFrom; animStart = SystemClock.uptimeMillis()
            }
        }

    /** Góc xoay ngang (độ) và góc nhìn xuống (độ), người dùng kéo để đổi. */
    @Volatile var yaw = 0f
    @Volatile var pitch = DEFAULT_PITCH
    /** Chế độ xem trước: bàn tự quay chậm. */
    @Volatile var autoRotate = false

    @Volatile protected var animFrom = -1
    @Volatile protected var animTo = -1
    @Volatile protected var animStart = 0L

    protected val proj = FloatArray(16)
    protected val view = FloatArray(16)
    protected val vp = FloatArray(16)
    protected val eye = FloatArray(3)
    /** Góc nhìn dọc (độ) và tỉ lệ khung của lần dựng máy quay gần nhất. */
    protected var fovY = 40f; protected var aspect = 1f
    @Volatile private var invVpUi: FloatArray? = null
    protected var width = 1; protected var height = 1
    private val startTime = SystemClock.uptimeMillis()

    fun resize(w: Int, h: Int) { width = max(1, w); height = max(1, h) }

    /** Còn cần vẽ tiếp (hiệu ứng đang chạy / tự quay). */
    fun animating(): Boolean = autoRotate || (animTo >= 0 && SystemClock.uptimeMillis() - animStart < ANIM_MS + 40)

    /** Tính ma trận chiếu / nhìn cho khung hiện tại (gọi trên luồng vẽ). */
    protected fun setupCamera() {
        aspect = width.toFloat() / height
        fovY = if (aspect < 0.8f) 44f else 36f
        Matrix.perspectiveM(proj, 0, fovY, aspect, NEAR, FAR)
        var y = yaw
        if (autoRotate) y += ((SystemClock.uptimeMillis() - startTime) / 1000f * 9f) % 360f
        val base = if (state.flip) 180f else 0f
        val yr = Math.toRadians((base + y).toDouble()); val pr = Math.toRadians((if (autoRotate) 30f else pitch).toDouble())
        // khoảng cách để bàn (rộng ~9.1) vừa khung theo chiều hẹp hơn
        val fit = if (aspect < 1f) 1f / aspect else 1f
        var dist = (14.6f * min(fit, 1.6f)).coerceAtLeast(13.6f)
        if (autoRotate) dist = 14.5f
        eye[0] = (dist * cos(pr) * sin(yr)).toFloat()
        eye[1] = (dist * sin(pr)).toFloat()
        eye[2] = (dist * cos(pr) * cos(yr)).toFloat()
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], 0f, TARGET_Y, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        val inv = FloatArray(16)
        if (Matrix.invertM(inv, 0, vp, 0)) invVpUi = inv
    }

    /** 0..1 tiến độ hiệu ứng nước đi; 1 = xong. */
    protected fun animProgress(): Float {
        if (animTo < 0) return 1f
        val t = (SystemClock.uptimeMillis() - animStart).toFloat() / ANIM_MS
        return t.coerceIn(0f, 1f)
    }

    /** Vị trí (x, nâng, z) của quân ở ô [sq], tính cả hiệu ứng trượt / nhảy. */
    protected fun piecePos(sq: Int, anim: Float): FloatArray {
        val x = (sq and 7) - 3.5f; val z = 3.5f - (sq shr 3)
        if (sq != animTo || anim >= 1f) return floatArrayOf(x, 0f, z)
        val fx = (animFrom and 7) - 3.5f; val fz = 3.5f - (animFrom shr 3)
        val e = anim * anim * (3 - 2 * anim)
        val dist = sqrt((x - fx) * (x - fx) + (z - fz) * (z - fz))
        val knight = abs(state.board[sq]) == 2
        val lift = (if (knight) 1.0f else 0.15f + dist * 0.05f) * 4f * anim * (1f - anim)
        return floatArrayOf(fx + (x - fx) * e, lift, fz + (z - fz) * e)
    }

    /**
     * Ô cờ dưới điểm chạm (x, y theo pixel của view). Ưu tiên quân cờ bị tia chạm trúng (coi quân là trụ đứng),
     * nếu không thì lấy giao điểm với mặt bàn. -1 nếu ngoài bàn.
     */
    fun pick(px: Float, py: Float, board: IntArray): Int {
        val inv = invVpUi ?: return -1
        val nx = 2f * px / width - 1f; val ny = 1f - 2f * py / height
        val near = unproject(inv, nx, ny, -1f); val far = unproject(inv, nx, ny, 1f)
        val d = floatArrayOf(far[0] - near[0], far[1] - near[1], far[2] - near[2])
        val o = near
        var best = -1; var bestT = Float.MAX_VALUE
        for (sq in 0 until 64) {
            val v = board[sq]; if (v == 0) continue
            val cx = (sq and 7) - 3.5f; val cz = 3.5f - (sq shr 3)
            val h = Models.HEIGHT[abs(v)] + TOP; val r = 0.36f
            val ox = o[0] - cx; val oz = o[2] - cz
            val a = d[0] * d[0] + d[2] * d[2]; val bq = 2 * (ox * d[0] + oz * d[2]); val c = ox * ox + oz * oz - r * r
            val disc = bq * bq - 4 * a * c
            if (a < 1e-9f || disc < 0) continue
            val t = (-bq - sqrt(disc)) / (2 * a)
            val y = o[1] + d[1] * t
            if (t > 0 && y in 0f..h && t < bestT) { bestT = t; best = sq }
        }
        if (best >= 0) return best
        if (abs(d[1]) < 1e-6f) return -1
        val t = (TOP - o[1]) / d[1]
        val x = o[0] + d[0] * t; val z = o[2] + d[2] * t
        val f = kotlin.math.floor(x + 4f).toInt(); val r = kotlin.math.floor(4f - z).toInt()
        return if (f in 0..7 && r in 0..7) r * 8 + f else -1
    }

    private fun unproject(inv: FloatArray, x: Float, y: Float, z: Float): FloatArray {
        val v = floatArrayOf(x, y, z, 1f); val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, inv, 0, v, 0)
        return floatArrayOf(out[0] / out[3], out[1] / out[3], out[2] / out[3])
    }

    companion object {
        const val DEFAULT_PITCH = 52f
        const val MIN_PITCH = 28f
        const val MAX_PITCH = 82f
        const val MAX_YAW = 50f
        const val ANIM_MS = 320L
        /** Mặt trên của ô cờ (quân đứng ở độ cao này). */
        const val TOP = 0.027f
        const val NEAR = 1f
        const val FAR = 90f
        /** Điểm máy quay nhìn vào (giữa bàn, hơi cao để thấy cả quân cao). */
        const val TARGET_Y = -0.2f
    }
}
