package com.fws.playmind.ui.chess3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Vẽ bàn cờ vua 3D bằng OpenGL ES 2.0: bàn sơn mài đen viền vàng, ô cẩm thạch, quân ngọc trai / sơn mài đen viền vàng,
 * sàn xám, bóng mềm dưới quân. Phản chiếu kim loại dùng môi trường giả (hàm env trong shader).
 * Bộ vẽ dự phòng cho máy không có OpenGL ES 3 (bộ chính là [FilamentBoardView]).
 */
class ChessRenderer : Board3DLogic(), GLSurfaceView.Renderer {
    /** Gỡ lỗi máy ảo: không bật glBlend. */
    @Volatile var noBlend = false

    private var meshProg = 0
    private var overProg = 0
    private var boardVbo = 0; private var boardCount = 0
    private val pieceVbo = IntArray(13); private val pieceCount = IntArray(13)
    private var quadVbo = 0

    private val model = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.80f, 0.80f, 0.81f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        meshProg = program(MESH_VS, MESH_FS)
        overProg = program(OVER_VS, OVER_FS)
        val b = Models.board(); boardVbo = upload(b); boardCount = b.size / Models.STRIDE
        for (t in 1..6) for (w in 0..1) {
            val d = Models.piece(t, w == 0); val i = t * 2 + w - 1
            if (i < pieceVbo.size) { pieceVbo[i] = upload(d); pieceCount[i] = d.size / Models.STRIDE }
        }
        quadVbo = upload(floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
    }

    private fun pieceIndex(type: Int, white: Boolean) = type * 2 + (if (white) 0 else 1) - 1

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        resize(w, h)
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        setupCamera()
        val s = state
        // 1. bàn
        GLES20.glUseProgram(meshProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(meshProg, "uVP"), 1, false, vp, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(meshProg, "uEye"), eye[0], eye[1], eye[2])
        Matrix.setIdentityM(model, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(meshProg, "uPiece"), 0f)
        drawMesh(boardVbo, boardCount)

        // 2. lớp phủ trên ô (không ghi độ sâu): bóng mềm dưới quân, nước vừa đi, ô chọn, chiếu tướng, ô đích
        if (!noBlend) GLES20.glEnable(GLES20.GL_BLEND)
        // giữ alpha đích = 1 (view không khai báo đục nên alpha phải luôn đầy)
        if (!noBlend) GLES20.glBlendFuncSeparate(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ZERO, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(overProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(overProg, "uVP"), 1, false, vp, 0)
        val anim = animProgress()
        if (s.lastFrom >= 0) overlay(s.lastFrom, 0.5f, 0f, 0.98f, 0.78f, 0.36f, 0.30f)
        if (s.lastTo >= 0) overlay(s.lastTo, 0.5f, 0f, 0.98f, 0.78f, 0.36f, 0.38f)
        if (s.selected >= 0) { overlay(s.selected, 0.5f, 0f, 1f, 0.83f, 0.40f, 0.55f); overlay(s.selected, 0.5f, 4f, 1f, 0.92f, 0.6f, 0.95f) }
        if (s.checkSq >= 0) overlay(s.checkSq, 0.72f, 3f, 0.95f, 0.15f, 0.10f, 0.85f)
        for (sq in 0 until 64) {
            if (s.board[sq] == 0) continue
            val p = piecePos(sq, anim)
            shadow(p[0], p[2], 0.40f + p[1] * 0.25f, 0.55f / (1f + p[1] * 2f))
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 3. quân cờ
        GLES20.glUseProgram(meshProg)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(meshProg, "uPiece"), 1f)
        for (sq in 0 until 64) {
            val v = s.board[sq]; if (v == 0) continue
            val t = abs(v); val white = v > 0
            val p = piecePos(sq, anim)
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, p[0], p[1] + TOP, p[2])
            // ngựa nhìn nghiêng về phía người chơi thấy rõ: trắng quay mõm sang trái, đen sang phải (theo hướng nhìn)
            if (t == 2) Matrix.rotateM(model, 0, if (white) 180f else 0f, 0f, 1f, 0f)
            val i = pieceIndex(t, white)
            drawMesh(pieceVbo[i], pieceCount[i])
        }

        // 4. chấm / vòng ô đích vẽ sau cùng để thấy trên cả quân bị ăn
        if (!noBlend) GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(overProg)
        for (t in s.targets) overlay(t, 0.5f, 1f, 1f, 0.80f, 0.32f, 0.95f)
        for (t in s.captures) overlay(t, 0.5f, 2f, 1f, 0.80f, 0.32f, 0.95f)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun overlay(sq: Int, half: Float, shape: Float, r: Float, g: Float, b: Float, a: Float) {
        val x = (sq and 7) - 3.5f; val z = 3.5f - (sq shr 3)
        drawQuad(x, z, half, shape, r, g, b, a)
    }

    private fun shadow(x: Float, z: Float, half: Float, a: Float) = drawQuad(x + 0.06f, z + 0.08f, half, 3f, 0f, 0f, 0f, a)

    private fun drawQuad(x: Float, z: Float, half: Float, shape: Float, r: Float, g: Float, b: Float, a: Float) {
        GLES20.glUniform4f(GLES20.glGetUniformLocation(overProg, "uRect"), x, z, half, TOP + 0.002f)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(overProg, "uColor"), r, g, b, a)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(overProg, "uShape"), shape)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        val loc = GLES20.glGetAttribLocation(overProg, "aUv")
        GLES20.glEnableVertexAttribArray(loc)
        GLES20.glVertexAttribPointer(loc, 2, GLES20.GL_FLOAT, false, 8, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(loc)
    }

    private fun drawMesh(vbo: Int, count: Int) {
        if (vbo == 0 || count == 0) return
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(meshProg, "uModel"), 1, false, model, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val stride = Models.STRIDE * 4
        val names = arrayOf("aPos", "aNor", "aCol", "aMat"); val sizes = intArrayOf(3, 3, 3, 1); var off = 0
        val locs = IntArray(4)
        for (i in 0..3) {
            locs[i] = GLES20.glGetAttribLocation(meshProg, names[i])
            GLES20.glEnableVertexAttribArray(locs[i])
            GLES20.glVertexAttribPointer(locs[i], sizes[i], GLES20.GL_FLOAT, false, stride, off * 4)
            off += sizes[i]
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        for (l in locs) GLES20.glDisableVertexAttribArray(l)
    }

    private fun upload(data: FloatArray): Int {
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        val ids = IntArray(1); GLES20.glGenBuffers(1, ids, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        return ids[0]
    }

    private fun shader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src); GLES20.glCompileShader(s)
        val ok = IntArray(1); GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) android.util.Log.e("PlayMind3D", "shader: " + GLES20.glGetShaderInfoLog(s))
        return s
    }

    private fun program(vs: String, fs: String): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) android.util.Log.e("PlayMind3D", "link: " + GLES20.glGetProgramInfoLog(p))
        return p
    }

    companion object {
        private const val MESH_VS = """
uniform mat4 uVP; uniform mat4 uModel;
attribute vec3 aPos; attribute vec3 aNor; attribute vec3 aCol; attribute float aMat;
varying vec3 vW; varying vec3 vN; varying vec3 vC; varying float vM;
void main() {
  vec4 w = uModel * vec4(aPos, 1.0);
  vW = w.xyz; vN = (uModel * vec4(aNor, 0.0)).xyz; vC = aCol; vM = aMat;
  gl_Position = uVP * w;
}"""

        private const val MESH_FS = """
precision mediump float;
uniform vec3 uEye;
uniform float uPiece;
varying vec3 vW; varying vec3 vN; varying vec3 vC; varying float vM;
const vec3 KEY = vec3(-0.45, 0.80, 0.40);
const vec3 CANDLE = vec3(-0.62, 0.42, -0.66);
vec3 env(vec3 r) {
  // phòng chụp trung tính: sàn tối, tường sáng, hai đèn hộp mềm
  float t = clamp(r.y * 0.5 + 0.5, 0.0, 1.0);
  vec3 c = mix(vec3(0.16, 0.15, 0.14), vec3(0.86, 0.86, 0.87), smoothstep(0.36, 0.62, t));
  c = mix(c, vec3(0.68, 0.70, 0.73), smoothstep(0.78, 1.0, t));
  c += vec3(1.0) * smoothstep(0.86, 0.97, dot(r, normalize(vec3(-0.5, 0.75, 0.45)))) * 1.7;
  c += vec3(1.0, 0.97, 0.92) * smoothstep(0.90, 0.985, dot(r, normalize(vec3(0.75, 0.45, -0.25)))) * 1.0;
  c += vec3(1.0, 0.85, 0.6) * pow(max(dot(r, normalize(CANDLE)), 0.0), 40.0) * 0.6;
  return c;
}
void main() {
  vec3 N = normalize(vN);
  vec3 V = normalize(uEye - vW);
  vec3 L = normalize(KEY);
  vec3 H = normalize(L + V);
  float ndl = max(dot(N, L), 0.0);
  float ndv = max(dot(N, V), 0.0);
  float ndh = max(dot(N, H), 0.0);
  vec3 R = reflect(-V, N);
  float fres = pow(1.0 - ndv, 5.0);
  vec3 col;
  if (vM < 0.5) {
    col = vC * (0.25 + 0.85 * ndl) + vec3(0.12) * pow(ndh, 32.0);
  } else if (vM < 1.5) {
    vec3 e = env(R);
    col = vC * (e * 0.95 + 0.14 * ndl + 0.04) + vC * pow(ndh, 80.0) * 1.6;
  } else if (vM < 2.5) {
    vec3 e = env(R);
    // bạc xước mờ: kim loại, phản chiếu hơi nhòe (trộn với khuếch tán), vệt xước ngang rất mảnh
    float brush = 0.94 + 0.06 * sin(vW.y * 260.0 + sin(atan(vW.z, vW.x) * 3.0));
    col = vC * (e * 0.62 + 0.30 * ndl + 0.10) * brush + vec3(1.0) * pow(ndh, 60.0) * 0.55 + e * 0.10 * fres;
  } else if (vM < 3.5) {
    vec3 e = env(R);
    col = vC * (0.25 + 0.6 * ndl) + e * (0.06 + 0.65 * fres) + vec3(1.0, 0.95, 0.88) * pow(ndh, 110.0) * 1.1;
  } else if (vM < 4.5) {
    float w = sin(vW.x * 1.7 + vW.z * 0.9 + sin(vW.z * 3.1 + vW.x * 1.3) * 1.4 + sin((vW.x - vW.z) * 9.0) * 0.25);
    float vein = smoothstep(0.975, 1.0, abs(w));
    float cloud = sin(vW.x * 5.3 + vW.z * 4.1) * sin(vW.z * 3.7 - vW.x * 2.2);
    vec3 base = vC * (1.0 - 0.07 * vein - 0.02 * cloud);
    vec3 e = env(R);
    col = base * (0.36 + 0.68 * ndl) + e * (0.04 + 0.45 * fres) + vec3(1.0) * pow(ndh, 90.0) * 0.6;
  } else {
    // sàn xám sáng của phòng chụp
    col = vC * (0.55 + 0.45 * ndl);
  }
  col += vC * 0.07 * max(dot(N, normalize(vec3(0.6, 0.3, 0.7))), 0.0);
  // quân: tối dần sát chân (che sáng giả) và viền sáng nhẹ phía sau cho nổi khối
  if (uPiece > 0.5) {
    col *= mix(0.55, 1.0, smoothstep(0.02, 0.28, vW.y));
    col += vec3(1.0, 0.85, 0.6) * pow(1.0 - ndv, 3.0) * 0.10;
  }
  float d = length(uEye - vW);
  float f = clamp((d - 18.0) / 30.0, 0.0, 1.0);
  col = mix(col, vec3(0.80, 0.80, 0.81), f);
  col = vec3(1.0) - exp(-col * 1.35);
  gl_FragColor = vec4(col, 1.0);
}"""

        private const val OVER_VS = """
uniform mat4 uVP; uniform vec4 uRect;
attribute vec2 aUv;
varying vec2 vUv;
void main() {
  vUv = aUv;
  gl_Position = uVP * vec4(uRect.x + aUv.x * uRect.z, uRect.w, uRect.y + aUv.y * uRect.z, 1.0);
}"""

        private const val OVER_FS = """
precision mediump float;
uniform vec4 uColor; uniform float uShape;
varying vec2 vUv;
void main() {
  float r = length(vUv);
  float a;
  if (uShape < 0.5) a = 1.0;
  else if (uShape < 1.5) a = 1.0 - smoothstep(0.24, 0.30, r);
  else if (uShape < 2.5) a = smoothstep(0.70, 0.76, r) * (1.0 - smoothstep(0.88, 0.94, r));
  else if (uShape < 3.5) a = pow(max(1.0 - r, 0.0), 1.6);
  else { float m = max(abs(vUv.x), abs(vUv.y)); a = smoothstep(0.86, 0.90, m); }
  gl_FragColor = vec4(uColor.rgb, uColor.a * a);
}"""
    }
}
