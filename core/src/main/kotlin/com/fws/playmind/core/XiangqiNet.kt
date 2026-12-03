package com.fws.playmind.core

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Mạng đánh giá nhỏ kiểu NNUE cho cờ tướng (tự huấn luyện; công cụ ở tools/nn, chạy trên GitHub Actions bằng workflow
 * nn.yml; không dùng mã hay trọng số của engine khác).
 *
 * Kiến trúc: [nb] × 1260 đặc trưng (quân × ô theo góc nhìn từng bên, chia theo ô của tướng mình) → [H] (số nguyên, cập
 * nhật tăng dần khi đi quân) → ghép hai góc nhìn (bên đi trước rồi bên kia) → 32 → 1. Kích hoạt clamp [0, 1].
 * Đặc trưng theo góc nhìn bên [persp]: kb * 1260 + ((quân của mình ? 0 : 1) * 7 + loại - 1) * 90 + ô, ô lật dọc khi
 * persp = Đen; kb = ô của tướng bên persp trong cung (0..8, cũng theo góc nhìn đó) khi nb = 9, luôn 0 khi nb = 1.
 * Chia theo ô tướng (kiểu HalfKP) cho mạng biết mỗi quân đứng đâu so với tướng mình, nên hiểu thế công / thủ tướng tốt hơn.
 *
 * Định dạng tệp (little-endian):
 *   "XQN1": H (int32), IN (int32) = 1260, rồi phần trọng số;  "XQN2": H (int32), IN (int32) = nb * 1260, nb (int32), rồi phần trọng số.
 *   Phần trọng số: ft int16[IN*H] (theo đặc trưng), ftBias int16[H], w1 float32[32*2H] (hàng = nơ-ron ra), b1 float32[32],
 *   w2 float32[32], b2 float32, outScale float32.
 */
class XiangqiNet(
    val h: Int,
    val nb: Int,
    internal val ft: IntArray,
    internal val ftBias: ShortArray,
    private val w1: FloatArray,
    private val b1: FloatArray,
    private val w2: FloatArray,
    private val b2: Float,
    private val outScale: Float,
) {
    /** w1 chuyển vị: [đầu vào][32], để lớp 1 cộng dồn theo đầu vào khác 0 (thưa, vòng trong 32 phần tử liền nhau). */
    private val w1T = FloatArray(2 * h * L1).also { t -> for (j in 0 until L1) for (i in 0 until 2 * h) t[i * L1 + j] = w1[j * 2 * h + i] }

    /** Ô tướng [kingSq] (mã ô của bàn cờ) đổi thành nhóm đặc trưng của góc nhìn [persp]. */
    fun bucket(persp: Int, kingSq: Int): Int = if (nb == 1) 0 else kingBucket(persp, kingSq)

    /** Điểm theo góc nhìn bên đi (đơn vị điểm của engine). [us], [them]: bộ tích lũy hai góc nhìn; [hid]: bộ nhớ tạm
     *  [L1] phần tử của luồng gọi (mạng dùng chung giữa các luồng nên không giữ bộ nhớ tạm). */
    fun forward(us: IntArray, them: IntArray, hid: FloatArray): Int = forward(us, 0, them, 0, hid)

    /** Như trên, bộ tích lũy bắt đầu ở [uo] / [to] trong mảng. */
    fun forward(us: IntArray, uo: Int, them: IntArray, to: Int, hid: FloatArray): Int {
        b1.copyInto(hid)
        addSide(us, uo, 0, hid); addSide(them, to, h, hid)
        var out = b2
        for (j in 0 until L1) out += w2[j] * clamp01(hid[j])
        return (out * outScale).toInt()
    }

    private fun addSide(acc: IntArray, ao: Int, off: Int, hid: FloatArray) {
        val t = w1T
        for (i in 0 until h) {
            val a = acc[ao + i]
            if (a <= 0) continue
            val xv = if (a >= QAI) 1f else a * INV_QA
            val o = (off + i) * L1
            for (j in 0 until L1) hid[j] += xv * t[o + j]
        }
    }

    companion object {
        /** Số đặc trưng của một nhóm (quân × ô). */
        const val IN = 1260
        const val L1 = 32
        const val QA = 64f
        private const val QAI = 64
        private const val INV_QA = 1f / 64f

        private fun clamp01(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v

        /** Ô tướng theo góc nhìn [persp] (lật dọc khi Đen) → 0..8 = hàng (0..2) * 3 + cột - 3; ngoài cung thì kẹp lại. */
        fun kingBucket(persp: Int, kingSq: Int): Int {
            val r0 = kingSq / 9; val f = kingSq % 9
            val r = if (persp == 0) r0 else 9 - r0
            return r.coerceIn(0, 2) * 3 + (f - 3).coerceIn(0, 2)
        }

        /** Chỉ số đặc trưng (đã nhân nhóm [kb]) của quân [p] ở ô [s] theo góc nhìn [persp]. */
        fun feature(persp: Int, p: Int, s: Int, kb: Int = 0): Int {
            val c = p shr 3; val t = p and 7
            val sq = if (persp == 0) s else (9 - s / 9) * 9 + s % 9
            return kb * IN + ((if (c == persp) 0 else 1) * 7 + t - 1) * 90 + sq
        }

        fun read(input: InputStream): XiangqiNet {
            val bytes = DataInputStream(input).use { it.readBytes() }
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = String(ByteArray(4).also { b.get(it) })
            require(magic == "XQN1" || magic == "XQN2") { "sai định dạng mạng cờ tướng" }
            val h = b.int; val inN = b.int
            val nb = if (magic == "XQN2") b.int else 1
            require(nb == 1 || nb == 9) { "số nhóm đặc trưng lạ: $nb" }
            require(inN == nb * IN) { "số đặc trưng lạ: $inN" }
            val ft = IntArray(inN * h) { b.short.toInt() }
            val ftBias = ShortArray(h) { b.short }
            val w1 = FloatArray(L1 * 2 * h) { b.float }
            val b1 = FloatArray(L1) { b.float }
            val w2 = FloatArray(L1) { b.float }
            val b2 = b.float; val scale = b.float
            return XiangqiNet(h, nb, ft, ftBias, w1, b1, w2, b2, scale)
        }

        /** Mạng đi kèm app (core/src/main/resources/nn/xiangqi.bin); null nếu chưa có.
         *  Chỉ khi đo trên CI: -Dpm.xq.netfile=<tệp .bin> thay mạng đi kèm bằng mạng khác (đo ứng viên trước Pikafish). */
        val bundled: XiangqiNet? by lazy {
            try {
                val f = System.getProperty("pm.xq.netfile")
                if (!f.isNullOrBlank()) java.io.File(f).inputStream().use { read(it) }
                else XiangqiNet::class.java.getResourceAsStream("/nn/xiangqi.bin")?.let { read(it) }
            } catch (_: Exception) { null }
        }
    }
}
