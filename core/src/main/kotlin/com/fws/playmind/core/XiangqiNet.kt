package com.fws.playmind.core

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mạng đánh giá nhỏ kiểu NNUE cho cờ tướng (tự huấn luyện trên dữ liệu tự đấu của engine, không dùng mã hay trọng số
 * của bên khác; công cụ huấn luyện ở tools/nn, chạy trên GitHub Actions bằng workflow nn.yml).
 *
 * Kiến trúc: 1260 đặc trưng (quân × ô, theo góc nhìn từng bên) → [H] (số nguyên, cập nhật tăng dần khi đi quân)
 * → ghép hai góc nhìn (bên đi trước rồi bên kia) → 32 → 1. Kích hoạt clamp [0, 1].
 * Đặc trưng theo góc nhìn bên [persp]: ((quân của mình ? 0 : 1) * 7 + loại - 1) * 90 + ô, ô lật dọc khi persp = Đen.
 *
 * Định dạng tệp (little-endian): "XQN1", H (int32), IN (int32), ft int16[IN*H] (theo đặc trưng), ftBias int16[H],
 * w1 float32[32*2H] (hàng = nơ-ron ra), b1 float32[32], w2 float32[32], b2 float32, outScale float32.
 */
class XiangqiNet(
    val h: Int,
    internal val ft: ShortArray,
    internal val ftBias: ShortArray,
    private val w1: FloatArray,
    private val b1: FloatArray,
    private val w2: FloatArray,
    private val b2: Float,
    private val outScale: Float,
) {
    private val x = FloatArray(2 * h)
    private val hid = FloatArray(L1)

    /** Điểm theo góc nhìn bên đi (đơn vị điểm của engine). [us], [them]: bộ tích lũy hai góc nhìn. */
    fun forward(us: IntArray, them: IntArray): Int {
        for (i in 0 until h) {
            x[i] = clamp01(us[i].toFloat() / QA)
            x[h + i] = clamp01(them[i].toFloat() / QA)
        }
        val n = 2 * h
        var out = b2
        for (j in 0 until L1) {
            var s = b1[j]; val o = j * n
            for (i in 0 until n) s += w1[o + i] * x[i]
            out += w2[j] * clamp01(s)
        }
        return (out * outScale).toInt()
    }

    companion object {
        const val IN = 1260
        const val L1 = 32
        const val QA = 64f

        private fun clamp01(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v

        fun feature(persp: Int, p: Int, s: Int): Int {
            val c = p shr 3; val t = p and 7
            val sq = if (persp == 0) s else (9 - s / 9) * 9 + s % 9
            return ((if (c == persp) 0 else 1) * 7 + t - 1) * 90 + sq
        }

        fun read(input: InputStream): XiangqiNet {
            val bytes = DataInputStream(input).use { it.readBytes() }
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { b.get(it) }
            require(String(magic) == "XQN1") { "sai định dạng mạng cờ tướng" }
            val h = b.int; val inN = b.int
            require(inN == IN) { "số đặc trưng lạ: $inN" }
            val ft = ShortArray(IN * h) { b.short }
            val ftBias = ShortArray(h) { b.short }
            val w1 = FloatArray(L1 * 2 * h) { b.float }
            val b1 = FloatArray(L1) { b.float }
            val w2 = FloatArray(L1) { b.float }
            val b2 = b.float; val scale = b.float
            return XiangqiNet(h, ft, ftBias, w1, b1, w2, b2, scale)
        }

        /** Mạng đi kèm app (core/src/main/resources/nn/xiangqi.bin); null nếu chưa có. */
        val bundled: XiangqiNet? by lazy {
            try { XiangqiNet::class.java.getResourceAsStream("/nn/xiangqi.bin")?.let { read(it) } } catch (_: Exception) { null }
        }
    }
}
