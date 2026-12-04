package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.hypot

/**
 * GLSurfaceView vẽ bàn cờ 3D. Chạm nhẹ = chọn ô ([onTap] nhận ô 0..63), kéo = xoay bàn (giới hạn góc),
 * chạm hai lần = về góc nhìn mặc định. Chỉ vẽ lại khi cần (RENDERMODE_WHEN_DIRTY) để đỡ tốn pin.
 */
@SuppressLint("ViewConstructor")
internal class Chess3DSurface(ctx: Context, val renderer: ChessRenderer) : GLSurfaceView(ctx) {
    var onTap: ((Int) -> Unit)? = null
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
    private var downX = 0f; private var downY = 0f; private var lastX = 0f; private var lastY = 0f
    private var dragging = false
    private var lastTapAt = 0L
    private val tick = object : Runnable {
        override fun run() { requestRender(); if (renderer.animating()) postOnAnimation(this) }
    }

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(MsaaChooser())
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun redraw() { removeCallbacks(tick); postOnAnimation(tick) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; dragging = false; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && hypot(e.x - downX, e.y - downY) > slop) dragging = true
                if (dragging) {
                    val k = 180f / width.coerceAtLeast(1)
                    renderer.yaw = (renderer.yaw + (e.x - lastX) * k).coerceIn(-ChessRenderer.MAX_YAW, ChessRenderer.MAX_YAW)
                    renderer.pitch = (renderer.pitch + (e.y - lastY) * k * 0.7f).coerceIn(ChessRenderer.MIN_PITCH, ChessRenderer.MAX_PITCH)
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
                        val sq = renderer.pick(e.x, e.y, renderer.state.board)
                        if (sq >= 0) tap(sq)
                    } else if (now - lastTapAt < 320) { renderer.yaw = 0f; renderer.pitch = ChessRenderer.DEFAULT_PITCH; redraw() }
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

/** Ưu tiên khử răng cưa 4x (MSAA), máy không hỗ trợ thì dùng cấu hình thường. */
private class MsaaChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val renderable = 4 // EGL_OPENGL_ES2_BIT
        fun pick(samples: Int): EGLConfig? {
            val attrs = if (samples > 0) intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, renderable, EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE,
            ) else intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, renderable, EGL10.EGL_NONE,
            )
            val n = IntArray(1)
            if (!egl.eglChooseConfig(display, attrs, null, 0, n) || n[0] <= 0) return null
            val cfgs = arrayOfNulls<EGLConfig>(n[0])
            egl.eglChooseConfig(display, attrs, cfgs, n[0], n)
            return cfgs.firstOrNull()
        }
        return pick(4) ?: pick(2) ?: pick(0) ?: run {
            val n = IntArray(1); val cfgs = arrayOfNulls<EGLConfig>(1)
            egl.eglChooseConfig(display, intArrayOf(EGL10.EGL_RENDERABLE_TYPE, renderable, EGL10.EGL_NONE), cfgs, 1, n)
            cfgs[0]!!
        }
    }
}

/**
 * Bàn cờ 3D trong Compose. [state] đổi thì vẽ lại; [onTap] null = chỉ xem (bàn tự quay khi [autoRotate]).
 */
@Composable
fun Chess3DBoard(state: Chess3DState, onTap: ((Int) -> Unit)?, modifier: Modifier = Modifier, autoRotate: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val renderer = remember { ChessRenderer() }
    val view = remember { Chess3DSurface(ctx, renderer) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> { view.onResume(); view.redraw() }
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    AndroidView(factory = { view }, modifier = modifier, update = {
        renderer.autoRotate = autoRotate
        renderer.state = state
        it.onTap = onTap
        it.redraw()
    })
}
