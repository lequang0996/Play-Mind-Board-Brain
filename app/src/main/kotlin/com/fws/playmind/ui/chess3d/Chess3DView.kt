package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.TextureView
import android.view.ViewConfiguration
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.hypot

/**
 * TextureView có xử lý chạm chung cho hai bộ vẽ bàn 3D: chạm nhẹ = chọn ô ([onTap] nhận ô / điểm chạm), kéo = xoay bàn
 * (giới hạn góc), chạm hai lần ở chế độ xem = về góc mặc định. Dùng TextureView (không dùng SurfaceView) để bàn 3D là một
 * lớp bình thường trong giao diện: bo góc, cuộn, hiệu ứng đều đúng (SurfaceView trong khung bo góc làm BlueStacks crash).
 */
@SuppressLint("ViewConstructor")
internal abstract class Board3DTouchView(ctx: Context, val logic: Camera3D) : TextureView(ctx) {
    var onTap: ((Tap3D) -> Unit)? = null
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
    private var downX = 0f; private var downY = 0f; private var lastX = 0f; private var lastY = 0f
    private var dragging = false
    private var lastTapAt = 0L

    /** Yêu cầu vẽ lại khung mới. */
    abstract fun redraw()

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; dragging = false; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && hypot(e.x - downX, e.y - downY) > slop) dragging = true
                if (dragging) {
                    val k = 180f / width.coerceAtLeast(1)
                    logic.yaw = (logic.yaw + (e.x - lastX) * k).coerceIn(-Board3DLogic.MAX_YAW, Board3DLogic.MAX_YAW)
                    logic.pitch = (logic.pitch + (e.y - lastY) * k * 0.7f).coerceIn(Board3DLogic.MIN_PITCH, Board3DLogic.MAX_PITCH)
                    lastX = e.x; lastY = e.y
                    redraw()
                }
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!dragging) {
                    val now = System.currentTimeMillis()
                    val tap = onTap
                    if (tap != null) {
                        logic.pickAt(e.x, e.y)?.let(tap)
                    } else if (now - lastTapAt < 320) { logic.yaw = 0f; logic.pitch = Board3DLogic.DEFAULT_PITCH; redraw() }
                    lastTapAt = now
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}

/** Bộ vẽ dự phòng: OpenGL ES 2.0 trên luồng EGL riêng (máy không có OpenGL ES 3 hoặc Filament lỗi). */
@SuppressLint("ViewConstructor")
internal class Chess3DSurface(ctx: Context, val renderer: ChessRenderer) : Board3DTouchView(ctx, renderer), TextureView.SurfaceTextureListener {
    private var thread: GlThread? = null

    init {
        surfaceTextureListener = this
        // Không khai báo "đục": view đục bị ghép bằng chế độ SRC, kèm khung bo góc (khử răng cưa) thì Skia dùng trộn màu
        // hai nguồn (dual-source) mà GPU giả lập của BlueStacks từ chối -> crash "GL errors!". Ảnh vẽ ra vẫn đục (alpha = 1).
        isOpaque = false
    }

    override fun redraw() { thread?.request() }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        thread = GlThread(st, renderer, w, h).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { thread?.resize(w, h) }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        thread?.finish(); thread = null
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
}

/** Luồng OpenGL: tạo EGL trên SurfaceTexture, vẽ khi được yêu cầu hoặc khi renderer còn hiệu ứng (tối đa ~60 khung/giây). */
private class GlThread(private val st: SurfaceTexture, private val renderer: ChessRenderer, w: Int, h: Int) : Thread("PlayMind3D") {
    private val lock = ReentrantLock()
    private val cond = lock.newCondition()
    private var pending = true
    private var running = true
    private var width = w; private var height = h
    private var sizeChanged = true

    fun request() = lock.withLock { pending = true; cond.signalAll() }
    fun resize(w: Int, h: Int) = lock.withLock { width = w; height = h; sizeChanged = true; pending = true; cond.signalAll() }
    fun finish() { lock.withLock { running = false; cond.signalAll() }; runCatching { join(1500) } }

    /**
     * Cờ gỡ lỗi (adb shell setprop debug.playmind.gl3d N, chỉ để thử cấu hình trên máy ảo; mặc định 0):
     * 1 = tắt MSAA, 2 = context ES 3, 4 = không tạo GL (bàn trống, để đối chứng), 8 = không trộn màu (glBlend) trong renderer,
     * 16 = không dùng Filament (ép bộ vẽ OpenGL ES 2.0 này).
     */
    private val dbg: Int = gl3dDebugFlags()

    override fun run() {
        Log.w(TAG, "gl3d flags=$dbg")
        if (dbg and 4 != 0) return
        renderer.noBlend = dbg and 8 != 0
        var dpy: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var ctx: EGLContext = EGL14.EGL_NO_CONTEXT
        var surf: EGLSurface = EGL14.EGL_NO_SURFACE
        try {
            dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(dpy, ver, 0, ver, 1)) return
            val cfg = chooseConfig(dpy) ?: return
            ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, if (dbg and 2 != 0) 3 else 2, EGL14.EGL_NONE), 0)
            surf = EGL14.eglCreateWindowSurface(dpy, cfg, st, intArrayOf(EGL14.EGL_NONE), 0)
            if (ctx == EGL14.EGL_NO_CONTEXT || surf == EGL14.EGL_NO_SURFACE) return
            if (!EGL14.eglMakeCurrent(dpy, surf, surf, ctx)) return
            renderer.onSurfaceCreated(null, null)
            while (true) {
                var w: Int; var h: Int; var resized: Boolean
                lock.withLock {
                    while (running && !pending) cond.await()
                    if (!running) return
                    pending = false
                    w = width; h = height; resized = sizeChanged; sizeChanged = false
                }
                if (resized) renderer.onSurfaceChanged(null, w, h)
                val t0 = SystemClock.uptimeMillis()
                renderer.onDrawFrame(null)
                if (!EGL14.eglSwapBuffers(dpy, surf)) Log.w(TAG, "swap lỗi 0x" + Integer.toHexString(EGL14.eglGetError()))
                if (renderer.animating()) {
                    val dt = SystemClock.uptimeMillis() - t0
                    if (dt < 16) sleep(16 - dt)
                    lock.withLock { pending = true }
                }
            }
        } catch (_: InterruptedException) {
        } catch (e: Exception) {
            Log.w(TAG, "luồng 3D lỗi", e)
        } finally {
            if (dpy != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surf != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, surf)
                if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ctx)
                EGL14.eglTerminate(dpy)
            }
        }
    }

    /** Ưu tiên khử răng cưa 4x (MSAA), không có thì 2x, rồi cấu hình thường. */
    private fun chooseConfig(dpy: EGLDisplay): EGLConfig? {
        for (samples in if (dbg and 1 != 0) intArrayOf(0) else intArrayOf(4, 2, 0)) {
            val attrs = mutableListOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_RENDERABLE_TYPE, if (dbg and 2 != 0) 0x40 else EGL14.EGL_OPENGL_ES2_BIT,
            )
            if (samples > 0) attrs += listOf(EGL14.EGL_SAMPLE_BUFFERS, 1, EGL14.EGL_SAMPLES, samples)
            attrs += EGL14.EGL_NONE
            val cfgs = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            if (EGL14.eglChooseConfig(dpy, attrs.toIntArray(), 0, cfgs, 0, 1, n, 0) && n[0] > 0 && cfgs[0] != null) return cfgs[0]
        }
        return null
    }

    companion object { const val TAG = "PlayMind3D" }
}

/** Cờ gỡ lỗi debug.playmind.gl3d (adb shell setprop; mặc định 0). Xem [GlThread] và [FilamentBoardView]. */
internal fun gl3dDebugFlags(): Int = runCatching {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java, String::class.java)
        .invoke(null, "debug.playmind.gl3d", "0") as String
}.getOrNull()?.toIntOrNull() ?: 0

/**
 * Bàn cờ 3D trong Compose. [state] đổi thì vẽ lại; [onTap] null = chỉ xem (bàn tự quay khi [autoRotate]).
 * Dùng Filament (vật liệu PBR, phản chiếu môi trường, bóng đổ thật) khi máy hỗ trợ, nếu không thì bộ vẽ OpenGL ES 2.0.
 */
@Composable
fun Chess3DBoard(state: Chess3DState, onTap: ((Int) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val view = remember {
        (if (FilamentSceneView.supported(ctx)) runCatching { FilamentBoardView(ctx, FilamentLogic()).also { it.setup() } }.onFailure { Log.e("PlayMind3D", "Filament lỗi, dùng OpenGL ES 2", it) }.getOrNull() else null)
            ?: Chess3DSurface(ctx, ChessRenderer())
    }
    AndroidView(factory = { view }, modifier = modifier, update = {
        it.logic.autoRotate = autoRotate
        (it.logic as Board3DLogic).state = state
        it.onTap = onTap?.let { f -> { t: Tap3D -> if (t.sq >= 0) f(t.sq) } }
        it.redraw()
    })
}
