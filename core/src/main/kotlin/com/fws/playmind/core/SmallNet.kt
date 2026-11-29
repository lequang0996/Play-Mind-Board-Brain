package com.fws.playmind.core

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mạng đánh giá nhỏ dùng chung (Quoridor, Wall Go): đầu vào là các đặc trưng nhị phân (danh sách chỉ số đang bật),
 * IN → H1 → H2 → 1, kích hoạt clamp [0, 1]. Tự huấn luyện trên dữ liệu tự đấu (tools/nn/train_sparse.py, workflow nn.yml).
 *
 * Định dạng tệp (little-endian): "SMN1", IN, H1, H2 (int32), w1 float32[IN*H1] (theo đặc trưng), b1[H1],
 * w2[H2*H1] (hàng = nơ-ron ra), b2[H2], w3[H2], b3, outScale (float32).
 */
class SmallNet(
    val inputs: Int, private val h1: Int, private val h2: Int,
    private val w1: FloatArray, private val b1: FloatArray,
    private val w2: FloatArray, private val b2: FloatArray,
    private val w3: FloatArray, private val b3: Float, private val outScale: Float,
) {
    private val a = FloatArray(h1)

    /** Điểm (đơn vị điểm của engine) cho các đặc trưng [idx][0 until n]. Không an toàn đa luồng: mỗi luồng một bản. */
    fun forward(idx: IntArray, n: Int): Int {
        System.arraycopy(b1, 0, a, 0, h1)
        for (k in 0 until n) { val o = idx[k] * h1; for (i in 0 until h1) a[i] += w1[o + i] }
        for (i in 0 until h1) a[i] = if (a[i] < 0f) 0f else if (a[i] > 1f) 1f else a[i]
        var out = b3
        for (j in 0 until h2) {
            var s = b2[j]; val o = j * h1
            for (i in 0 until h1) s += w2[o + i] * a[i]
            out += w3[j] * (if (s < 0f) 0f else if (s > 1f) 1f else s)
        }
        return (out * outScale).toInt()
    }

    /** Bản sao có bộ đệm riêng (cho bản sao của game). */
    fun copy() = SmallNet(inputs, h1, h2, w1, b1, w2, b2, w3, b3, outScale)

    companion object {
        fun read(input: InputStream): SmallNet {
            val b = ByteBuffer.wrap(input.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { b.get(it) }
            require(String(magic) == "SMN1") { "sai định dạng mạng" }
            val inN = b.int; val h1 = b.int; val h2 = b.int
            val w1 = FloatArray(inN * h1) { b.float }; val b1 = FloatArray(h1) { b.float }
            val w2 = FloatArray(h2 * h1) { b.float }; val b2 = FloatArray(h2) { b.float }
            val w3 = FloatArray(h2) { b.float }
            val b3 = b.float; val scale = b.float
            return SmallNet(inN, h1, h2, w1, b1, w2, b2, w3, b3, scale)
        }

        private val cache = HashMap<String, SmallNet?>()

        /** Mạng đi kèm app ở core/src/main/resources/nn/<game>.bin, kiểm đúng số đặc trưng; null nếu chưa có. */
        fun bundled(game: String, inputs: Int): SmallNet? = synchronized(cache) {
            cache.getOrPut(game) {
                try {
                    SmallNet::class.java.getResourceAsStream("/nn/$game.bin")?.let { read(it) }?.takeIf { it.inputs == inputs }
                } catch (_: Exception) { null }
            }
        }?.copy()
    }
}
