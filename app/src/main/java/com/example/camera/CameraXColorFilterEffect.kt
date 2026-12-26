package com.example.camera

import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import androidx.camera.view.PreviewView
import androidx.core.util.Consumer
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure math utilities mapping 4x5 [PhotoFilter] color matrices into GLSL 4x4 matrix
 * + vec4 offset uniforms for real-time CameraX OpenGL surface rendering.
 */
object CameraXColorMatrixMath {

    fun toGlUniforms(
        filter: PhotoFilter,
        intensity: Float = 1f
    ): Pair<FloatArray, FloatArray> {
        val m = PhotoFilterProcessor.createMatrixValues(filter, intensity)
        // OpenGL mat4 expects column-major float[16]
        val mat4 = floatArrayOf(
            m[0], m[5], m[10], m[15],
            m[1], m[6], m[11], m[16],
            m[2], m[7], m[12], m[17],
            m[3], m[8], m[13], m[18]
        )
        // Android ColorMatrix offsets are in 0..255 channel space; normalize to 0..1 GLSL color space
        val offset = floatArrayOf(
            m[4] / 255f,
            m[9] / 255f,
            m[14] / 255f,
            m[19] / 255f
        )
        return mat4 to offset
    }

    fun isIdentity(filter: PhotoFilter, intensity: Float = 1f): Boolean {
        return filter == PhotoFilter.ORIGINAL || intensity <= 0.001f
    }
}

/**
 * CameraX [CameraEffect] targeting [CameraEffect.PREVIEW] backed by an OpenGL ES 2.0
 * [CameraFilterSurfaceProcessor] for real-time color grading of live camera frames.
 */
class CameraXColorFilterEffect(
    executor: Executor,
    val filterProcessor: CameraFilterSurfaceProcessor,
    errorListener: Consumer<Throwable>
) : CameraEffect(
    PREVIEW,
    executor,
    filterProcessor,
    errorListener
)

/**
 * Real-time OpenGL ES 2.0 [SurfaceProcessor] applying live [PhotoFilter] 4x5 color matrices
 * onto CameraX preview surfaces without restarting the camera session when filters change.
 */
class CameraFilterSurfaceProcessor : SurfaceProcessor {

    private val released = AtomicBoolean(false)
    private val glThread = HandlerThread("CameraXColorFilterGL").apply { start() }
    private val glHandler = Handler(glThread.looper)

    val executor: Executor = Executor { runnable ->
        if (!released.get()) {
            glHandler.post(runnable)
        }
    }

    @Volatile
    var activeFilter: PhotoFilter = PhotoFilter.ORIGINAL
        private set

    @Volatile
    private var glColorMatrix: FloatArray = CameraXColorMatrixMath.toGlUniforms(PhotoFilter.ORIGINAL).first

    @Volatile
    private var glColorOffset: FloatArray = CameraXColorMatrixMath.toGlUniforms(PhotoFilter.ORIGINAL).second

    private var eglDisplay: EGLDisplay? = null
    private var eglContext: EGLContext? = null
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface? = null
    private var outputWindowSurface: EGLSurface? = null
    private var activeSurfaceOutput: SurfaceOutput? = null

    private var programId: Int = 0
    private var oesTextureId: Int = 0
    private var positionHandle: Int = -1
    private var texCoordHandle: Int = -1
    private var texMatrixHandle: Int = -1
    private var colorMatrixHandle: Int = -1
    private var colorOffsetHandle: Int = -1

    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null

    private val textureTransform = FloatArray(16)
    private val outputTransform = FloatArray(16)

    private val quadVertices: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_COORDS)
            position(0)
        }

    fun updateFilter(filter: PhotoFilter, intensity: Float = 1f) {
        activeFilter = filter
        val (mat4, offset) = CameraXColorMatrixMath.toGlUniforms(filter, intensity)
        glColorMatrix = mat4
        glColorOffset = offset
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (released.get()) {
            request.willNotProvideSurface()
            return
        }

        executor.execute {
            if (released.get()) {
                request.willNotProvideSurface()
                return@execute
            }
            if (!ensureGlInitialized()) {
                request.willNotProvideSurface()
                return@execute
            }

            releaseInputSurface()

            val texId = createExternalTexture()
            val surfaceTexture = SurfaceTexture(texId).apply {
                setDefaultBufferSize(request.resolution.width, request.resolution.height)
            }
            val surface = Surface(surfaceTexture)
            oesTextureId = texId
            inputSurfaceTexture = surfaceTexture
            inputSurface = surface

            surfaceTexture.setOnFrameAvailableListener({
                renderFrameIfReady()
            }, glHandler)

            request.provideSurface(surface, executor) {
                if (inputSurface === surface) {
                    releaseInputSurface()
                } else {
                    runCatching { surfaceTexture.setOnFrameAvailableListener(null) }
                    runCatching { surface.release() }
                    runCatching { surfaceTexture.release() }
                }
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (released.get()) {
            surfaceOutput.close()
            return
        }

        executor.execute {
            if (released.get() || !ensureGlInitialized()) {
                surfaceOutput.close()
                return@execute
            }

            releaseOutputSurface()

            val targetSurface = surfaceOutput.getSurface(executor) { event ->
                if (event.eventCode == SurfaceOutput.Event.EVENT_REQUEST_CLOSE) {
                    if (activeSurfaceOutput === surfaceOutput) {
                        releaseOutputSurface()
                    } else {
                        runCatching { surfaceOutput.close() }
                    }
                }
            }

            val display = eglDisplay
            val config = eglConfig
            if (display == null || display == EGL14.EGL_NO_DISPLAY || config == null) {
                surfaceOutput.close()
                return@execute
            }

            val windowSurface = EGL14.eglCreateWindowSurface(
                display,
                config,
                targetSurface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            if (windowSurface == null || windowSurface == EGL14.EGL_NO_SURFACE) {
                surfaceOutput.close()
                return@execute
            }

            activeSurfaceOutput = surfaceOutput
            outputWindowSurface = windowSurface
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        glHandler.post {
            releaseInputSurface()
            releaseOutputSurface()
            releaseGlContext()
            glThread.quitSafely()
        }
    }

    private fun renderFrameIfReady() {
        if (released.get()) return
        val st = inputSurfaceTexture ?: return
        val out = activeSurfaceOutput
        val display = eglDisplay
        val context = eglContext
        val windowSurface = outputWindowSurface
        if (out == null || display == null || context == null ||
            windowSurface == null || windowSurface == EGL14.EGL_NO_SURFACE
        ) {
            runCatching { st.updateTexImage() }
            return
        }

        runCatching {
            EGL14.eglMakeCurrent(display, windowSurface, windowSurface, context)
            st.updateTexImage()
            st.getTransformMatrix(textureTransform)
            out.updateTransformMatrix(outputTransform, textureTransform)

            val width = out.size.width.coerceAtLeast(1)
            val height = out.size.height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(programId)

            quadVertices.position(0)
            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 16, quadVertices)

            quadVertices.position(2)
            GLES20.glEnableVertexAttribArray(texCoordHandle)
            GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 16, quadVertices)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)

            GLES20.glUniformMatrix4fv(texMatrixHandle, 1, false, outputTransform, 0)
            GLES20.glUniformMatrix4fv(colorMatrixHandle, 1, false, glColorMatrix, 0)
            GLES20.glUniform4fv(colorOffsetHandle, 1, glColorOffset, 0)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(positionHandle)
            GLES20.glDisableVertexAttribArray(texCoordHandle)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)

            EGLExt.eglPresentationTimeANDROID(display, windowSurface, st.timestamp)
            EGL14.eglSwapBuffers(display, windowSurface)
        }
    }

    private fun ensureGlInitialized(): Boolean {
        if (eglContext != null && eglContext != EGL14.EGL_NO_CONTEXT && programId != 0) {
            return true
        }

        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == null || display == EGL14.EGL_NO_DISPLAY) return false

        val versions = IntArray(2)
        if (!EGL14.eglInitialize(display, versions, 0, versions, 1)) return false

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        var chosen = EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0) &&
            numConfigs[0] > 0 && configs[0] != null

        if (!chosen) {
            val fallbackAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            chosen = EGL14.eglChooseConfig(display, fallbackAttribs, 0, configs, 0, 1, numConfigs, 0) &&
                numConfigs[0] > 0 && configs[0] != null
        }
        val config = configs[0] ?: return false

        val context = EGL14.eglCreateContext(
            display,
            config,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
            0
        )
        if (context == null || context == EGL14.EGL_NO_CONTEXT) return false

        val pbuffer = EGL14.eglCreatePbufferSurface(
            display,
            config,
            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
            0
        )
        if (pbuffer == null || pbuffer == EGL14.EGL_NO_SURFACE) return false

        if (!EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context)) return false

        val program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) return false

        eglDisplay = display
        eglConfig = config
        eglContext = context
        pbufferSurface = pbuffer
        programId = program
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        texCoordHandle = GLES20.glGetAttribLocation(program, "aTextureCoord")
        texMatrixHandle = GLES20.glGetUniformLocation(program, "uTexMatrix")
        colorMatrixHandle = GLES20.glGetUniformLocation(program, "uColorMatrix")
        colorOffsetHandle = GLES20.glGetUniformLocation(program, "uColorOffset")
        Matrix.setIdentityM(textureTransform, 0)
        Matrix.setIdentityM(outputTransform, 0)
        return true
    }

    private fun createExternalTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        val texId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        return texId
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        if (vs == 0) return 0
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linked[0] != GLES20.GL_TRUE) {
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] != GLES20.GL_TRUE) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun releaseInputSurface() {
        runCatching { inputSurfaceTexture?.setOnFrameAvailableListener(null) }
        runCatching { inputSurface?.release() }
        runCatching { inputSurfaceTexture?.release() }
        inputSurface = null
        inputSurfaceTexture = null
        val display = eglDisplay
        if (oesTextureId != 0 && display != null && display != EGL14.EGL_NO_DISPLAY) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0) }
        }
        oesTextureId = 0
    }

    private fun releaseOutputSurface() {
        val display = eglDisplay
        val windowSurface = outputWindowSurface
        val pbuffer = pbufferSurface
        val context = eglContext
        if (display != null && display != EGL14.EGL_NO_DISPLAY &&
            windowSurface != null && windowSurface != EGL14.EGL_NO_SURFACE
        ) {
            if (pbuffer != null && pbuffer != EGL14.EGL_NO_SURFACE && context != null) {
                runCatching { EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context) }
            }
            runCatching { EGL14.eglDestroySurface(display, windowSurface) }
        }
        outputWindowSurface = null
        runCatching { activeSurfaceOutput?.close() }
        activeSurfaceOutput = null
    }

    private fun releaseGlContext() {
        val display = eglDisplay
        if (display != null && display != EGL14.EGL_NO_DISPLAY) {
            runCatching {
                EGL14.eglMakeCurrent(
                    display,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
            }
            if (programId != 0) {
                runCatching { GLES20.glDeleteProgram(programId) }
            }
            val pbuffer = pbufferSurface
            if (pbuffer != null && pbuffer != EGL14.EGL_NO_SURFACE) {
                runCatching { EGL14.eglDestroySurface(display, pbuffer) }
            }
            val context = eglContext
            if (context != null && context != EGL14.EGL_NO_CONTEXT) {
                runCatching { EGL14.eglDestroyContext(display, context) }
            }
            runCatching { EGL14.eglTerminate(display) }
        }
        programId = 0
        pbufferSurface = null
        eglContext = null
        eglConfig = null
        eglDisplay = null
    }

    companion object {
        private const val EGL_RECORDABLE_ANDROID = 0x3142

        // Interleaved (x, y, u, v) triangle strip covering full NDC viewport
        private val QUAD_COORDS = floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f
        )

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            uniform mat4 uTexMatrix;
            varying vec2 vTextureCoord;
            void main() {
                gl_Position = aPosition;
                vTextureCoord = (uTexMatrix * aTextureCoord).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTextureCoord;
            uniform samplerExternalOES sTexture;
            uniform mat4 uColorMatrix;
            uniform vec4 uColorOffset;
            void main() {
                vec4 texColor = texture2D(sTexture, vTextureCoord);
                vec4 graded = clamp(uColorMatrix * texColor + uColorOffset, 0.0, 1.0);
                gl_FragColor = vec4(graded.rgb, texColor.a);
            }
        """
    }
}

/**
 * Applies a color filter onto [PreviewView] when the GL [CameraEffect] is not active
 * (e.g., on API 24-30 devices or emulators where SurfaceProcessor falls back to view rendering),
 * using Android 12+ [RenderEffect] or API 24-30 [TextureView] hardware layer paint.
 */
object CameraXPreviewFilterRenderer {

    private val appliedViewFilters = java.util.WeakHashMap<PreviewView, PhotoFilter>()

    internal fun appliedFallbackFilterFor(previewView: PreviewView): PhotoFilter? =
        appliedViewFilters[previewView]

    fun applyPreviewViewFilter(
        previewView: PreviewView,
        filter: PhotoFilter,
        intensity: Float = 1f,
        glEffectActive: Boolean
    ) {
        if (glEffectActive || CameraXColorMatrixMath.isIdentity(filter, intensity)) {
            clearPreviewViewFilter(previewView)
            return
        }

        val colorMatrix = PhotoFilterProcessor.createAndroidColorMatrix(filter, intensity)
        val colorFilter = ColorMatrixColorFilter(colorMatrix)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Api31RenderEffectHelper.applyColorFilter(previewView, colorFilter)
        } else {
            findTextureView(previewView)?.setLayerType(
                View.LAYER_TYPE_HARDWARE,
                Paint().apply { this.colorFilter = colorFilter }
            )
        }
        appliedViewFilters[previewView] = filter
    }

    fun clearPreviewViewFilter(previewView: PreviewView) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Api31RenderEffectHelper.clear(previewView)
        }
        findTextureView(previewView)?.setLayerType(View.LAYER_TYPE_NONE, null)
        appliedViewFilters.remove(previewView)
    }

    private fun findTextureView(view: View): TextureView? {
        if (view is TextureView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findTextureView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private object Api31RenderEffectHelper {
        fun applyColorFilter(view: View, filter: ColorMatrixColorFilter) {
            view.setRenderEffect(RenderEffect.createColorFilterEffect(filter))
        }

        fun clear(view: View) {
            view.setRenderEffect(null)
        }
    }
}
