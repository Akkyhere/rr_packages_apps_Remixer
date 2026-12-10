/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.resurrection.settings.screenoff

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.util.SparseArray
import com.android.internal.rr.ScreenOffShaders
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

internal class ScreenOffGl(context: Context) {

    class Frame(
        val source: Int,
        val style: Int,
        val t: Float,
        val seed: Float,
        val anchorX: Float,
        val anchorY: Float,
    )

    private class Program(val id: Int) {
        val pos = GLES20.glGetAttribLocation(id, "a_pos")
        val uv = GLES20.glGetAttribLocation(id, "a_uv")
        val proj = GLES20.glGetUniformLocation(id, "u_proj")
        val tex = GLES20.glGetUniformLocation(id, "u_tex")
        val u2t = GLES20.glGetUniformLocation(id, "u_u2t")
        val res = GLES20.glGetUniformLocation(id, "u_res")
        val time = GLES20.glGetUniformLocation(id, "u_t")
        val anchor = GLES20.glGetUniformLocation(id, "u_anchor")
        val accent = GLES20.glGetUniformLocation(id, "u_accent")
        val seed = GLES20.glGetUniformLocation(id, "u_seed")
    }

    private val thread = HandlerThread("ScreenOffGl")
    private val handler: Handler
    private val main = Handler(Looper.getMainLooper())
    private val accent = ScreenOffShaders.accent(context)
    private val pending = arrayOfNulls<Frame>(TARGETS)
    private val drains = Array(TARGETS) { target -> Runnable { drain(target) } }
    @Volatile private var released = false

    private var display = EGL14.EGL_NO_DISPLAY
    private var eglContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var pbuffer = EGL14.EGL_NO_SURFACE
    private var current = EGL14.EGL_NO_SURFACE
    private var ready = false
    private val surfaces = Array<EGLSurface>(TARGETS) { EGL14.EGL_NO_SURFACE }
    private val textures = IntArray(SOURCES)
    private val programs = SparseArray<Program?>()
    private val quad = floats(-1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f)
    private val uvs = floats(0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f)
    private var vertex = 0
    private var fbo = 0
    private var fboTexture = 0
    private var fboWidth = 0
    private var fboHeight = 0
    private var pixels: ByteBuffer? = null

    init {
        thread.start()
        handler = Handler(thread.looper)
        handler.post { start() }
    }

    fun source(source: Int, bitmap: Bitmap, recycle: Boolean) {
        val posted = post {
            upload(source, bitmap)
            if (recycle) bitmap.recycle()
        }
        if (!posted && recycle) bitmap.recycle()
    }

    fun attach(target: Int, texture: SurfaceTexture) {
        post {
            drop(target)
            if (ready) {
                surfaces[target] =
                    try {
                        EGL14.eglCreateWindowSurface(
                            display,
                            config,
                            texture,
                            intArrayOf(EGL14.EGL_NONE),
                            0,
                        )
                    } catch (e: RuntimeException) {
                        Log.w(TAG, "No window surface", e)
                        EGL14.EGL_NO_SURFACE
                    }
            }
        }
    }

    fun detach(target: Int, texture: SurfaceTexture) {
        val posted =
            handler.post {
                synchronized(pending) { pending[target] = null }
                drop(target)
                texture.release()
            }
        if (!posted) texture.release()
    }

    fun frame(target: Int, frame: Frame) {
        if (released) return
        val idle: Boolean
        synchronized(pending) {
            idle = pending[target] == null
            pending[target] = frame
        }
        if (idle) handler.post(drains[target])
    }

    fun thumbnails(frames: List<Frame>, width: Int, height: Int, done: (Frame, Bitmap) -> Unit) {
        thumbnail(frames, 0, width, height, done)
    }

    private fun thumbnail(
        frames: List<Frame>,
        at: Int,
        width: Int,
        height: Int,
        done: (Frame, Bitmap) -> Unit,
    ) {
        if (at >= frames.size) return
        post {
            val frame = frames[at]
            val bitmap = capture(frame, width, height)
            if (bitmap != null) main.post { done(frame, bitmap) }
            thumbnail(frames, at + 1, width, height, done)
        }
    }

    fun release() {
        if (released) return
        released = true
        handler.post {
            ready = false
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    display,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT,
                )
                current = EGL14.EGL_NO_SURFACE
                for (i in surfaces.indices) {
                    if (surfaces[i] != EGL14.EGL_NO_SURFACE) {
                        EGL14.eglDestroySurface(display, surfaces[i])
                    }
                    surfaces[i] = EGL14.EGL_NO_SURFACE
                }
                if (pbuffer != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, pbuffer)
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(display, eglContext)
                }
                EGL14.eglReleaseThread()
            }
            thread.quitSafely()
        }
    }

    private fun post(job: () -> Unit): Boolean = !released && handler.post { if (!released) job() }

    private fun start() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (
            display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)
        ) {
            return
        }
        val wanted =
            intArrayOf(
                EGL14.EGL_RED_SIZE,
                8,
                EGL14.EGL_GREEN_SIZE,
                8,
                EGL14.EGL_BLUE_SIZE,
                8,
                EGL14.EGL_ALPHA_SIZE,
                8,
                EGL14.EGL_RENDERABLE_TYPE,
                EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE,
                EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        if (!EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0) || count[0] < 1) {
            return
        }
        config = configs[0]
        eglContext =
            EGL14.eglCreateContext(
                display,
                config,
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                0,
            )
        pbuffer =
            EGL14.eglCreatePbufferSurface(
                display,
                config,
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
                0,
            )
        if (eglContext == EGL14.EGL_NO_CONTEXT || pbuffer == EGL14.EGL_NO_SURFACE) return
        ready = use(pbuffer)
    }

    private fun use(surface: EGLSurface): Boolean {
        if (surface == current) return true
        if (!EGL14.eglMakeCurrent(display, surface, surface, eglContext)) return false
        current = surface
        return true
    }

    private fun drop(target: Int) {
        val surface = surfaces[target]
        if (surface == EGL14.EGL_NO_SURFACE) return
        surfaces[target] = EGL14.EGL_NO_SURFACE
        if (surface == current) use(pbuffer)
        EGL14.eglDestroySurface(display, surface)
    }

    private fun upload(source: Int, bitmap: Bitmap) {
        if (!ready || !use(pbuffer) || bitmap.isRecycled) return
        if (textures[source] == 0) {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            textures[source] = ids[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[source])
        clamp()
        try {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No texture", e)
        }
    }

    private fun clamp() {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE,
        )
    }

    private fun drain(target: Int) {
        val frame: Frame?
        synchronized(pending) {
            frame = pending[target]
            pending[target] = null
        }
        val surface = surfaces[target]
        if (frame == null || !ready || surface == EGL14.EGL_NO_SURFACE || !use(surface)) return
        val size = IntArray(2)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 1)
        paint(frame, size[0], size[1], UPRIGHT)
        EGL14.eglSwapBuffers(display, surface)
    }

    private fun capture(frame: Frame, width: Int, height: Int): Bitmap? {
        if (!ready || !use(pbuffer) || !offscreen(width, height)) return null
        val buffer = pixels ?: return null
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        paint(frame, width, height, FLIPPED)
        buffer.rewind()
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        buffer.rewind()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsFromBuffer(buffer)
        return bitmap
    }

    private fun offscreen(width: Int, height: Int): Boolean {
        if (fbo != 0 && fboWidth == width && fboHeight == height) return true
        val ids = IntArray(1)
        if (fbo == 0) {
            GLES20.glGenFramebuffers(1, ids, 0)
            fbo = ids[0]
            GLES20.glGenTextures(1, ids, 0)
            fboTexture = ids[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexture)
        clamp()
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_RGBA,
            width,
            height,
            0,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            null,
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER,
            GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D,
            fboTexture,
            0,
        )
        val complete =
            GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        fboWidth = if (complete) width else 0
        fboHeight = if (complete) height else 0
        pixels =
            if (complete) {
                ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            } else {
                null
            }
        return complete
    }

    private fun paint(frame: Frame, width: Int, height: Int, proj: FloatArray) {
        GLES20.glViewport(0, 0, width, height)
        val program = program(frame.style)
        val texture = textures[frame.source]
        if (program == null || texture == 0) {
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            return
        }
        GLES20.glUseProgram(program.id)
        GLES20.glUniformMatrix4fv(program.proj, 1, false, proj, 0)
        GLES20.glUniformMatrix4fv(program.u2t, 1, false, TOP_DOWN, 0)
        GLES20.glUniform2f(program.res, width.toFloat(), height.toFloat())
        GLES20.glUniform1f(program.time, frame.t)
        GLES20.glUniform2f(program.anchor, frame.anchorX, frame.anchorY)
        GLES20.glUniform3f(program.accent, accent[0], accent[1], accent[2])
        GLES20.glUniform1f(program.seed, frame.seed)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(program.tex, 0)
        quad.position(0)
        uvs.position(0)
        GLES20.glEnableVertexAttribArray(program.pos)
        GLES20.glVertexAttribPointer(program.pos, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glEnableVertexAttribArray(program.uv)
        GLES20.glVertexAttribPointer(program.uv, 2, GLES20.GL_FLOAT, false, 0, uvs)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, 4)
        GLES20.glDisableVertexAttribArray(program.pos)
        GLES20.glDisableVertexAttribArray(program.uv)
    }

    private fun program(style: Int): Program? {
        val at = programs.indexOfKey(style)
        if (at >= 0) return programs.valueAt(at)
        val built = build(style)
        programs.put(style, built)
        return built
    }

    private fun build(style: Int): Program? {
        val source =
            when {
                ScreenOffShaders.isStyle(style) -> ScreenOffShaders.fragment(style, false)
                style >= 0 && style < UpstreamShaders.COUNT ->
                    ScreenOffShaders.compose(UpstreamShaders.fx(style), false)
                else -> return null
            }
        if (vertex == 0) vertex = shader(GLES20.GL_VERTEX_SHADER, ScreenOffShaders.VERTEX)
        if (vertex == 0) return null
        val fragment = shader(GLES20.GL_FRAGMENT_SHADER, source)
        if (fragment == 0) return null
        val id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, vertex)
        GLES20.glAttachShader(id, fragment)
        GLES20.glLinkProgram(id)
        GLES20.glDeleteShader(fragment)
        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.w(TAG, "Style $style: " + GLES20.glGetProgramInfoLog(id))
            GLES20.glDeleteProgram(id)
            return null
        }
        return Program(id)
    }

    private fun shader(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.w(TAG, GLES20.glGetShaderInfoLog(id))
            GLES20.glDeleteShader(id)
            return 0
        }
        return id
    }

    companion object {
        const val MINI = 0
        const val FULL = 1
        const val SCENE = 0
        const val SHOT = 1

        private const val TAG = "ScreenOffGl"
        private const val TARGETS = 2
        private const val SOURCES = 2

        private val UPRIGHT =
            floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
        private val FLIPPED =
            floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
        private val TOP_DOWN =
            floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f)

        private fun floats(vararg values: Float): FloatBuffer {
            val buffer =
                ByteBuffer.allocateDirect(values.size * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
            buffer.put(values).position(0)
            return buffer
        }
    }
}
