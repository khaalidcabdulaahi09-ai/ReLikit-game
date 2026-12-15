package com.relikit.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer : GLSurfaceView.Renderer {

    private class Mesh(val vbo: Int, val count: Int)

    private class Vehicle(
        val bike: Boolean,
        val alongZ: Boolean,
        val lane: Float,
        var pos: Float,
        val dir: Float,
        val speed: Float,
        val r: Float, val g: Float, val b: Float
    )

    private val PIF = Math.PI.toFloat()

    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var aColor = 0
    private var aMat = 0
    private var uVP = 0
    private var uModel = 0
    private var uCam = 0
    private var uLight = 0
    private var uFog = 0
    private var uTint = 0
    private var uMode = 0
    private var uTime = 0
    private var uTex0 = 0
    private var uTex1 = 0

    private var cityMesh: Mesh? = null
    private var cubeM: Mesh? = null
    private var sphM: Mesh? = null
    private var cylM: Mesh? = null
    private var skyM: Mesh? = null
    private var curVbo = -1

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val ident = FloatArray(16)
    private val tmp = FloatArray(16)
    private val base = FloatArray(16)
    private val base2 = FloatArray(16)

    // Player
    private var px = 4f
    private var pz = 28f
    private var py = 0.2f
    private var vy = 0f
    private var heading = PIF / 2f
    private var walkPhase = 0f
    private var moving = false

    private var lastNs = 0L
    private var time = 0f

    private val vehicles = ArrayList<Vehicle>()

    init {
        Matrix.setIdentityM(ident, 0)
        val cc = arrayOf(
            floatArrayOf(0.96f, 0.96f, 0.97f), floatArrayOf(0.96f, 0.96f, 0.97f),
            floatArrayOf(0.96f, 0.96f, 0.97f), floatArrayOf(0.72f, 0.74f, 0.78f),
            floatArrayOf(0.10f, 0.10f, 0.12f), floatArrayOf(0.75f, 0.10f, 0.10f),
            floatArrayOf(0.12f, 0.30f, 0.75f), floatArrayOf(0.95f, 0.75f, 0.12f)
        )
        for (n in 0 until 22) {
            val k = (n * 3) % 8 - 4
            val alongZ = n % 2 == 0
            val dir = if ((n / 2) % 2 == 0) 1f else -1f
            val off = if (n % 3 == 0) 6.2f else 2.6f
            val rc = (k + 0.5f) * CityBuilder.P
            val lane = if (alongZ) rc - dir * off else rc + dir * off
            val bike = n % 4 == 3
            val c = if (bike) floatArrayOf(0.85f, 0.10f, 0.10f) else cc[n % cc.size]
            vehicles.add(
                Vehicle(
                    bike, alongZ, lane, -330f + n * 30f, dir,
                    (if (bike) 13f else 9f) + (n % 4) * 1.5f, c[0], c[1], c[2]
                )
            )
        }
    }

    // ---------------------------------------------------------------- GL setup

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        program = makeProgram(VERT, FRAG)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        aMat = GLES20.glGetAttribLocation(program, "aMat")
        uVP = GLES20.glGetUniformLocation(program, "uVP")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uCam = GLES20.glGetUniformLocation(program, "uCam")
        uLight = GLES20.glGetUniformLocation(program, "uLight")
        uFog = GLES20.glGetUniformLocation(program, "uFog")
        uTint = GLES20.glGetUniformLocation(program, "uTint")
        uMode = GLES20.glGetUniformLocation(program, "uMode")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uTex0 = GLES20.glGetUniformLocation(program, "uTex0")
        uTex1 = GLES20.glGetUniformLocation(program, "uTex1")

        val city = CityBuilder.build()
        cityMesh = Mesh(upload(city.toArray()), city.vertexCount)

        val cube = MeshBuilder()
        cube.box(0f, -0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
        cubeM = Mesh(upload(cube.toArray()), cube.vertexCount)

        val sph = MeshBuilder()
        sph.sphere(0f, 0f, 0f, 1f, 1f, 1f, 10, 14, 1f, 1f, 1f, 0f)
        sphM = Mesh(upload(sph.toArray()), sph.vertexCount)

        val cyl = MeshBuilder()
        cyl.cyl(0f, -0.5f, 0f, 0.5f, 0.5f, 1f, 14, 1f, 1f, 1f, 0f, true, true)
        cylM = Mesh(upload(cyl.toArray()), cyl.vertexCount)

        val sky = MeshBuilder()
        sky.sphere(0f, 0f, 0f, 1f, 1f, 1f, 12, 20, 1f, 1f, 1f, 8f)
        skyM = Mesh(upload(sky.toArray()), sky.vertexCount)

        makeTexture(makeShirtLogo(), 0)
        makeTexture(makeBillboardTex(), 1)

        curVbo = -1
        lastNs = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = if (height < 1) 1 else height
        Matrix.perspectiveM(proj, 0, 60f, width.toFloat() / h.toFloat(), 0.5f, 700f)
    }

    private fun upload(arr: FloatArray): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val fb = ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(arr)
        fb.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, arr.size * 4, fb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return ids[0]
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e("ReLikit", "Shader error: " + GLES20.glGetShaderInfoLog(s))
        return s
    }

    private fun makeProgram(v: String, f: String): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, v))
        GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, f))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e("ReLikit", "Link error: " + GLES20.glGetProgramInfoLog(p))
        return p
    }

    // ---------------------------------------------------------------- textures

    private fun makeTexture(bmp: Bitmap, unit: Int) {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
    }

    private fun drawCrown(c: Canvas, p: Paint, cx: Float, cy: Float, w: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        val path = Path()
        path.moveTo(cx - w / 2f, cy + 0.35f * w)
        path.lineTo(cx - w / 2f, cy - 0.20f * w)
        path.lineTo(cx - w / 4f, cy + 0.05f * w)
        path.lineTo(cx, cy - 0.35f * w)
        path.lineTo(cx + w / 4f, cy + 0.05f * w)
        path.lineTo(cx + w / 2f, cy - 0.20f * w)
        path.lineTo(cx + w / 2f, cy + 0.35f * w)
        path.close()
        c.drawPath(path, p)
    }

    private fun makeShirtLogo(): Bitmap {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        drawCrown(c, p, 128f, 70f, 44f, Color.BLACK)
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        p.textSize = 46f
        p.color = Color.BLACK
        p.textAlign = Paint.Align.CENTER
        c.drawText("ReLikit", 128f, 130f, p)
        return bmp
    }

    private fun makeBillboardTex(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(10, 16, 36)
        c.drawRect(0f, 0f, 512f, 256f, p)
        drawCrown(c, p, 256f, 62f, 70f, Color.rgb(255, 193, 7))
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        p.textSize = 96f
        val w1 = p.measureText("Re")
        val w2 = p.measureText("Likit")
        val x0 = 256f - (w1 + w2) / 2f
        p.textAlign = Paint.Align.LEFT
        p.color = Color.WHITE
        c.drawText("Re", x0, 175f, p)
        p.color = Color.rgb(255, 193, 7)
        c.drawText("Likit", x0 + w1, 175f, p)
        p.textSize = 30f
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        c.drawText("Play  •  Drive  •  Explore", 256f, 232f, p)
        return bmp
    }

    // ---------------------------------------------------------------- frame

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        var dt = if (lastNs == 0L) 0.016f else (now - lastNs) / 1.0e9f
        lastNs = now
        if (dt > 0.05f) dt = 0.05f
        time += dt

        update(dt)
        render()
    }

    private fun hitsBuilding(x: Float, z: Float, rad: Float): Boolean {
        val r = CityBuilder.rects
        var i = 0
        while (i + 3 < r.size) {
            if (x > r[i] - rad && x < r[i + 2] + rad && z > r[i + 1] - rad && z < r[i + 3] + rad) {
                return true
            }
            i += 4
        }
        return false
    }

    private fun groundAt(x: Float, z: Float): Float {
        val p = CityBuilder.P
        val dx = abs(x - Math.round(x / p) * p)
        val dz = abs(z - Math.round(z / p) * p)
        return if (dx < 30f && dz < 30f) 0.2f else 0f
    }

    private fun update(dt: Float) {
        val yaw = GameInput.yaw
        val jx = GameInput.joyX
        val jy = GameInput.joyY
        val mag = hypot(jx, jy)

        if (mag > 0.08f) {
            val fx = sin(yaw)
            val fz = -cos(yaw)
            val rx = cos(yaw)
            val rz = sin(yaw)
            var dx = fx * jy + rx * jx
            var dz = fz * jy + rz * jx
            val len = sqrt(dx * dx + dz * dz)
            if (len > 0.0001f) {
                dx /= len
                dz /= len
                val spd = (if (GameInput.run) 8.5f else 4.2f) * min(mag, 1f)
                val nx = px + dx * spd * dt
                if (abs(nx) < 360f && !hitsBuilding(nx, pz, 0.45f)) px = nx
                val nz = pz + dz * spd * dt
                if (abs(nz) < 360f && !hitsBuilding(px, nz, 0.45f)) pz = nz

                val target = atan2(dx, -dz)
                var diff = target - heading
                while (diff > PIF) diff -= 2f * PIF
                while (diff < -PIF) diff += 2f * PIF
                heading += diff * min(1f, dt * 12f)
                walkPhase += spd * dt * 1.7f
                moving = true
            }
        } else {
            moving = false
        }

        // vertical motion (jump, curbs)
        val gy = groundAt(px, pz)
        if (GameInput.jump) {
            if (py <= gy + 0.03f) vy = 6.5f
            GameInput.jump = false
        }
        vy -= 18f * dt
        py += vy * dt
        if (py <= gy) {
            py = gy
            vy = 0f
        }

        GameInput.px = px
        GameInput.pz = pz

        for (v in vehicles) {
            v.pos += v.dir * v.speed * dt
            if (v.pos > 375f) v.pos = -375f
            if (v.pos < -375f) v.pos = 375f
        }
    }

    private fun render() {
        GLES20.glClearColor(0.78f, 0.89f, 0.98f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // camera (third person, orbit around the player)
        val yaw = GameInput.yaw
        val pitch = GameInput.pitch
        val cp = cos(pitch)
        val sp = sin(pitch)
        var dist = 6.5f
        var cx = 0f
        var cy = 0f
        var cz = 0f
        while (true) {
            cx = px - sin(yaw) * cp * dist
            cz = pz + cos(yaw) * cp * dist
            cy = py + 1.6f + sp * dist
            if (dist <= 1.6f || !hitsBuilding(cx, cz, 0.4f)) break
            dist -= 0.8f
        }
        if (cy < 0.7f) cy = 0.7f

        Matrix.setLookAtM(view, 0, cx, cy, cz, px, py + 1.4f, pz, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uVP, 1, false, vp, 0)
        GLES20.glUniform3f(uCam, cx, cy, cz)
        GLES20.glUniform3f(uLight, 0.45f, 0.85f, 0.30f)
        GLES20.glUniform3f(uFog, 0.78f, 0.89f, 0.98f)
        GLES20.glUniform1f(uTime, time)
        GLES20.glUniform1i(uTex0, 0)
        GLES20.glUniform1i(uTex1, 1)
        GLES20.glUniform1f(uMode, 0f)
        GLES20.glUniform3f(uTint, 1f, 1f, 1f)
        curVbo = -1

        // sky dome (no depth)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        Matrix.setIdentityM(tmp, 0)
        Matrix.translateM(tmp, 0, cx, cy, cz)
        Matrix.scaleM(tmp, 0, 450f, 450f, 450f)
        GLES20.glUniformMatrix4fv(uModel, 1, false, tmp, 0)
        drawMesh(skyM!!)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        // city
        GLES20.glUniformMatrix4fv(uModel, 1, false, ident, 0)
        drawMesh(cityMesh!!)

        drawBillboards()
        drawPlayer()
        for (v in vehicles) {
            Matrix.setIdentityM(base, 0)
            if (v.alongZ) {
                Matrix.translateM(base, 0, v.lane, 0f, v.pos)
                Matrix.rotateM(base, 0, if (v.dir > 0f) 180f else 0f, 0f, 1f, 0f)
            } else {
                Matrix.translateM(base, 0, v.pos, 0f, v.lane)
                Matrix.rotateM(base, 0, if (v.dir > 0f) -90f else 90f, 0f, 1f, 0f)
            }
            if (v.bike) drawBike(v) else drawCar(v)
        }
        drawHelicopter()
    }

    private fun drawMesh(m: Mesh) {
        if (curVbo != m.vbo) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, m.vbo)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glEnableVertexAttribArray(aColor)
            GLES20.glEnableVertexAttribArray(aMat)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 40, 0)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 40, 12)
            GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, 40, 24)
            GLES20.glVertexAttribPointer(aMat, 1, GLES20.GL_FLOAT, false, 40, 36)
            curVbo = m.vbo
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, m.count)
    }

    /**
     * One shape. Pivot = (jx,jy,jz) relative to [b]; rotated by rx (around X) and
     * rz (around Z) degrees at the pivot, then moved by (0,cy,cz) in the rotated
     * frame and scaled. Unit meshes: cube 1x1x1, sphere radius 1, cylinder dia 1 / height 1.
     */
    private fun part(
        mesh: Mesh, b: FloatArray,
        jx: Float, jy: Float, jz: Float,
        rx: Float, rz: Float,
        cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, bl: Float
    ) {
        System.arraycopy(b, 0, tmp, 0, 16)
        Matrix.translateM(tmp, 0, jx, jy, jz)
        if (rx != 0f) Matrix.rotateM(tmp, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(tmp, 0, rz, 0f, 0f, 1f)
        Matrix.translateM(tmp, 0, 0f, cy, cz)
        Matrix.scaleM(tmp, 0, sx, sy, sz)
        GLES20.glUniformMatrix4fv(uModel, 1, false, tmp, 0)
        GLES20.glUniform3f(uTint, r, g, bl)
        drawMesh(mesh)
    }

    // ---------------------------------------------------------------- player

    private fun drawPlayer() {
        val cube = cubeM!!
        val sph = sphM!!
        val cyl = cylM!!

        // soft shadow
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, px, groundAt(px, pz) + 0.04f, pz)
        part(cyl, base, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.95f, 0.02f, 0.95f, 0.08f, 0.08f, 0.08f)

        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, px, py, pz)
        Matrix.rotateM(base, 0, -heading * 180f / PIF, 0f, 1f, 0f)

        val sw = if (moving) sin(walkPhase) * 38f else 0f
        val skR = 0.40f
        val skG = 0.26f
        val skB = 0.18f

        for (sg in floatArrayOf(-1f, 1f)) {
            val leg = if (sg < 0f) sw else -sw
            val arm = -leg
            // black jogger leg + white side stripe + white sneaker
            part(cyl, base, sg * 0.12f, 0.93f, 0f, leg, 0f, -0.44f, 0f, 0.21f, 0.88f, 0.21f, 0.07f, 0.07f, 0.08f)
            part(cube, base, sg * 0.225f, 0.93f, 0f, leg, 0f, -0.44f, 0f, 0.025f, 0.86f, 0.06f, 0.95f, 0.95f, 0.95f)
            part(sph, base, sg * 0.12f, 0.93f, 0f, leg, 0f, -0.87f, -0.05f, 0.12f, 0.08f, 0.22f, 0.97f, 0.97f, 0.97f)
            part(sph, base, sg * 0.12f, 0.93f, 0f, leg, 0f, -0.90f, -0.04f, 0.125f, 0.04f, 0.225f, 0.80f, 0.80f, 0.80f)
            // arm: white sleeve, skin forearm, hand
            part(sph, base, sg * 0.29f, 1.47f, 0f, 0f, 0f, 0f, 0f, 0.10f, 0.09f, 0.10f, 0.97f, 0.97f, 0.98f)
            part(cyl, base, sg * 0.30f, 1.47f, 0f, arm, 0f, -0.16f, 0f, 0.15f, 0.32f, 0.15f, 0.97f, 0.97f, 0.98f)
            part(cyl, base, sg * 0.30f, 1.47f, 0f, arm, 0f, -0.47f, 0f, 0.12f, 0.30f, 0.12f, skR, skG, skB)
            part(sph, base, sg * 0.30f, 1.47f, 0f, arm, 0f, -0.65f, 0f, 0.065f, 0.075f, 0.065f, skR, skG, skB)
        }

        // hips + torso (white shirt, logo on the back)
        part(cyl, base, 0f, 0.95f, 0f, 0f, 0f, 0f, 0f, 0.44f, 0.22f, 0.27f, 0.07f, 0.07f, 0.08f)
        GLES20.glUniform1f(uMode, 1f)
        part(cyl, base, 0f, 1.22f, 0f, 0f, 0f, 0f, 0f, 0.46f, 0.64f, 0.28f, 0.97f, 0.97f, 0.98f)
        GLES20.glUniform1f(uMode, 0f)

        // neck, head, sunglasses
        part(cyl, base, 0f, 1.56f, 0f, 0f, 0f, 0f, 0f, 0.11f, 0.12f, 0.11f, skR, skG, skB)
        part(sph, base, 0f, 1.73f, 0f, 0f, 0f, 0f, 0f, 0.115f, 0.14f, 0.125f, skR, skG, skB)
        part(cube, base, 0f, 1.745f, -0.112f, 0f, 0f, 0f, 0f, 0.20f, 0.04f, 0.04f, 0.04f, 0.04f, 0.05f)

        // short curly hair
        part(sph, base, 0f, 1.80f, 0.012f, 0f, 0f, 0f, 0f, 0.125f, 0.10f, 0.135f, 0.05f, 0.05f, 0.05f)
        part(sph, base, 0f, 1.88f, -0.01f, 0f, 0f, 0f, 0f, 0.07f, 0.05f, 0.07f, 0.05f, 0.05f, 0.05f)
        for (q in 0 until 8) {
            val a = q * 0.785f
            part(
                sph, base, cos(a) * 0.10f, 1.84f, sin(a) * 0.10f + 0.01f,
                0f, 0f, 0f, 0f, 0.045f, 0.045f, 0.045f, 0.05f, 0.05f, 0.05f
            )
        }
    }

    // ---------------------------------------------------------------- vehicles

    private fun drawCar(v: Vehicle) {
        val cube = cubeM!!
        val cyl = cylM!!
        // chassis, hood, trunk
        part(cube, base, 0f, 0.65f, 0f, 0f, 0f, 0f, 0f, 1.85f, 0.55f, 4.5f, v.r, v.g, v.b)
        part(cube, base, 0f, 0.98f, -1.5f, 0f, 0f, 0f, 0f, 1.78f, 0.12f, 1.4f, v.r, v.g, v.b)
        part(cube, base, 0f, 0.98f, 1.7f, 0f, 0f, 0f, 0f, 1.78f, 0.12f, 1.0f, v.r, v.g, v.b)
        // glass cabin + roof
        part(cube, base, 0f, 1.28f, 0.15f, 0f, 0f, 0f, 0f, 1.62f, 0.45f, 2.3f, 0.07f, 0.10f, 0.16f)
        part(cube, base, 0f, 1.56f, 0.15f, 0f, 0f, 0f, 0f, 1.5f, 0.1f, 1.8f, v.r, v.g, v.b)
        // windscreen / rear window slopes
        part(cube, base, 0f, 1.28f, -1.0f, 25f, 0f, 0f, 0f, 1.5f, 0.45f, 0.08f, 0.07f, 0.10f, 0.16f)
        part(cube, base, 0f, 1.28f, 1.3f, -25f, 0f, 0f, 0f, 1.5f, 0.45f, 0.08f, 0.07f, 0.10f, 0.16f)
        // bumpers
        part(cube, base, 0f, 0.42f, -2.28f, 0f, 0f, 0f, 0f, 1.82f, 0.3f, 0.16f, 0.12f, 0.12f, 0.13f)
        part(cube, base, 0f, 0.42f, 2.28f, 0f, 0f, 0f, 0f, 1.82f, 0.3f, 0.16f, 0.12f, 0.12f, 0.13f)
        // lights + plate
        part(cube, base, -0.65f, 0.80f, -2.27f, 0f, 0f, 0f, 0f, 0.42f, 0.12f, 0.06f, 1f, 1f, 0.85f)
        part(cube, base, 0.65f, 0.80f, -2.27f, 0f, 0f, 0f, 0f, 0.42f, 0.12f, 0.06f, 1f, 1f, 0.85f)
        part(cube, base, -0.65f, 0.86f, 2.27f, 0f, 0f, 0f, 0f, 0.5f, 0.12f, 0.06f, 0.85f, 0.05f, 0.05f)
        part(cube, base, 0.65f, 0.86f, 2.27f, 0f, 0f, 0f, 0f, 0.5f, 0.12f, 0.06f, 0.85f, 0.05f, 0.05f)
        part(cube, base, 0f, 0.55f, 2.30f, 0f, 0f, 0f, 0f, 0.5f, 0.14f, 0.04f, 0.05f, 0.05f, 0.06f)
        // mirrors
        part(cube, base, -0.98f, 1.12f, -0.6f, 0f, 0f, 0f, 0f, 0.12f, 0.10f, 0.2f, v.r, v.g, v.b)
        part(cube, base, 0.98f, 1.12f, -0.6f, 0f, 0f, 0f, 0f, 0.12f, 0.10f, 0.2f, v.r, v.g, v.b)
        // wheels (tyre + rim)
        for (sx in floatArrayOf(-0.92f, 0.92f)) {
            for (sz in floatArrayOf(-1.45f, 1.45f)) {
                part(cyl, base, sx, 0.36f, sz, 0f, 90f, 0f, 0f, 0.72f, 0.26f, 0.72f, 0.04f, 0.04f, 0.04f)
                part(cyl, base, sx, 0.36f, sz, 0f, 90f, 0f, 0f, 0.42f, 0.28f, 0.42f, 0.72f, 0.72f, 0.75f)
            }
        }
    }

    private fun drawBike(v: Vehicle) {
        val cube = cubeM!!
        val sph = sphM!!
        val cyl = cylM!!
        // wheels
        part(cyl, base, 0f, 0.34f, -0.75f, 0f, 90f, 0f, 0f, 0.68f, 0.14f, 0.68f, 0.04f, 0.04f, 0.04f)
        part(cyl, base, 0f, 0.34f, 0.75f, 0f, 90f, 0f, 0f, 0.68f, 0.16f, 0.68f, 0.04f, 0.04f, 0.04f)
        // body
        part(cube, base, 0f, 0.62f, -0.15f, 0f, 0f, 0f, 0f, 0.34f, 0.35f, 1.1f, v.r, v.g, v.b)
        part(cube, base, 0f, 0.86f, 0.35f, 0f, 0f, 0f, 0f, 0.3f, 0.1f, 0.6f, 0.06f, 0.06f, 0.07f)
        part(cube, base, 0f, 1.0f, -0.5f, 0f, 0f, 0f, 0f, 0.7f, 0.05f, 0.05f, 0.1f, 0.1f, 0.1f)
        part(cube, base, 0f, 0.58f, 0.78f, 0f, 0f, 0f, 0f, 0.2f, 0.1f, 0.4f, 0.1f, 0.1f, 0.1f)
        // rider (red jacket, black trousers, black helmet)
        part(cyl, base, 0f, 1.22f, 0.15f, -15f, 0f, 0f, 0f, 0.42f, 0.55f, 0.26f, 0.85f, 0.10f, 0.10f)
        part(sph, base, 0f, 1.68f, 0.0f, 0f, 0f, 0f, 0f, 0.17f, 0.18f, 0.18f, 0.05f, 0.05f, 0.06f)
        for (sg in floatArrayOf(-1f, 1f)) {
            part(cyl, base, sg * 0.24f, 1.42f, 0.05f, 60f, 0f, -0.25f, 0f, 0.11f, 0.5f, 0.11f, 0.85f, 0.10f, 0.10f)
            part(cyl, base, sg * 0.18f, 0.92f, 0.35f, 40f, 0f, -0.3f, 0f, 0.15f, 0.6f, 0.15f, 0.07f, 0.07f, 0.08f)
        }
    }

    private fun drawBillboards() {
        val cube = cubeM!!
        for (b in CityBuilder.billboards) {
            Matrix.setIdentityM(base, 0)
            Matrix.translateM(base, 0, b[0], b[1], b[2])
            Matrix.rotateM(base, 0, b[3], 0f, 1f, 0f)
            GLES20.glUniform1f(uMode, 2f)
            part(cube, base, 0f, 0f, 0f, 0f, 0f, 0f, 0f, b[4], b[5], 0.4f, 1f, 1f, 1f)
            GLES20.glUniform1f(uMode, 0f)
        }
    }

    private fun drawHelicopter() {
        val cube = cubeM!!
        val a = time * 0.15f
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, 150f * cos(a), 65f, 150f * sin(a))
        Matrix.rotateM(base, 0, -a * 180f / PIF, 0f, 1f, 0f)
        part(sphM!!, base, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.6f, 1.2f, 3.2f, 0.20f, 0.35f, 0.75f)
        part(cube, base, 0f, 0.4f, 4.5f, 0f, 0f, 0f, 0f, 0.5f, 0.5f, 4f, 0.85f, 0.85f, 0.90f)
        part(cube, base, 0f, 1.1f, 0f, 0f, 0f, 0f, 0f, 0.3f, 0.6f, 0.3f, 0.2f, 0.2f, 0.2f)
        System.arraycopy(base, 0, base2, 0, 16)
        Matrix.translateM(base2, 0, 0f, 1.5f, 0f)
        Matrix.rotateM(base2, 0, time * 900f, 0f, 1f, 0f)
        part(cube, base2, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 13f, 0.08f, 0.45f, 0.1f, 0.1f, 0.1f)
        part(cube, base2, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.45f, 0.08f, 13f, 0.1f, 0.1f, 0.1f)
    }

    companion object {
        private const val VERT = """
uniform mat4 uVP;
uniform mat4 uModel;
attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec3 aColor;
attribute float aMat;
varying vec3 vWorld;
varying vec3 vNormal;
varying vec3 vColor;
varying float vMat;
varying vec3 vObjPos;
varying vec3 vObjN;
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vWorld = w.xyz;
    vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
    vColor = aColor;
    vMat = aMat;
    vObjPos = aPos;
    vObjN = aNormal;
    gl_Position = uVP * w;
}
"""

        private const val FRAG = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform vec3 uLight;
uniform vec3 uCam;
uniform vec3 uFog;
uniform vec3 uTint;
uniform float uMode;
uniform float uTime;
uniform sampler2D uTex0;
uniform sampler2D uTex1;
varying vec3 vWorld;
varying vec3 vNormal;
varying vec3 vColor;
varying float vMat;
varying vec3 vObjPos;
varying vec3 vObjN;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}
float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float fbm(vec2 p) {
    return 0.5 * vnoise(p) + 0.25 * vnoise(p * 2.0) + 0.125 * vnoise(p * 4.0) + 0.0625 * vnoise(p * 8.0);
}

void main() {
    if (vMat > 7.5) {
        vec3 dir = normalize(vWorld - uCam);
        float t = clamp(dir.y, 0.0, 1.0);
        vec3 sky = mix(vec3(0.78, 0.89, 0.98), vec3(0.14, 0.44, 0.88), pow(t, 0.55));
        vec2 cp = dir.xz / (dir.y + 0.25) * 1.4 + vec2(uTime * 0.01, 0.0);
        float cl = smoothstep(0.50, 0.75, fbm(cp));
        cl = cl * clamp(dir.y * 4.0, 0.0, 1.0);
        sky = mix(sky, vec3(1.0), cl * 0.92);
        float sun = pow(max(dot(dir, normalize(uLight)), 0.0), 300.0);
        sky = sky + vec3(1.0, 0.95, 0.8) * sun;
        gl_FragColor = vec4(sky, 1.0);
        return;
    }

    vec3 col = vColor * uTint;
    vec3 n = normalize(vNormal);
    float lit = max(dot(n, normalize(uLight)), 0.0);

    if (uMode > 0.5 && uMode < 1.5) {
        if (vObjN.z > 0.2) {
            vec2 uv = vec2(vObjPos.x + 0.5, 0.5 - vObjPos.y);
            vec4 tx = texture2D(uTex0, uv);
            col = col * (1.0 - tx.a) + tx.rgb;
        }
    } else if (uMode > 1.5) {
        if (vObjN.z > 0.5) {
            vec2 uv = vec2(vObjPos.x + 0.5, 0.5 - vObjPos.y);
            col = texture2D(uTex1, uv).rgb;
            lit = 0.6;
        }
    } else if (vMat > 0.5 && vMat < 1.5) {
        if (abs(n.y) < 0.5) {
            float u = vWorld.x;
            if (abs(n.x) > 0.5) { u = vWorld.z; }
            vec2 cell = vec2(u / 3.2, vWorld.y / 3.6);
            vec2 f = fract(cell);
            float win = step(0.18, f.x) * step(f.x, 0.82) * step(0.22, f.y) * step(f.y, 0.78);
            win = win * step(1.5, vWorld.y);
            float k = 0.5 + 0.5 * sin(floor(cell.x) * 7.0 + floor(cell.y) * 3.0);
            vec3 glass = mix(vec3(0.25, 0.50, 0.80), vec3(0.75, 0.90, 1.00), k);
            col = mix(col, glass, win * 0.85);
        }
    } else if (vMat > 1.5 && vMat < 2.5) {
        if (n.y > 0.5) {
            vec2 q = vWorld.xz / 1.4;
            float row = floor(q.y);
            q.x = q.x + mod(row, 2.0) * 0.5;
            vec2 f = fract(q);
            float grout = clamp(step(f.x, 0.06) + step(f.y, 0.06), 0.0, 1.0);
            float tone = hash(floor(q)) * 0.14;
            col = col * (0.93 + tone);
            col = mix(col, col * 0.60, grout);
        }
    } else if (vMat > 2.5 && vMat < 3.5) {
        float a = hash(floor(vWorld.xz * 2.5));
        float b = vnoise(vWorld.xz * 0.35);
        col = col * (0.88 + 0.12 * a + 0.14 * b);
    } else if (vMat > 3.5 && vMat < 4.5) {
        float a = hash(floor(vWorld.xz * 3.0));
        float b = vnoise(vWorld.xz * 0.5);
        col = col * (0.82 + 0.2 * a + 0.25 * b);
    } else if (vMat > 4.5 && vMat < 5.5) {
        if (abs(n.y) < 0.5) {
            float u = vWorld.x;
            if (abs(n.x) > 0.5) { u = vWorld.z; }
            vec2 cell = vec2(u / 2.6, vWorld.y / 3.4);
            vec2 f = fract(cell);
            float pane = step(0.05, f.x) * step(f.x, 0.95) * step(0.07, f.y) * step(f.y, 0.93);
            float refl = clamp(vWorld.y / 100.0 + 0.25 * hash(floor(cell)), 0.0, 1.0);
            vec3 glass = mix(vec3(0.16, 0.38, 0.78), vec3(0.62, 0.82, 0.98), refl);
            vec3 frame = vec3(0.78, 0.83, 0.88);
            col = mix(frame, glass, pane);
            col = mix(col, vec3(0.30, 0.38, 0.45), step(vWorld.y, 1.8) * 0.8);
        }
    }

    float diff = 0.50 + 0.62 * lit + 0.08 * n.y;
    vec3 c = col * diff;
    float d = length(vWorld - uCam);
    float fog = clamp((d - 150.0) / 320.0, 0.0, 1.0);
    c = mix(c, uFog, fog);
    gl_FragColor = vec4(c, 1.0);
}
"""
    }
}
