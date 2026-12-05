package com.fws.playmind.ui.chess3d

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import com.google.android.filament.Box
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndexBuffer
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

/** Một lưới cần dựng: dữ liệu theo định dạng [Models], [idOffset] cộng vào mã vật liệu (100 = thuộc quân cờ); [alt] = vẽ bằng vật liệu phụ. */
internal class MeshSrc(val data: FloatArray, val idOffset: Float = 0f, val cast: Boolean = true, val receive: Boolean = true, val alt: Boolean = false)

/** Lưới của một cảnh: [statics] luôn hiện (bàn, sàn); [dynamic] đặt mỗi khung qua [FilamentSceneView.Frame.place]. */
internal class SceneMeshes(val statics: List<MeshSrc>, val dynamic: List<MeshSrc?>)

/**
 * Cảnh bàn cờ 3D vẽ bằng Filament (Google, giấy phép Apache 2.0): vật liệu PBR, phản chiếu môi trường phòng chụp
 * (tạo trong code, không tệp ảnh), bóng đổ thật từ đèn chính, che sáng môi trường (SSAO), khử răng cưa. Vật liệu biên dịch
 * sẵn bằng matc trên CI (tệp .mat trong app/src/main/materials, ra assets/materials đuôi .filamat). Vẽ trên luồng giao diện
 * theo nhịp Choreographer, chỉ khi cần. Lớp con cho biết lưới ([buildMeshes]) và đặt quân, lớp phủ mỗi khung ([fill]).
 *
 * Cờ gỡ lỗi debug.playmind.gl3d: 16 = không dùng Filament, 32 = tắt MSAA/SSAO/bloom (bản nhẹ để thử máy ảo).
 */
@SuppressLint("ViewConstructor")
internal abstract class FilamentSceneView(ctx: Context, private val cam: Camera3D) : Board3DTouchView(ctx, cam), Choreographer.FrameCallback {

    /** Toàn bộ đối tượng Filament của một lần gắn vào cửa sổ. */
    internal class Res(val engine: Engine) {
        val renderer: Renderer = engine.createRenderer()
        val scene: Scene = engine.createScene()
        val view: View = engine.createView()
        val camEntity = EntityManager.get().create()
        val camera: Camera = engine.createCamera(camEntity)
        lateinit var litMat: Material
        lateinit var overMat: Material
        var altMat: Material? = null
        var swapChain: SwapChain? = null
        lateinit var ui: UiHelper
        val entities = ArrayList<Int>()
        val vbs = ArrayList<VertexBuffer>()
        val ibs = ArrayList<IndexBuffer>()
        val instances = ArrayList<MaterialInstance>()
        val textures = ArrayList<Texture>()
        var ibl: IndirectLight? = null
        var meshesReady = false
        /** Lưới động theo chỉ số của [SceneMeshes.dynamic]. */
        val meshes = ArrayList<Mesh?>()
        val cast = ArrayList<Boolean>()
        /** Các thực thể đã tạo cho từng lưới động (dùng lại giữa các khung). */
        val pool = ArrayList<ArrayList<Int>>()
        /** Bóng mờ (vật liệu phủ trong suốt) của từng lưới động. */
        val ghostPool = ArrayList<ArrayList<Pair<Int, MaterialInstance>>>()
        val overlayPool = ArrayList<Pair<Int, MaterialInstance>>()
        lateinit var quad: Mesh
        val inScene = HashSet<Int>()
    }

    internal class Mesh(val vb: VertexBuffer, val ib: IndexBuffer, val count: Int, val box: Box)

    private var res: Res? = null
    private var dirty = true
    private var running = false
    private val dbg = gl3dDebugFlags()

    /** Dựng lưới (gọi trên luồng phụ). */
    protected abstract fun buildMeshes(): SceneMeshes

    /** Đặt quân, lớp phủ cho khung hiện tại (luồng giao diện). */
    protected abstract fun fill(f: Frame)

    /** Tên vật liệu có chiếu sáng (assets/materials/<tên>.filamat) dùng cho bàn và quân. */
    protected open val litMaterialName: String get() = "chess"

    /** Gán tham số (ảnh mặt bàn, bản đồ chữ...) cho vật liệu sau khi nạp; ảnh tạo ra phải thêm vào [textures] để dọn. */
    protected open fun prepareMaterial(engine: Engine, mi: MaterialInstance, textures: MutableList<Texture>) {}

    /** Vật liệu phụ (ví dụ kính trong suốt) cho các lưới tĩnh có [MeshSrc.alt]; null = không có. */
    protected open val altMaterialName: String? get() = null

    /** Gán tham số cho vật liệu phụ sau khi nạp (mỗi lần gắn vào cửa sổ). */
    protected open fun prepareAlt(engine: Engine, mi: MaterialInstance, textures: MutableList<Texture>) {}

    /** Độ mạnh hiệu ứng tỏa sáng (bloom). */
    protected open val bloomStrength: Float get() = 0.05f

    /** Đưa ảnh [bmp] (ARGB_8888) lên GPU thành texture có mipmap; [srgb] = ảnh màu (không phải mặt nạ). */
    protected fun bitmapTexture(engine: Engine, bmp: android.graphics.Bitmap, srgb: Boolean): Texture {
        val w = bmp.width; val h = bmp.height
        val levels = 32 - Integer.numberOfLeadingZeros(max(w, h))
        val tex = Texture.Builder().width(w).height(h).levels(levels).sampler(Texture.Sampler.SAMPLER_2D)
            .usage(Texture.Usage.DEFAULT or Texture.Usage.GEN_MIPMAPPABLE)   // thiếu cờ này generateMipmaps lỗi
            .format(if (srgb) Texture.InternalFormat.SRGB8_A8 else Texture.InternalFormat.RGBA8).build(engine)
        val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        bmp.copyPixelsToBuffer(buf); buf.flip()
        tex.setImage(engine, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
        tex.generateMipmaps(engine)
        return tex
    }

    override fun redraw() { dirty = true }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setup()
        running = true; dirty = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
        teardown()
    }

    // ───────────── Khởi tạo ─────────────

    /**
     * Tạo engine; ném lỗi nếu Filament không chạy được (bên gọi chuyển sang bộ vẽ khác). Gọi ngay sau khi tạo view
     * (không gọi trong khởi tạo lớp cha vì [buildMeshes] của lớp con chưa sẵn sàng), và lại khi gắn vào cửa sổ.
     */
    fun setup() {
        if (res != null) return
        val engine = Engine.Builder().backend(Engine.Backend.OPENGL).featureLevel(Engine.FeatureLevel.FEATURE_LEVEL_1).build()
        val r = Res(engine)
        try {
            r.view.setScene(r.scene); r.view.setCamera(r.camera)
            r.camera.setExposure(1f)
            r.renderer.setClearOptions(Renderer.ClearOptions().apply { setClearColor(0.80, 0.80, 0.81, 1.0); clear = true })
            val light = dbg and 32 != 0
            r.view.setPostProcessingEnabled(true)
            // không dùng FXAA: MSAA 4x đã khử răng cưa; shader fxaa không biên dịch được trên GPU phần mềm (swiftshader)
            // và Filament dừng cả app (Postcondition panic) thay vì báo lỗi
            r.view.setAntiAliasing(View.AntiAliasing.NONE)
            r.view.setColorGrading(ColorGrading.Builder().toneMapper(ToneMapper.PBRNeutral()).build(engine))
            r.view.setShadowType(View.ShadowType.PCF)
            if (!light) {
                r.view.setMultiSampleAntiAliasingOptions(View.MultiSampleAntiAliasingOptions().apply { enabled = true; sampleCount = 4 })
                r.view.setAmbientOcclusionOptions(View.AmbientOcclusionOptions().apply { enabled = true; radius = 0.22f; intensity = 1.1f; power = 1.2f })
                r.view.setBloomOptions(View.BloomOptions().apply { enabled = true; strength = bloomStrength })
            }
            r.litMat = loadMaterial(engine, litMaterialName)
            prepareMaterial(engine, r.litMat.defaultInstance, r.textures)
            altMaterialName?.let { r.altMat = loadMaterial(engine, it).also { m -> prepareAlt(engine, m.defaultInstance, r.textures) } }
            r.overMat = loadMaterial(engine, "overlay")
            setupLights(r)
            r.quad = quadMesh(r)
            r.ui = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
                renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: Surface) {
                        r.swapChain?.let { engine.destroySwapChain(it) }
                        r.swapChain = engine.createSwapChain(surface, swapChainFlags)
                        dirty = true
                    }
                    override fun onDetachedFromSurface() {
                        r.swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                        r.swapChain = null
                    }
                    override fun onResized(width: Int, height: Int) {
                        r.view.setViewport(Viewport(0, 0, width, height))
                        cam.resize(width, height)
                        dirty = true
                    }
                }
                // không khai báo đục (xem Chess3DSurface: BlueStacks crash khi view đục trong khung bo góc)
                isOpaque = false
                attachTo(this@FilamentSceneView)
            }
            res = r
        } catch (t: Throwable) {
            runCatching { engine.destroy() }
            throw t
        }
        // dựng lưới (vài trăm nghìn đỉnh) trên luồng phụ rồi đưa lên GPU ở luồng giao diện
        Thread({
            try {
                val sm = buildMeshes()
                val statics = sm.statics.map { it to convert(it.data, it.idOffset) }
                val dyn = sm.dynamic.map { s -> s?.let { it to convert(it.data, it.idOffset) } }
                post { if (res === r) runCatching { uploadMeshes(r, statics, dyn) }.onFailure { log3dError("đưa lưới lên GPU lỗi", it) } }
            } catch (t: Throwable) {
                log3dError("dựng lưới lỗi", t)
            }
        }, "PlayMind3D-mesh").start()
    }

    private fun teardown() {
        val r = res ?: return
        res = null
        val e = r.engine
        runCatching {
            r.ui.detach()
            for (ent in r.entities) { e.destroyEntity(ent); EntityManager.get().destroy(ent) }
            for (mi in r.instances) e.destroyMaterialInstance(mi)
            for (vb in r.vbs) e.destroyVertexBuffer(vb)
            for (ib in r.ibs) e.destroyIndexBuffer(ib)
            r.ibl?.let { e.destroyIndirectLight(it) }
            for (t in r.textures) e.destroyTexture(t)
            e.destroyMaterial(r.litMat); e.destroyMaterial(r.overMat); r.altMat?.let { e.destroyMaterial(it) }
            r.swapChain?.let { e.destroySwapChain(it) }
            e.destroyRenderer(r.renderer); e.destroyView(r.view); e.destroyScene(r.scene)
            e.destroyCameraComponent(r.camEntity); EntityManager.get().destroy(r.camEntity)
        }.onFailure { log3dError("dọn Filament lỗi", it) }
        runCatching { e.destroy() }
    }

    private fun loadMaterial(e: Engine, name: String): Material {
        val bytes = context.assets.open("materials/$name.filamat").use { it.readBytes() }
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes); buf.flip()
        return Material.Builder().payload(buf, buf.remaining()).build(e)
    }

    /** Đèn chính (đổ bóng) + ánh sáng môi trường phòng chụp. */
    private fun setupLights(r: Res) {
        val e = r.engine
        val sun = EntityManager.get().create(); r.entities += sun
        val d = floatArrayOf(0.45f, -0.80f, -0.40f); val l = sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2])
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.97f, 0.93f).intensity(2.4f)
            .direction(d[0] / l, d[1] / l, d[2] / l)
            .castShadows(true)
            .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 2048; shadowFar = 34f; normalBias = 0.6f })
            .build(e, sun)
        r.scene.addEntity(sun)

        val env = Studio.build()
        val tex = Texture.Builder().width(Studio.SIZE).height(Studio.SIZE).levels(env.size)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP).format(Texture.InternalFormat.R11F_G11F_B10F).build(e)
        r.textures += tex
        for ((lv, data) in env.withIndex()) {
            val n = max(1, Studio.SIZE shr lv)
            val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            buf.asFloatBuffer().put(data)
            tex.setImage(e, lv, 0, 0, 0, n, n, 6, Texture.PixelBufferDescriptor(buf, Texture.Format.RGB, Texture.Type.FLOAT))
        }
        val ibl = IndirectLight.Builder().reflections(tex).irradiance(2, Studio.irradianceSH()).intensity(1f).build(e)
        r.ibl = ibl
        r.scene.setIndirectLight(ibl)
    }

    // ───────────── Lưới ─────────────

    /** Dữ liệu đỉnh cho Filament: vị trí, khung tiếp tuyến (quaternion), uv0 = (x, z) gốc, uv1 = (y gốc, mã vật liệu), màu. */
    internal class MeshData(val bytes: ByteBuffer, val count: Int, val min: FloatArray, val max: FloatArray)

    private fun convert(src: FloatArray, idOffset: Float): MeshData {
        val d = fixWinding(src)
        val n = d.size / Models.STRIDE
        val out = ByteBuffer.allocateDirect(n * VSTRIDE).order(ByteOrder.nativeOrder())
        val f = out.asFloatBuffer()
        val mn = floatArrayOf(1e9f, 1e9f, 1e9f); val mx = floatArrayOf(-1e9f, -1e9f, -1e9f)
        val q = FloatArray(4)
        for (i in 0 until n) {
            val o = i * Models.STRIDE
            val x = d[o]; val y = d[o + 1]; val z = d[o + 2]
            tangentFrame(d[o + 3], d[o + 4], d[o + 5], q)
            f.put(x).put(y).put(z).put(q[0]).put(q[1]).put(q[2]).put(q[3]).put(x).put(z).put(y).put(d[o + 9] + idOffset)
                .put(d[o + 6]).put(d[o + 7]).put(d[o + 8]).put(1f)
            mn[0] = minOf(mn[0], x); mn[1] = minOf(mn[1], y); mn[2] = minOf(mn[2], z)
            mx[0] = maxOf(mx[0], x); mx[1] = maxOf(mx[1], y); mx[2] = maxOf(mx[2], z)
        }
        return MeshData(out, n, mn, mx)
    }

    /**
     * Filament bỏ mặt sau: đảo thứ tự đỉnh của tam giác nào có pháp tuyến hình học ngược với pháp tuyến đỉnh
     * (một số mặt tham số dựng theo chiều ngược). Trả về bản sao đã sửa.
     */
    private fun fixWinding(src: FloatArray): FloatArray {
        val d = src.copyOf(); val st = Models.STRIDE
        var t = 0
        while (t + 3 * st <= d.size) {
            val a = t; val b = t + st; val c = t + 2 * st
            val ux = d[b] - d[a]; val uy = d[b + 1] - d[a + 1]; val uz = d[b + 2] - d[a + 2]
            val vx = d[c] - d[a]; val vy = d[c + 1] - d[a + 1]; val vz = d[c + 2] - d[a + 2]
            val gx = uy * vz - uz * vy; val gy = uz * vx - ux * vz; val gz = ux * vy - uy * vx
            val nx = d[a + 3] + d[b + 3] + d[c + 3]; val ny = d[a + 4] + d[b + 4] + d[c + 4]; val nz = d[a + 5] + d[b + 5] + d[c + 5]
            if (gx * nx + gy * ny + gz * nz < 0) for (k in 0 until st) { val tmp = d[b + k]; d[b + k] = d[c + k]; d[c + k] = tmp }
            t += 3 * st
        }
        return d
    }

    /**
     * Quaternion của khung (t, b, n): tiếp tuyến t chạy vòng quanh trục đứng (hướng xước của bạc tiện tròn),
     * b = n × t. Đưa w về dương (Filament dùng dấu w cho hướng b).
     */
    private fun tangentFrame(nx: Float, ny: Float, nz: Float, q: FloatArray) {
        // t = normalize(up × n), up = (0, 1, 0) -> (nz, 0, -nx)
        var tx = nz; var ty = 0f; var tz = -nx
        var tl = sqrt(tx * tx + tz * tz)
        if (tl < 1e-4f) { tx = 1f; ty = 0f; tz = 0f; tl = 1f }
        tx /= tl; ty /= tl; tz /= tl
        // trực giao hóa với n
        val dn = tx * nx + ty * ny + tz * nz
        tx -= dn * nx; ty -= dn * ny; tz -= dn * nz
        tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-6f); tx /= tl; ty /= tl; tz /= tl
        val bx = ny * tz - nz * ty; val by = nz * tx - nx * tz; val bz = nx * ty - ny * tx
        // ma trận cột (t, b, n) -> quaternion
        val m00 = tx; val m10 = ty; val m20 = tz
        val m01 = bx; val m11 = by; val m21 = bz
        val m02 = nx; val m12 = ny; val m22 = nz
        val tr = m00 + m11 + m22
        var qx: Float; var qy: Float; var qz: Float; var qw: Float
        if (tr > 0) {
            val s = sqrt(tr + 1f) * 2f
            qw = 0.25f * s; qx = (m21 - m12) / s; qy = (m02 - m20) / s; qz = (m10 - m01) / s
        } else if (m00 > m11 && m00 > m22) {
            val s = sqrt(1f + m00 - m11 - m22) * 2f
            qw = (m21 - m12) / s; qx = 0.25f * s; qy = (m01 + m10) / s; qz = (m02 + m20) / s
        } else if (m11 > m22) {
            val s = sqrt(1f + m11 - m00 - m22) * 2f
            qw = (m02 - m20) / s; qx = (m01 + m10) / s; qy = 0.25f * s; qz = (m12 + m21) / s
        } else {
            val s = sqrt(1f + m22 - m00 - m11) * 2f
            qw = (m10 - m01) / s; qx = (m02 + m20) / s; qy = (m12 + m21) / s; qz = 0.25f * s
        }
        if (qw < 0) { qx = -qx; qy = -qy; qz = -qz; qw = -qw }
        val bias = 1f / 32767f
        if (qw < bias) { val k = sqrt(1f - bias * bias); qx *= k; qy *= k; qz *= k; qw = bias }
        val l = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
        q[0] = qx / l; q[1] = qy / l; q[2] = qz / l; q[3] = qw / l
    }

    private fun upload(r: Res, m: MeshData): Mesh {
        val e = r.engine
        val vb = VertexBuffer.Builder().bufferCount(1).vertexCount(m.count)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, VSTRIDE)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, VSTRIDE)
            .attribute(VertexBuffer.VertexAttribute.UV0, 0, VertexBuffer.AttributeType.FLOAT2, 28, VSTRIDE)
            .attribute(VertexBuffer.VertexAttribute.UV1, 0, VertexBuffer.AttributeType.FLOAT2, 36, VSTRIDE)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 44, VSTRIDE)
            .build(e)
        vb.setBufferAt(e, 0, m.bytes)
        val idx = ByteBuffer.allocateDirect(m.count * 4).order(ByteOrder.nativeOrder())
        val ib4 = idx.asIntBuffer(); for (i in 0 until m.count) ib4.put(i)
        val ib = IndexBuffer.Builder().indexCount(m.count).bufferType(IndexBuffer.Builder.IndexType.UINT).build(e)
        ib.setBuffer(e, idx)
        r.vbs += vb; r.ibs += ib
        val c = FloatArray(3) { (m.min[it] + m.max[it]) / 2 }; val h = FloatArray(3) { (m.max[it] - m.min[it]) / 2 + 0.01f }
        return Mesh(vb, ib, m.count, Box(c[0], c[1], c[2], h[0], h[1], h[2]))
    }

    private fun renderable(r: Res, mesh: Mesh, mi: MaterialInstance, cast: Boolean, receive: Boolean, priority: Int = 4): Int {
        val ent = EntityManager.get().create(); r.entities += ent
        RenderableManager.Builder(1).boundingBox(mesh.box)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, mesh.vb, mesh.ib, 0, mesh.count)
            .material(0, mi).castShadows(cast).receiveShadows(receive).priority(priority)
            .build(r.engine, ent)
        val tm = r.engine.transformManager
        if (!tm.hasComponent(ent)) tm.create(ent)
        return ent
    }

    private fun uploadMeshes(r: Res, statics: List<Pair<MeshSrc, MeshData>>, dyn: List<Pair<MeshSrc, MeshData>?>) {
        val mi = r.litMat.defaultInstance
        for ((s, d) in statics) r.scene.addEntity(renderable(r, upload(r, d), if (s.alt) r.altMat?.defaultInstance ?: mi else mi, s.cast, s.receive))
        for (p in dyn) {
            r.meshes += p?.let { upload(r, it.second) }
            r.cast += p?.first?.cast ?: true
            r.pool += ArrayList<Int>(); r.ghostPool += ArrayList<Pair<Int, MaterialInstance>>()
        }
        r.meshesReady = true
        dirty = true
    }

    /** Hình vuông nằm ngang (-1..1) cho lớp phủ ô (vị trí + uv0). */
    private fun quadMesh(r: Res): Mesh {
        val e = r.engine
        val v = floatArrayOf(-1f, 0f, -1f, -1f, -1f, 1f, 0f, -1f, 1f, -1f, 1f, 0f, 1f, 1f, 1f, -1f, 0f, 1f, -1f, 1f)
        val vbuf = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()); vbuf.asFloatBuffer().put(v)
        val vb = VertexBuffer.Builder().bufferCount(1).vertexCount(4)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 20)
            .attribute(VertexBuffer.VertexAttribute.UV0, 0, VertexBuffer.AttributeType.FLOAT2, 12, 20)
            .build(e)
        vb.setBufferAt(e, 0, vbuf)
        val idx = ByteBuffer.allocateDirect(6 * 2).order(ByteOrder.nativeOrder())
        idx.asShortBuffer().put(shortArrayOf(0, 2, 1, 0, 3, 2))
        val ib = IndexBuffer.Builder().indexCount(6).bufferType(IndexBuffer.Builder.IndexType.USHORT).build(e)
        ib.setBuffer(e, idx)
        r.vbs += vb; r.ibs += ib
        return Mesh(vb, ib, 6, Box(0f, 0f, 0f, 1f, 0.01f, 1f))
    }

    // ───────────── Mỗi khung ─────────────

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        val r = res ?: return
        val swap = r.swapChain ?: return
        if (!r.meshesReady) return
        if (!dirty && !cam.animating()) return
        try {
            update(r)
            if (r.renderer.beginFrame(swap, frameTimeNanos)) {
                r.renderer.render(r.view)
                r.renderer.endFrame()
                dirty = false
            }
        } catch (t: Throwable) {
            log3dError("khung Filament lỗi", t)
            running = false
        }
    }

    /** Ma trận dùng chung để lớp con dựng vị trí (được chép ngay khi gọi place / overlay / ghost). */
    protected val m = FloatArray(16)
    private val used = HashSet<Int>()
    private val frame = Frame()

    /** Ma trận dịch tới (x, y, z), xoay quanh trục đứng [rotY] độ, rồi co giãn (sx, sy, sz). */
    protected fun at(x: Float, y: Float, z: Float, rotY: Float = 0f, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): FloatArray {
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(m, 0, rotY, 0f, 1f, 0f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(m, 0, sx, sy, sz)
        return m
    }

    /** Các lệnh đặt vật thể cho một khung. */
    inner class Frame {
        private lateinit var r: Res
        private val next = IntArray(64)
        private val nextGhost = IntArray(64)
        private var k = 0

        internal fun begin(res: Res) {
            r = res; k = 0
            java.util.Arrays.fill(next, 0); java.util.Arrays.fill(nextGhost, 0)
        }

        /** Đặt một bản của lưới động [mesh] theo ma trận [mat]. */
        fun place(mesh: Int, mat: FloatArray) {
            val me = r.meshes.getOrNull(mesh) ?: return
            val pool = r.pool[mesh]
            if (next[mesh] >= pool.size) pool += renderable(r, me, r.litMat.defaultInstance, cast = r.cast[mesh], receive = true)
            val ent = pool[next[mesh]++]
            val tm = r.engine.transformManager
            tm.setTransform(tm.getInstance(ent), mat)
            used += ent
        }

        /** Bóng mờ một màu (không chiếu sáng, trong suốt) của lưới động [mesh], ví dụ tường xem trước. */
        fun ghost(mesh: Int, mat: FloatArray, red: Float, g: Float, b: Float, a: Float) {
            val me = r.meshes.getOrNull(mesh) ?: return
            val pool = r.ghostPool[mesh]
            if (nextGhost[mesh] >= pool.size) {
                val mi = r.overMat.createInstance(); r.instances += mi
                pool += renderable(r, me, mi, cast = false, receive = false, priority = 6) to mi
            }
            val (ent, mi) = pool[nextGhost[mesh]++]
            mi.setParameter("tint", red, g, b, a); mi.setParameter("shape", 0f)
            val tm = r.engine.transformManager
            tm.setTransform(tm.getInstance(ent), mat)
            used += ent
        }

        /**
         * Lớp phủ phẳng (hình vuông -1..1 theo ma trận [mat]). Hình dạng: 0 phủ kín, 1 chấm tròn, 2 vòng, 3 quầng mờ, 4 viền vuông.
         */
        fun overlay(mat: FloatArray, shape: Float, red: Float, g: Float, b: Float, a: Float) {
            if (k >= r.overlayPool.size) {
                val mi = r.overMat.createInstance(); r.instances += mi
                r.overlayPool += renderable(r, r.quad, mi, cast = false, receive = false, priority = 7) to mi
            }
            val (ent, mi) = r.overlayPool[k++]
            mi.setParameter("tint", red, g, b, a)
            mi.setParameter("shape", shape)
            val tm = r.engine.transformManager
            tm.setTransform(tm.getInstance(ent), mat)
            used += ent
        }
    }

    private fun update(r: Res) {
        cam.setupCamera()
        r.camera.setProjection(cam.fov().toDouble(), cam.aspectRatio().toDouble(), Board3DLogic.NEAR.toDouble(), Board3DLogic.FAR.toDouble(), Camera.Fov.VERTICAL)
        r.camera.lookAt(cam.eyeX().toDouble(), cam.eyeY().toDouble(), cam.eyeZ().toDouble(), 0.0, cam.targetY.toDouble(), 0.0, 0.0, 1.0, 0.0)
        used.clear()
        frame.begin(r)
        fill(frame)
        // đồng bộ cảnh: thêm thực thể đang dùng, gỡ thực thể thừa
        for (ent in used) if (r.inScene.add(ent)) r.scene.addEntity(ent)
        val it = r.inScene.iterator()
        while (it.hasNext()) { val ent = it.next(); if (ent !in used) { r.scene.remove(ent); it.remove() } }
    }

    companion object {
        private const val TAG = "PlayMind3D"
        private const val VSTRIDE = 60
        @Volatile private var initState = 0   // 0 chưa thử, 1 được, -1 lỗi

        /** Máy có OpenGL ES 3, có vật liệu đã biên dịch và nạp được thư viện Filament. */
        fun supported(ctx: Context, material: String = "chess"): Boolean {
            if (gl3dDebugFlags() and 16 != 0) return false
            // máy ảo Android (ranchu / goldfish, GPU phần mềm): shader hậu kỳ của Filament có thể lỗi native làm chết app
            if (android.os.Build.HARDWARE.let { it == "ranchu" || it == "goldfish" }) return false
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            if (am.deviceConfigurationInfo.reqGlEsVersion < 0x30000) return false
            val mats = runCatching { ctx.assets.list("materials")?.toList() ?: emptyList() }.getOrDefault(emptyList())
            if ("chess.filamat" !in mats || "overlay.filamat" !in mats || "$material.filamat" !in mats) return false
            if (initState == 0) initState = if (runCatching { Filament.init() }.isSuccess) 1 else -1
            return initState == 1
        }
    }
}

/**
 * Môi trường phòng chụp (giống ảnh mẫu: phòng sáng xám, hộp đèn mềm) tạo bằng hàm, dựng thành cubemap phản chiếu
 * nhiều mức mờ (mức càng cao càng nhòe, ứng với bề mặt càng nhám) và hệ số cầu điều hòa cho ánh sáng khuếch tán.
 */
private object Studio {
    const val SIZE = 128
    private val LEVELS = 8

    private class Softbox(x: Float, y: Float, z: Float, val radius: Float, val r: Float, val g: Float, val b: Float) {
        val dx: Float; val dy: Float; val dz: Float
        init { val l = sqrt(x * x + y * y + z * z); dx = x / l; dy = y / l; dz = z / l }
    }

    private val boxes = listOf(
        Softbox(-0.5f, 0.75f, 0.45f, 0.34f, 7.0f, 7.0f, 7.0f),      // đèn chính phía trước-trái
        Softbox(0.75f, 0.45f, -0.25f, 0.28f, 3.6f, 3.45f, 3.2f),     // đèn phụ ấm bên phải
        Softbox(0.15f, 0.55f, -0.85f, 0.24f, 2.8f, 2.8f, 2.9f),      // đèn viền phía sau
        Softbox(0f, 1f, 0f, 0.42f, 1.6f, 1.6f, 1.7f),               // trần sáng
    )

    private fun ss(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /** Độ sáng (tuyến tính) theo hướng (x, y, z) đã chuẩn hóa, nhòe góc [blur] (radian). */
    fun radiance(x: Float, y: Float, z: Float, blur: Float, out: FloatArray) {
        val wb = blur * 0.6f
        // sàn xám tối -> tường sáng -> trần hơi xanh xám
        val a = ss(-0.30f - wb, 0.08f + wb, y)
        var r = 0.12f + (0.62f - 0.12f) * a; var g = 0.12f + (0.62f - 0.12f) * a; var b = 0.13f + (0.64f - 0.13f) * a
        val c = ss(0.50f - wb, 0.95f + wb, y)
        r += (0.55f - r) * c; g += (0.57f - g) * c; b += (0.60f - b) * c
        for (bx in boxes) {
            val d = (x * bx.dx + y * bx.dy + z * bx.dz).coerceIn(-1f, 1f)
            val th = acos(d)
            val f = 1f - ss(bx.radius - blur, bx.radius + blur + 0.03f, th)
            if (f <= 0f) continue
            val k = f * (bx.radius * bx.radius) / ((bx.radius + blur) * (bx.radius + blur))
            r += bx.r * k; g += bx.g * k; b += bx.b * k
        }
        out[0] = r; out[1] = g; out[2] = b
    }

    /** Hướng của điểm ảnh (i, j) trên mặt [face] theo quy ước cubemap OpenGL. */
    private fun dir(face: Int, i: Int, j: Int, n: Int, o: FloatArray) {
        val s = 2f * (i + 0.5f) / n - 1f; val t = 2f * (j + 0.5f) / n - 1f
        when (face) {
            0 -> { o[0] = 1f; o[1] = -t; o[2] = -s }
            1 -> { o[0] = -1f; o[1] = -t; o[2] = s }
            2 -> { o[0] = s; o[1] = 1f; o[2] = t }
            3 -> { o[0] = s; o[1] = -1f; o[2] = -t }
            4 -> { o[0] = s; o[1] = -t; o[2] = 1f }
            else -> { o[0] = -s; o[1] = -t; o[2] = -1f }
        }
        val l = sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2]); o[0] /= l; o[1] /= l; o[2] /= l
    }

    /** Các mức mipmap của cubemap (mỗi mức 6 mặt liên tiếp, RGB float). */
    fun build(): List<FloatArray> {
        val out = ArrayList<FloatArray>()
        val d = FloatArray(3); val c = FloatArray(3)
        for (lv in 0 until LEVELS) {
            val n = max(1, SIZE shr lv)
            // Filament chọn mức theo độ nhám cảm nhận: lod / (levels-1) = pr * (2 - pr)
            val x = lv.toFloat() / (LEVELS - 1)
            val pr = 1f - sqrt((1f - x).coerceAtLeast(0f))
            val blur = 1.5f * pr * pr + 0.6f / n
            val data = FloatArray(n * n * 6 * 3)
            var p = 0
            for (face in 0 until 6) for (j in 0 until n) for (i in 0 until n) {
                dir(face, i, j, n, d); radiance(d[0], d[1], d[2], blur, c)
                data[p++] = c[0]; data[p++] = c[1]; data[p++] = c[2]
            }
            out += data
        }
        return out
    }

    /**
     * Hệ số cầu điều hòa 2 bậc (4 hệ số × RGB) cho ánh sáng khuếch tán, theo dạng shader Filament:
     * E(n)/π ≈ sh0 + sh1·n.y + sh2·n.z + sh3·n.x. Khớp bình phương tối thiểu với tích phân cosin của môi trường.
     */
    fun irradianceSH(): FloatArray {
        val m = 900
        val dirs = Array(m) { k ->      // điểm Fibonacci đều trên mặt cầu
            val y = 1f - 2f * (k + 0.5f) / m; val rr = sqrt(1f - y * y); val phi = (k * PI * (3 - sqrt(5.0))).toFloat()
            floatArrayOf(rr * kotlin.math.cos(phi), y, rr * kotlin.math.sin(phi))
        }
        val c = FloatArray(3)
        val rad = Array(m) { k -> radiance(dirs[k][0], dirs[k][1], dirs[k][2], 0.35f, c); c.copyOf() }
        // ma trận chuẩn tắc 4x4 và vế phải cho từng kênh
        val ata = Array(4) { DoubleArray(4) }; val atb = Array(3) { DoubleArray(4) }
        for (nrm in dirs) {
            val e = DoubleArray(3)
            for (k in 0 until m) {
                val cos = nrm[0] * dirs[k][0] + nrm[1] * dirs[k][1] + nrm[2] * dirs[k][2]
                if (cos > 0) for (ch in 0..2) e[ch] += rad[k][ch] * cos
            }
            for (ch in 0..2) e[ch] *= 4.0 / m      // (1/π) ∫ L cos dω với dω = 4π/m
            val basis = doubleArrayOf(1.0, nrm[1].toDouble(), nrm[2].toDouble(), nrm[0].toDouble())
            for (i in 0..3) { for (j in 0..3) ata[i][j] += basis[i] * basis[j]; for (ch in 0..2) atb[ch][i] += basis[i] * e[ch] }
        }
        val res = FloatArray(12)
        for (ch in 0..2) {
            val x = solve4(ata.map { it.copyOf() }.toTypedArray(), atb[ch].copyOf())
            for (i in 0..3) res[i * 3 + ch] = x[i].toFloat()
        }
        return res
    }

    /** Giải hệ 4x4 bằng khử Gauss. */
    private fun solve4(a: Array<DoubleArray>, b: DoubleArray): DoubleArray {
        val n = 4
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (abs(a[r][col]) > abs(a[piv][col])) piv = r
            val t = a[col]; a[col] = a[piv]; a[piv] = t; val tb = b[col]; b[col] = b[piv]; b[piv] = tb
            for (r in 0 until n) if (r != col) {
                val f = a[r][col] / a[col][col]
                for (k in col until n) a[r][k] -= f * a[col][k]
                b[r] -= f * b[col]
            }
        }
        return DoubleArray(n) { b[it] / a[it][it] }
    }
}
