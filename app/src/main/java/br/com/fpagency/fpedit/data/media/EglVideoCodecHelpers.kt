package br.com.fpagency.fpedit.data.media

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Codificador de vídeo H.264 baseado em EGL14 + MediaCodec Surface + MediaMuxer
 * com suporte a timestamps precisos (eglPresentationTimeANDROID) e faixa de áudio AAC opcional.
 */
internal class EglBitmapVideoEncoder(
    outputFile: File,
    width: Int,
    height: Int,
    fps: Int = 30,
    bitrateBps: Int = 8_000_000,
    private val orientationHint: Int = 0,
    private val hasAudioTrack: Boolean = false,
    private val audioSampleRate: Int = 44100,
    private val audioChannelCount: Int = 2,
    private val audioBitrateBps: Int = 128_000
) {
    val encodedWidth: Int = (width and 1.inv()).coerceAtLeast(16)
    val encodedHeight: Int = (height and 1.inv()).coerceAtLeast(16)

    private val videoEncoder: MediaCodec
    private val inputSurface: Surface
    private val audioEncoder: MediaCodec?
    private val muxer: MediaMuxer

    private var videoTrackIndex: Int = -1
    private var audioTrackIndex: Int = -1
    private var muxerStarted: Boolean = false
    private val expectedTracksCount: Int = if (hasAudioTrack) 2 else 1
    private val pendingVideoPackets = ArrayList<Pair<ByteBuffer, MediaCodec.BufferInfo>>()
    private val pendingAudioPackets = ArrayList<Pair<ByteBuffer, MediaCodec.BufferInfo>>()

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var programId: Int = 0
    private var texId: Int = 0
    private var posAttr: Int = -1
    private var texAttr: Int = -1
    private var samplerLoc: Int = -1

    private val vertexBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD_VERTICES).position(0) }

    private val texCoordBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_TEX_FLIPPED.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD_TEX_FLIPPED).position(0) }

    init {
        val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encodedWidth, encodedHeight).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceIn(15, 60))
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        inputSurface = videoEncoder.createInputSurface()
        videoEncoder.start()

        audioEncoder = if (hasAudioTrack) {
            val aFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                audioSampleRate,
                audioChannelCount
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, audioBitrateBps)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384 * audioChannelCount)
            }
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        } else {
            null
        }

        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).apply {
            if (orientationHint != 0) {
                setOrientationHint(orientationHint)
            }
        }

        initEgl()
    }

    private fun initEgl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val configAttrs = intArrayOf(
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
        EGL14.eglChooseConfig(eglDisplay, configAttrs, 0, configs, 0, 1, numConfigs, 0)
        val config = configs[0] ?: error("No EGLConfig for video encoder")

        val ctxAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)
        val surfaceAttrs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, inputSurface, surfaceAttrs, 0)
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)

        programId = createGlProgram(VERTEX_SHADER_2D, FRAGMENT_SHADER_2D)
        posAttr = GLES20.glGetAttribLocation(programId, "aPosition")
        texAttr = GLES20.glGetAttribLocation(programId, "aTexCoord")
        samplerLoc = GLES20.glGetUniformLocation(programId, "uTexture")

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        texId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    fun encodeFrame(bitmap: Bitmap, ptsUs: Long) {
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        GLES20.glViewport(0, 0, encodedWidth, encodedHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glUniform1i(samplerLoc, 0)

        vertexBuf.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)

        texCoordBuf.position(0)
        GLES20.glEnableVertexAttribArray(texAttr)
        GLES20.glVertexAttribPointer(texAttr, 2, GLES20.GL_FLOAT, false, 0, texCoordBuf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsUs * 1000L)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)

        drainVideoEncoder(endOfStream = false)
    }

    fun encodePcmAudio(pcmShorts: ShortArray) {
        val enc = audioEncoder ?: return
        val chunkShorts = 1024 * audioChannelCount
        var offset = 0
        var totalFramesWritten = 0L

        while (offset < pcmShorts.size) {
            val count = min(chunkShorts, pcmShorts.size - offset)
            val inIdx = enc.dequeueInputBuffer(10_000L)
            if (inIdx >= 0) {
                val buf = enc.getInputBuffer(inIdx)!!
                buf.clear()
                buf.order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count) {
                    buf.putShort(pcmShorts[offset + i])
                }
                val ptsUs = (totalFramesWritten * 1_000_000L) / audioSampleRate
                enc.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                offset += count
                totalFramesWritten += count / audioChannelCount
            }
            drainAudioEncoder(endOfStream = false)
        }

        // Sinaliza fim do áudio
        var queuedEos = false
        while (!queuedEos) {
            val inIdx = enc.dequeueInputBuffer(10_000L)
            if (inIdx >= 0) {
                val ptsUs = (totalFramesWritten * 1_000_000L) / audioSampleRate
                enc.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                queuedEos = true
            } else {
                drainAudioEncoder(endOfStream = false)
            }
        }
        drainAudioEncoder(endOfStream = true)
    }

    fun finish() {
        videoEncoder.signalEndOfInputStream()
        drainVideoEncoder(endOfStream = true)
    }

    private fun drainVideoEncoder(endOfStream: Boolean) {
        drainCodec(
            codec = videoEncoder,
            isVideo = true,
            endOfStream = endOfStream
        )
    }

    private fun drainAudioEncoder(endOfStream: Boolean) {
        val enc = audioEncoder ?: return
        drainCodec(
            codec = enc,
            isVideo = false,
            endOfStream = endOfStream
        )
    }

    private fun drainCodec(codec: MediaCodec, isVideo: Boolean, endOfStream: Boolean) {
        val info = MediaCodec.BufferInfo()
        val timeoutUs = if (endOfStream) 10_000L else 0L
        var eosRetries = 0
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(info, timeoutUs)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    if (++eosRetries > 40) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (isVideo) {
                        videoTrackIndex = muxer.addTrack(codec.outputFormat)
                    } else {
                        audioTrackIndex = muxer.addTrack(codec.outputFormat)
                    }
                    tryStartMuxer()
                }
                outIdx >= 0 -> {
                    val buf = codec.getOutputBuffer(outIdx)
                    if (buf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        if (!muxerStarted) {
                            val copy = ByteBuffer.allocateDirect(info.size)
                            copy.put(buf)
                            copy.flip()
                            val infoCopy = MediaCodec.BufferInfo().apply {
                                set(0, info.size, info.presentationTimeUs, info.flags)
                            }
                            if (isVideo) {
                                pendingVideoPackets.add(copy to infoCopy)
                            } else {
                                pendingAudioPackets.add(copy to infoCopy)
                            }
                        } else {
                            val trackIdx = if (isVideo) videoTrackIndex else audioTrackIndex
                            if (trackIdx >= 0) {
                                muxer.writeSampleData(trackIdx, buf, info)
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun tryStartMuxer() {
        if (muxerStarted) return
        val readyTracks = (if (videoTrackIndex >= 0) 1 else 0) + (if (audioTrackIndex >= 0) 1 else 0)
        if (readyTracks >= expectedTracksCount) {
            muxer.start()
            muxerStarted = true
            for ((buf, info) in pendingVideoPackets) {
                muxer.writeSampleData(videoTrackIndex, buf, info)
            }
            pendingVideoPackets.clear()
            for ((buf, info) in pendingAudioPackets) {
                muxer.writeSampleData(audioTrackIndex, buf, info)
            }
            pendingAudioPackets.clear()
        }
    }

    fun releaseQuietly() {
        runCatching {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                if (texId != 0) GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
                if (programId != 0) GLES20.glDeleteProgram(programId)
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE

        runCatching { videoEncoder.stop() }
        runCatching { videoEncoder.release() }
        runCatching { inputSurface.release() }
        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        runCatching { if (muxerStarted) muxer.stop() }
        runCatching { muxer.release() }
    }
}

/**
 * Superfície EGL offscreen + SurfaceTexture para ler quadros decodificados de MediaCodec
 * diretamente em Bitmaps RGBA na resolução desejada.
 */
internal class EglSurfaceTextureReader(
    val width: Int,
    val height: Int
) : SurfaceTexture.OnFrameAvailableListener {

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var oesTexId: Int = 0
    private var programId: Int = 0
    private var posAttr: Int = -1
    private var texAttr: Int = -1
    private var matrixLoc: Int = -1
    private var samplerLoc: Int = -1

    private val surfaceTexture: SurfaceTexture
    val surface: Surface
    private val frameSyncLock = Object()
    @Volatile
    private var frameAvailable: Boolean = false

    private val texMatrix = FloatArray(16)
    private val pixelBuf: ByteBuffer = ByteBuffer.allocateDirect(width * height * 4)
        .order(ByteOrder.nativeOrder())

    private val vertexBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD_VERTICES).position(0) }

    private val texCoordBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_TEX_STANDARD.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD_TEX_STANDARD).position(0) }

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val configAttrs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, configAttrs, 0, configs, 0, 1, numConfigs, 0)
        val config = configs[0] ?: error("No PBuffer EGLConfig")

        val ctxAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)
        val pbufAttrs = intArrayOf(EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, config, pbufAttrs, 0)
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        oesTexId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        programId = createGlProgram(VERTEX_SHADER_OES, FRAGMENT_SHADER_OES)
        posAttr = GLES20.glGetAttribLocation(programId, "aPosition")
        texAttr = GLES20.glGetAttribLocation(programId, "aTexCoord")
        matrixLoc = GLES20.glGetUniformLocation(programId, "uSTMatrix")
        samplerLoc = GLES20.glGetUniformLocation(programId, "uTexture")

        surfaceTexture = SurfaceTexture(oesTexId).apply {
            setDefaultBufferSize(width, height)
            setOnFrameAvailableListener(this@EglSurfaceTextureReader)
        }
        surface = Surface(surfaceTexture)
    }

    override fun onFrameAvailable(st: SurfaceTexture?) {
        synchronized(frameSyncLock) {
            frameAvailable = true
            frameSyncLock.notifyAll()
        }
    }

    fun awaitAndReadBitmap(): Bitmap? {
        synchronized(frameSyncLock) {
            val deadlineMs = System.currentTimeMillis() + 1500L
            while (!frameAvailable) {
                val rem = deadlineMs - System.currentTimeMillis()
                if (rem <= 0L) return null
                frameSyncLock.wait(rem)
            }
            frameAvailable = false
        }

        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(texMatrix)

        GLES20.glViewport(0, 0, width, height)
        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glUniform1i(samplerLoc, 0)
        GLES20.glUniformMatrix4fv(matrixLoc, 1, false, texMatrix, 0)

        vertexBuf.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)

        texCoordBuf.position(0)
        GLES20.glEnableVertexAttribArray(texAttr)
        GLES20.glVertexAttribPointer(texAttr, 2, GLES20.GL_FLOAT, false, 0, texCoordBuf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        pixelBuf.clear()
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuf)
        pixelBuf.rewind()

        val rawBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        rawBmp.copyPixelsFromBuffer(pixelBuf)
        // glReadPixels lê de baixo para cima -> inverte verticalmente
        val flipped = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val rowBytes = width * 4
        val srcArr = ByteArray(pixelBuf.capacity())
        pixelBuf.rewind()
        pixelBuf.get(srcArr)
        val flippedArr = ByteArray(srcArr.size)
        for (y in 0 until height) {
            System.arraycopy(srcArr, y * rowBytes, flippedArr, (height - 1 - y) * rowBytes, rowBytes)
        }
        rawBmp.recycle()
        flipped.copyPixelsFromBuffer(ByteBuffer.wrap(flippedArr))
        return flipped
    }

    fun releaseQuietly() {
        runCatching { surface.release() }
        runCatching { surfaceTexture.release() }
        runCatching {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                if (oesTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0)
                if (programId != 0) GLES20.glDeleteProgram(programId)
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }
}

internal fun fitDimensionMaxEdge(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
    val w = width.coerceAtLeast(16)
    val h = height.coerceAtLeast(16)
    val longest = max(w, h)
    val scale = if (longest > maxEdge) maxEdge.toFloat() / longest.toFloat() else 1.0f
    val outW = (((w * scale).toInt()) and 1.inv()).coerceAtLeast(16)
    val outH = (((h * scale).toInt()) and 1.inv()).coerceAtLeast(16)
    return outW to outH
}

private fun createGlProgram(vertexSrc: String, fragmentSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vs)
    GLES20.glAttachShader(program, fs)
    GLES20.glLinkProgram(program)
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return program
}

private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    return shader
}

private const val EGL_RECORDABLE_ANDROID = 0x3142

private val QUAD_VERTICES = floatArrayOf(
    -1f, -1f,
    1f, -1f,
    -1f, 1f,
    1f, 1f
)

private val QUAD_TEX_STANDARD = floatArrayOf(
    0f, 0f,
    1f, 0f,
    0f, 1f,
    1f, 1f
)

private val QUAD_TEX_FLIPPED = floatArrayOf(
    0f, 1f,
    1f, 1f,
    0f, 0f,
    1f, 0f
)

private const val VERTEX_SHADER_2D = """
    attribute vec4 aPosition;
    attribute vec2 aTexCoord;
    varying vec2 vTexCoord;
    void main() {
        gl_Position = aPosition;
        vTexCoord = aTexCoord;
    }
"""

private const val FRAGMENT_SHADER_2D = """
    precision mediump float;
    uniform sampler2D uTexture;
    varying vec2 vTexCoord;
    void main() {
        gl_FragColor = texture2D(uTexture, vTexCoord);
    }
"""

private const val VERTEX_SHADER_OES = """
    attribute vec4 aPosition;
    attribute vec2 aTexCoord;
    uniform mat4 uSTMatrix;
    varying vec2 vTexCoord;
    void main() {
        gl_Position = aPosition;
        vTexCoord = (uSTMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
    }
"""

private const val FRAGMENT_SHADER_OES = """
    #extension GL_OES_EGL_image_external : require
    precision mediump float;
    uniform samplerExternalOES uTexture;
    varying vec2 vTexCoord;
    void main() {
        gl_FragColor = texture2D(uTexture, vTexCoord);
    }
"""
