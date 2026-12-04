package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ═════════════════════════ Trạng thái (tạo trên luồng giao diện) ═════════════════════════

/**
 * Bàn Quoridor 3D. Tường: chỉ số 0..63 = ngang (r * 8 + c), 64..127 = dọc. [wallOwner] = ghế đã đặt từng tường (-1 nếu không rõ).
 * [preview] = tường đang xem trước (-1 nếu không có), [previewOk] = đặt được.
 */
class Quoridor3DState(
    val players: Int = 2,
    val pawns: IntArray = intArrayOf(76, 4),
    val walls: BooleanArray = BooleanArray(128),
    val wallOwner: IntArray = IntArray(128) { -1 },
    val wallsLeft: IntArray = intArrayOf(10, 10),
    val goalSides: IntArray = intArrayOf(0, 2),
    val moves: IntArray = IntArray(0),
    val lastPawn: Int = -1,
    val lastWall: Int = -1,
    val preview: Int = -1,
    val previewOk: Boolean = false,
    val flip: Boolean = false,
    val moveSeq: Int = 0,
)

/**
 * Bàn Wall Go 3D. [walls] = bit cạnh (0 trên, 1 phải, 2 dưới, 3 trái) của từng ô, [wallOwner] = ghế đặt (ô * 4 + cạnh),
 * [regions] = chủ lãnh thổ đã khép của từng ô (-1 nếu chưa), [lastMove] theo mã nước đi của WallGoGame.
 */
class WallGo3DState(
    val owners: IntArray = IntArray(49) { -1 },
    val walls: IntArray = IntArray(49),
    val wallOwner: IntArray = IntArray(196) { -1 },
    val regions: IntArray = IntArray(49) { -1 },
    val turn: Int = 0,
    val selFrom: Int = -1,
    val reach: IntArray = IntArray(0),
    val selTo: Int = -1,
    val sides: Int = 0,
    /** Ô vừa có quân tới (đặt hoặc đi), ô xuất phát (-1 nếu là nước đặt), tường mới (ô * 4 + cạnh, -1 nếu không). */
    val lastTo: Int = -1,
    val lastFrom: Int = -1,
    val lastWall: Int = -1,
    val moveSeq: Int = 0,
)

// ═════════════════════════ Logic máy quay + hiệu ứng ═════════════════════════

/** Hiệu ứng trượt quân / hạ tường dùng chung cho hai bàn. */
internal abstract class ToyLogic : Camera3D() {
    @Volatile protected var animStart = -10_000L
    /** Lần gán trạng thái đầu tiên (mở bàn) không chạy hiệu ứng. */
    protected var fresh = true
    override fun animating() = autoRotate || SystemClock.uptimeMillis() - animStart < ANIM + 40
    protected fun startAnim() { animStart = SystemClock.uptimeMillis() }
    /** 0..1 (đã làm mượt). */
    fun anim(): Float { val t = ((SystemClock.uptimeMillis() - animStart).toFloat() / ANIM).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
    fun rawAnim(): Float = ((SystemClock.uptimeMillis() - animStart).toFloat() / ANIM).coerceIn(0f, 1f)
    companion object { const val ANIM = 340L }
}

internal class QuoridorLogic : ToyLogic() {
    @Volatile var state = Quoridor3DState()
        set(v) {
            val old = field; field = v
            animSeat = -1
            if (fresh) { fresh = false; return }
            if (v.moveSeq != old.moveSeq && old.pawns.size == v.pawns.size) {
                for (p in v.pawns.indices) if (old.pawns[p] != v.pawns[p]) { animSeat = p; animFrom = old.pawns[p] }
                if (animSeat >= 0 || v.lastWall >= 0) startAnim()
            }
        }
    @Volatile var animSeat = -1
    @Volatile var animFrom = -1

    override val span get() = 2 * ToyModels.Q_HALF * 0.86f
    override val baseYaw get() = if (state.flip) 180f else 0f

    override fun pickAt(px: Float, py: Float): Tap3D? {
        val r = ray(px, py) ?: return null
        val s = state
        var best = -1; var bestT = Float.MAX_VALUE
        for (p in s.pawns) {
            if (p < 0) continue
            val t = cylinderHit(r, p % 9 - 4f, p / 9 - 4f, 0.32f, 0f, ToyModels.Q_TOP + ToyModels.Q_PAWN_H)
            if (t < bestT) { bestT = t; best = p }
        }
        val h = planeHit(r, ToyModels.Q_TOP) ?: return null
        if (best < 0) {
            val c = floor(h[0] + 4.5f).toInt(); val rr = floor(h[1] + 4.5f).toInt()
            if (c in 0..8 && rr in 0..8) best = rr * 9 + c
        }
        return Tap3D(best, h[0], h[1])
    }
}

internal class WallGoLogic : ToyLogic() {
    @Volatile var state = WallGo3DState()
        set(v) {
            val old = field; field = v
            if (fresh) { fresh = false; return }
            if (v.moveSeq != old.moveSeq && v.lastTo >= 0) startAnim()
        }

    override val span get() = 2 * ToyModels.W_RIM_OUT * 1.06f
    override val targetY get() = -0.1f

    override fun pickAt(px: Float, py: Float): Tap3D? {
        val r = ray(px, py) ?: return null
        val s = state
        var best = -1; var bestT = Float.MAX_VALUE
        for (c in 0 until 49) {
            if (s.owners[c] < 0) continue
            val t = cylinderHit(r, c % 7 - 3f, c / 7 - 3f, 0.24f, 0f, ToyModels.W_PAWN_H)
            if (t < bestT) { bestT = t; best = c }
        }
        if (best < 0) {
            val h0 = planeHit(r, 0f)
            if (h0 != null) {
                val c = floor(h0[0] + 3.5f).toInt(); val rr = floor(h0[1] + 3.5f).toInt()
                if (c in 0..6 && rr in 0..6) best = rr * 7 + c
            }
        }
        // hướng chọn cạnh tường: đo ở độ cao giữa tấm tường để chạm vào đỉnh tường gần vẫn đúng cạnh
        val h = planeHit(r, 0.15f) ?: return null
        return Tap3D(best, h[0], h[1])
    }
}

// ═════════════════════════ Bộ vẽ Filament ═════════════════════════

/** Màu tuyến tính của ghế (lớp phủ / bóng mờ). */
private fun seatRgb(seat: Int) = ToyModels.PLAYER[Math.floorMod(seat, 4)]

@SuppressLint("ViewConstructor")
internal class QuoridorBoardView3D(ctx: Context, private val lg: QuoridorLogic) : FilamentSceneView(ctx, lg) {
    override fun buildMeshes(): SceneMeshes {
        val T = ToyModels
        val dyn = ArrayList<MeshSrc?>()
        for (p in 0 until 4) dyn += MeshSrc(T.quoridorPawn(T.PLAYER[p]), PIECE)        // 0..3 quân
        dyn += MeshSrc(T.quoridorWall())                                               // 4 tường
        for (p in 0 until 4) dyn += MeshSrc(T.quoridorStrip(T.PLAYER[p]), cast = false) // 5..8 dải màu
        return SceneMeshes(listOf(MeshSrc(T.quoridorBoard()), MeshSrc(T.quoridorFloor(), cast = false)), dyn)
    }

    override fun fill(f: Frame) {
        val s = lg.state
        val top = ToyModels.Q_TOP
        val a = lg.anim(); val raw = lg.rawAnim()
        // ô đích của từng bên
        for (p in 0 until s.players) {
            val c = seatRgb(p)
            for (i in 0..8) {
                val sq = when (s.goalSides.getOrElse(p) { 0 }) { 0 -> i; 1 -> i * 9 + 8; 2 -> 72 + i; else -> i * 9 }
                f.overlay(at(sq % 9 - 4f, top + 0.003f, sq / 9 - 4f, 0f, 0.39f, 1f, 0.39f), 0f, c[0], c[1], c[2], 0.30f)
            }
        }
        if (s.lastPawn >= 0) f.overlay(at(s.lastPawn % 9 - 4f, top + 0.005f, s.lastPawn / 9 - 4f, 0f, 0.39f, 1f, 0.39f), 2f, 0.96f, 0.97f, 1f, 0.75f)
        for (d in s.moves) f.overlay(at(d % 9 - 4f, top + 0.006f, d / 9 - 4f, 0f, 0.39f, 1f, 0.39f), 1f, 0.97f, 0.98f, 1f, 0.95f)
        // quân (trượt + nảy nhẹ khi vừa đi)
        for (p in 0 until s.players) {
            val sq = s.pawns[p]; if (sq < 0) continue
            var x = sq % 9 - 4f; var z = sq / 9 - 4f; var y = top
            if (p == lg.animSeat && lg.animFrom >= 0 && raw < 1f) {
                val fx = lg.animFrom % 9 - 4f; val fz = lg.animFrom / 9 - 4f
                val d = hypot(x - fx, z - fz)
                x = fx + (x - fx) * a; z = fz + (z - fz) * a
                y += 0.6f * 4f * raw * (1f - raw) * (0.6f + 0.2f * d)
            }
            f.place(p, at(x, y, z))
        }
        // tường đã đặt (tường mới hạ từ trên xuống)
        for (i in 0 until 128) {
            if (!s.walls[i]) continue
            val drop = if (i == s.lastWall && raw < 1f) 1.2f * (1f - a) else 0f
            placeWall(f, i, drop, s.wallOwner[i])
        }
        // tường dự trữ dựng trong dải cạnh nhà của mỗi bên, xếp từ giữa ra
        val order = intArrayOf(4, 5, 3, 6, 2, 7, 1, 8, 0, 9)
        val lc = ToyModels.Q_LANE_C
        for (p in 0 until s.players) {
            val home = (s.goalSides.getOrElse(p) { 0 } + 2) % 4
            for (j in 0 until s.wallsLeft.getOrElse(p) { 0 }.coerceAtMost(10)) {
                val g = order[j] - 4.5f
                when (home) {
                    0 -> f.place(4, at(g, 0f, -lc, 90f)); 2 -> f.place(4, at(g, 0f, lc, 90f))
                    1 -> f.place(4, at(lc, 0f, g)); else -> f.place(4, at(-lc, 0f, g))
                }
            }
        }
        // tường xem trước
        if (s.preview >= 0) {
            val (x, z, rot) = wallPos(s.preview)
            if (s.previewOk) f.ghost(4, at(x, 0.002f, z, rot), 0.05f, 0.62f, 0.30f, 0.72f)
            else f.ghost(4, at(x, 0.002f, z, rot), 0.86f, 0.08f, 0.05f, 0.72f)
        }
    }

    private fun wallPos(i: Int): Triple<Float, Float, Float> {
        val h = i < 64; val k = i % 64; val r = k / 8; val c = k % 8
        // ngang: giữa hàng r và r+1, phủ cột c và c+1; dọc: giữa cột c và c+1, phủ hàng r và r+1
        return Triple(c - 3.5f, r - 3.5f, if (h) 0f else 90f)
    }

    private fun placeWall(f: Frame, i: Int, drop: Float, owner: Int) {
        val (x, z, rot) = wallPos(i)
        if (owner >= 0) f.place(5 + owner % 4, at(x, 0f, z, rot))
        f.place(4, at(x, drop, z, rot))
    }

    companion object { const val PIECE = 100f }
}

@SuppressLint("ViewConstructor")
internal class WallGoBoardView3D(ctx: Context, private val lg: WallGoLogic) : FilamentSceneView(ctx, lg) {
    override fun buildMeshes(): SceneMeshes {
        val T = ToyModels
        val dyn = ArrayList<MeshSrc?>()
        for (p in 0 until 4) dyn += MeshSrc(T.wallGoPawn(T.PLAYER[p]), PIECE)   // 0..3 quân
        for (p in 0 until 4) dyn += MeshSrc(T.wallGoWall(T.PLAYER[p]))         // 4..7 tường theo màu
        dyn += MeshSrc(T.wallGoWall(T.W_NEUTRAL))                               // 8 tường chưa rõ chủ
        return SceneMeshes(listOf(MeshSrc(T.wallGoBoard()), MeshSrc(T.wallGoFloor(), cast = false)), dyn)
    }

    private fun cx(c: Int) = c % 7 - 3f
    private fun cz(c: Int) = c / 7 - 3f

    override fun fill(f: Frame) {
        val s = lg.state
        val a = lg.anim(); val raw = lg.rawAnim()
        // lãnh thổ đã khép
        for (c in 0 until 49) {
            val o = s.regions[c]; if (o < 0) continue
            val col = seatRgb(o)
            f.overlay(at(cx(c), 0.003f, cz(c), 0f, 0.46f, 1f, 0.46f), 0f, col[0], col[1], col[2], 0.34f)
        }
        val gold = floatArrayOf(1f, 0.70f, 0.16f)
        if (s.lastTo >= 0 && s.selFrom < 0) f.overlay(at(cx(s.lastTo), 0.005f, cz(s.lastTo), 0f, 0.46f, 1f, 0.46f), 2f, gold[0], gold[1], gold[2], 0.85f)
        for (c in s.reach) {
            if (c == s.selFrom) continue
            f.overlay(at(cx(c), 0.006f, cz(c), 0f, 0.46f, 1f, 0.46f), 1f, gold[0], gold[1], gold[2], 0.95f)
        }
        if (s.selFrom >= 0) f.overlay(at(cx(s.selFrom), 0.007f, cz(s.selFrom), 0f, 0.46f, 1f, 0.46f), 4f, 1f, 0.85f, 0.35f, 0.95f)
        // quân
        for (c in 0 until 49) {
            val o = s.owners[c]; if (o < 0) continue
            var x = cx(c); var z = cz(c); var y = 0f
            if (c == s.lastTo && raw < 1f) {
                if (s.lastFrom >= 0 && s.lastFrom != c) {
                    val fx = cx(s.lastFrom); val fz = cz(s.lastFrom)
                    x = fx + (x - fx) * a; z = fz + (z - fz) * a
                    y = 0.5f * 4f * raw * (1f - raw)
                } else if (s.lastFrom < 0) y = 1.2f * (1f - a)       // quân vừa đặt rơi xuống
            }
            f.place(o % 4, at(x, y, z))
        }
        // tường (vẽ cạnh phải và dưới của mỗi ô để không trùng)
        for (c in 0 until 49) {
            for (side in intArrayOf(1, 2)) {
                if ((s.walls[c] shr side) and 1 == 0) continue
                if (side == 1 && c % 7 == 6 || side == 2 && c / 7 == 6) continue
                val o = s.wallOwner[c * 4 + side]
                val nb = if (side == 1) c + 1 else c + 7
                val isNew = s.lastWall == c * 4 + side || s.lastWall == nb * 4 + (side + 2) % 4
                val drop = if (isNew && raw < 1f) 1.0f * (1f - a) else 0f
                val mesh = if (o >= 0) 4 + o % 4 else 8
                if (side == 1) f.place(mesh, at(cx(c) + 0.5f, drop, cz(c), 90f)) else f.place(mesh, at(cx(c), drop, cz(c) + 0.5f))
            }
        }
        // ô đích đã chọn: quân mờ ở ô đích và các cạnh có thể đặt tường (tường vàng mờ)
        if (s.selTo >= 0) {
            val t = s.selTo
            f.overlay(at(cx(t), 0.008f, cz(t), 0f, 0.46f, 1f, 0.46f), 0f, gold[0], gold[1], gold[2], 0.30f)
            val pc = seatRgb(s.turn)
            if (t != s.selFrom) f.ghost(s.turn % 4, at(cx(t), 0f, cz(t)), pc[0], pc[1], pc[2], 0.55f)
            for (side in 0 until 4) {
                if ((s.sides shr side) and 1 == 0) continue
                val m = when (side) {
                    0 -> at(cx(t), 0f, cz(t) - 0.5f); 2 -> at(cx(t), 0f, cz(t) + 0.5f)
                    1 -> at(cx(t) + 0.5f, 0f, cz(t), 90f); else -> at(cx(t) - 0.5f, 0f, cz(t), 90f)
                }
                f.ghost(8, m, gold[0], gold[1], gold[2], 0.80f)
            }
        }
    }

    companion object { const val PIECE = 100f }
}

// ═════════════════════════ Compose ═════════════════════════

/** Máy có chạy được bàn 3D Filament (Quoridor / Wall Go chỉ có bản Filament, không có bản OpenGL ES 2). */
fun toy3dSupported(ctx: Context): Boolean = FilamentSceneView.supported(ctx)

@Composable
internal fun <V : FilamentSceneView> Toy3DHost(
    make: (Context) -> V, modifier: Modifier, autoRotate: Boolean, onTap: ((Tap3D) -> Unit)?,
    apply: (V) -> Unit, fallback: @Composable () -> Unit, supported: (Context) -> Boolean = ::toy3dSupported,
) {
    val ctx = LocalContext.current
    val view = remember {
        if (!supported(ctx)) null
        else runCatching { make(ctx).also { it.setup() } }.onFailure { Log.e("PlayMind3D", "Filament lỗi", it) }.getOrNull()
    }
    if (view == null) { fallback(); return }
    AndroidView(factory = { view }, modifier = modifier, update = {
        it.logic.autoRotate = autoRotate
        apply(it)
        it.onTap = onTap
        it.redraw()
    })
}

/** Bàn Quoridor 3D. [onTap] nhận ô (0..80) và điểm chạm trên mặt bàn; null = chỉ xem. [fallback] khi máy không vẽ được. */
@Composable
fun Quoridor3DBoard(
    state: Quoridor3DState, onTap: ((Tap3D) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false,
    fallback: @Composable () -> Unit = {},
) = Toy3DHost({ QuoridorBoardView3D(it, QuoridorLogic()) }, modifier, autoRotate, onTap, { v ->
    (v.logic as QuoridorLogic).state = state
}, fallback)

/** Bàn Wall Go 3D. [onTap] nhận ô (0..48) và điểm chạm (độ cao giữa tường); null = chỉ xem. */
@Composable
fun WallGo3DBoard(
    state: WallGo3DState, onTap: ((Tap3D) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false,
    fallback: @Composable () -> Unit = {},
) = Toy3DHost({ WallGoBoardView3D(it, WallGoLogic()) }, modifier, autoRotate, onTap, { v ->
    (v.logic as WallGoLogic).state = state
}, fallback)

/** Neo tường Quoridor (r * 8 + c) gần điểm chạm (x, z) nhất, -1 nếu chạm quá xa. */
fun quoridorAnchorAt(x: Float, z: Float): Int {
    val c = (x + 3.5f).roundToInt().coerceIn(0, 7); val r = (z + 3.5f).roundToInt().coerceIn(0, 7)
    val dx = x - (c - 3.5f); val dz = z - (r - 3.5f)
    return if (sqrt(dx * dx + dz * dz) < 1.1f) r * 8 + c else -1
}

/** Cạnh tường Wall Go (0 trên, 1 phải, 2 dưới, 3 trái) theo hướng chạm so với tâm ô [cell]; -1 = quá gần tâm, -2 = quá xa. */
fun wallGoSideAt(cell: Int, x: Float, z: Float): Int {
    val dx = x - (cell % 7 - 3f); val dz = z - (cell / 7 - 3f)
    if (abs(dx) > 1.7f || abs(dz) > 1.7f) return -2
    if (maxOf(abs(dx), abs(dz)) < 0.12f) return -1
    return if (abs(dx) > abs(dz)) (if (dx > 0) 1 else 3) else (if (dz > 0) 2 else 0)
}
