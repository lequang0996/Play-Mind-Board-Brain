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

/** Kết quả một lần chạm: [sq] = ô / quân bị chạm (-1 nếu không có), (x, z) = điểm chạm trên mặt phẳng bàn (đơn vị ô). */
class Tap3D(val sq: Int, val x: Float, val z: Float)

/**
 * Máy quay chung của các bàn 3D: góc xoay ngang / nhìn xuống do người dùng kéo, tự quay khi xem trước,
 * khoảng cách tự lùi theo bề rộng bàn [span] để bàn vừa khung, và tia chạm (bỏ chiếu ngược) để chọn ô.
 */
abstract class Camera3D {
    /** Góc xoay ngang (độ) và góc nhìn xuống (độ), người dùng kéo để đổi. */
    @Volatile var yaw = 0f
    @Volatile var pitch = Board3DLogic.DEFAULT_PITCH
    /** Chế độ xem trước: bàn tự quay chậm. */
    @Volatile var autoRotate = false

    protected val proj = FloatArray(16)
    protected val view = FloatArray(16)
    protected val vp = FloatArray(16)
    protected val eye = FloatArray(3)
    /** Góc nhìn dọc (độ) và tỉ lệ khung của lần dựng máy quay gần nhất. */
    protected var fovY = 40f; protected var aspect = 1f
    @Volatile private var invVpUi: FloatArray? = null
    protected var width = 1; protected var height = 1
    private val startTime = SystemClock.uptimeMillis()

    /** Bề rộng bàn (kể cả khung) để tính khoảng cách máy quay; bàn cờ vua là 9.1. */
    open val span: Float get() = 9.1f
    /** Điểm máy quay nhìn vào (độ cao). */
    open val targetY: Float get() = Board3DLogic.TARGET_Y
    /** Góc xoay ngang gốc (độ), ví dụ 180 khi lật bàn cho bên kia. */
    open val baseYaw: Float get() = 0f

    fun resize(w: Int, h: Int) { width = max(1, w); height = max(1, h) }

    /** Còn cần vẽ tiếp (hiệu ứng đang chạy / tự quay). */
    abstract fun animating(): Boolean

    /** Ô / quân dưới điểm chạm (x, y theo pixel của view), null nếu không chạm vào bàn. */
    abstract fun pickAt(px: Float, py: Float): Tap3D?

    fun eyeX() = eye[0]; fun eyeY() = eye[1]; fun eyeZ() = eye[2]
    fun fov() = fovY; fun aspectRatio() = aspect

    /** Tính ma trận chiếu / nhìn cho khung hiện tại (gọi trên luồng vẽ). */
    fun setupCamera() {
        aspect = width.toFloat() / height
        fovY = if (aspect < 0.8f) 44f else 36f
        Matrix.perspectiveM(proj, 0, fovY, aspect, Board3DLogic.NEAR, Board3DLogic.FAR)
        var y = yaw
        if (autoRotate) y += ((SystemClock.uptimeMillis() - startTime) / 1000f * 9f) % 360f
        val yr = Math.toRadians((baseYaw + y).toDouble()); val pr = Math.toRadians((if (autoRotate) 30f else pitch).toDouble())
        // khoảng cách để bàn vừa khung theo chiều hẹp hơn
        val fit = if (aspect < 1f) 1f / aspect else 1f
        val k = span / 9.1f
        var dist = (14.6f * min(fit, 1.6f)).coerceAtLeast(13.6f) * k
        if (autoRotate) dist = 14.5f * k
        eye[0] = (dist * cos(pr) * sin(yr)).toFloat()
        eye[1] = (dist * sin(pr)).toFloat()
        eye[2] = (dist * cos(pr) * cos(yr)).toFloat()
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], 0f, targetY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        val inv = FloatArray(16)
        if (Matrix.invertM(inv, 0, vp, 0)) invVpUi = inv
    }

    /** Tia chạm: (ox, oy, oz, dx, dy, dz) trong hệ thế giới, null nếu chưa vẽ khung nào. */
    protected fun ray(px: Float, py: Float): FloatArray? {
        val inv = invVpUi ?: return null
        val nx = 2f * px / width - 1f; val ny = 1f - 2f * py / height
        val near = unproject(inv, nx, ny, -1f); val far = unproject(inv, nx, ny, 1f)
        return floatArrayOf(near[0], near[1], near[2], far[0] - near[0], far[1] - near[1], far[2] - near[2])
    }

    /** Giao của tia với mặt phẳng ngang y = [y]: (x, z), null nếu song song. */
    protected fun planeHit(r: FloatArray, y: Float): FloatArray? {
        if (abs(r[4]) < 1e-6f) return null
        val t = (y - r[1]) / r[4]
        return floatArrayOf(r[0] + r[3] * t, r[2] + r[5] * t)
    }

    /**
     * Khoảng cách dọc tia tới trụ đứng tâm (cx, cz), bán kính [rad], từ y = 0 tới [h] (quân cờ coi như trụ);
     * Float.MAX_VALUE nếu trượt.
     */
    protected fun cylinderHit(r: FloatArray, cx: Float, cz: Float, rad: Float, y0: Float, h: Float): Float {
        val ox = r[0] - cx; val oz = r[2] - cz
        val a = r[3] * r[3] + r[5] * r[5]; val bq = 2 * (ox * r[3] + oz * r[5]); val c = ox * ox + oz * oz - rad * rad
        val disc = bq * bq - 4 * a * c
        if (a < 1e-9f || disc < 0) return Float.MAX_VALUE
        val t = (-bq - sqrt(disc)) / (2 * a)
        val y = r[1] + r[4] * t
        return if (t > 0 && y in y0..h) t else Float.MAX_VALUE
    }

    private fun unproject(inv: FloatArray, x: Float, y: Float, z: Float): FloatArray {
        val v = floatArrayOf(x, y, z, 1f); val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, inv, 0, v, 0)
        return floatArrayOf(out[0] / out[3], out[1] / out[3], out[2] / out[3])
    }
}

/**
 * Phần chung của hai bộ vẽ bàn cờ vua 3D (Filament và OpenGL ES 2.0 dự phòng): trạng thái, hiệu ứng nước đi
 * và chọn ô bằng tia chạm. Hai bộ vẽ dùng cùng máy quay nên chạm chọn ô giống hệt nhau.
 */
abstract class Board3DLogic : Camera3D() {
    @Volatile var state: Chess3DState = Chess3DState(IntArray(64), false)
        set(v) {
            val old = field; field = v
            if (v.moveSeq != old.moveSeq && v.lastFrom >= 0 && v.lastTo >= 0 && v.board[v.lastTo] != 0) {
                animTo = v.lastTo; animFrom = v.lastFrom; animStart = SystemClock.uptimeMillis()
            }
        }

    @Volatile protected var animFrom = -1
    @Volatile protected var animTo = -1
    @Volatile protected var animStart = 0L

    override val baseYaw: Float get() = if (state.flip) 180f else 0f

    override fun animating(): Boolean = autoRotate || (animTo >= 0 && SystemClock.uptimeMillis() - animStart < ANIM_MS + 40)

    override fun pickAt(px: Float, py: Float): Tap3D? {
        val sq = pick(px, py, state.board)
        return if (sq >= 0) Tap3D(sq, 0f, 0f) else null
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
        val r = ray(px, py) ?: return -1
        var best = -1; var bestT = Float.MAX_VALUE
        for (sq in 0 until 64) {
            val v = board[sq]; if (v == 0) continue
            val cx = (sq and 7) - 3.5f; val cz = 3.5f - (sq shr 3)
            val t = cylinderHit(r, cx, cz, 0.36f, 0f, Models.HEIGHT[abs(v)] + TOP)
            if (t < bestT) { bestT = t; best = sq }
        }
        if (best >= 0) return best
        val h = planeHit(r, TOP) ?: return -1
        val f = kotlin.math.floor(h[0] + 4f).toInt(); val rk = kotlin.math.floor(4f - h[1]).toInt()
        return if (f in 0..7 && rk in 0..7) rk * 8 + f else -1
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

/** Ghi lỗi bàn 3D. Bản release xoá mọi Log.v/d/i/w/e (proguard), nên dùng Log.println để lỗi vẫn hiện trong logcat. */
internal fun log3dError(msg: String, t: Throwable) {
    android.util.Log.println(android.util.Log.ERROR, "PlayMind3D", msg + ": " + android.util.Log.getStackTraceString(t))
}
