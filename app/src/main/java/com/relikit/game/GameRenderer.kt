package com.relikit.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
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

    private class Car(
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

    private var cityVbo = 0
    private var cityCount = 0
    private var cubeVbo = 0
    private var cubeCount = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val ident = FloatArray(16)
    private val tmp = FloatArray(16)
    private val base = FloatArray(16)
    private val base2 = FloatArray(16)

    // Player
    private var px = 5f
    private var pz = -34f
    private var heading = PIF / 2f
    private var walkPhase = 0f
    private var moving = false

    private var lastNs = 0L
    private var time = 0f

    private val cars = ArrayList<Car>()

    init {
        Matrix.setIdentityM(ident, 0)
        val colors = arrayOf(
            floatArrayOf(0.85f, 0.10f, 0.10f), floatArrayOf(0.95f, 0.95f, 0.95f),
            floatArrayOf(0.10f, 0.30f, 0.80f), floatArrayOf(0.95f, 0.75f, 0.10f),
            floatArrayOf(0.15f, 0.15f, 0.17f), floatArrayOf(0.10f, 0.60f, 0.35f)
        )
        for (n in 0 until 16) {
            val k = (n * 3) % 8 - 4
            val alongZ = n % 2 == 0
            val dir = if ((n / 2) % 2 == 0) 1f else -1f
            val lane = (k + 0.5f) * CityBuilder.P - dir * 3.5f
            val c = colors[n % colors.size]
            cars.add(Car(alongZ, lane, -300f + n * 37f, dir, 9f + (n % 4) * 2f, c[0], c[1], c[2]))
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

        val city = CityBuilder.build()
        cityCount = city.vertexCount
        cityVbo = upload(city.toArray())

        val cube = MeshBuilder()
        cube.box(0f, -0.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
        cubeCount = cube.vertexCount
        cubeVbo = upload(cube.toArray())

        lastNs = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / max1(height).toFloat()
        Matrix.perspectiveM(proj, 0, 60f, aspect, 0.5f, 600f)
    }

    private fun max1(v: Int) = if (v < 1) 1 else v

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
        if (ok[0] == 0) {
            Log.e("ReLikit", "Shader error: " + GLES20.glGetShaderInfoLog(s))
        }
        return s
    }

    private fun makeProgram(v: String, f: String): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, v))
        GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, f))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e("ReLikit", "Link error: " + GLES20.glGetProgramInfoLog(p))
        }
        return p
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
                if (abs(nx) < 330f && !hitsBuilding(nx, pz, 0.45f)) px = nx
                val nz = pz + dz * spd * dt
                if (abs(nz) < 330f && !hitsBuilding(px, nz, 0.45f)) pz = nz

                val target = atan2(dx, -dz)
                var diff = target - heading
                while (diff > PIF) diff -= 2f * PIF
                while (diff < -PIF) diff += 2f * PIF
                heading += diff * min(1f, dt * 12f)
                walkPhase += spd * dt * 1.8f
                moving = true
            }
        } else {
            moving = false
        }

        for (c in cars) {
            c.pos += c.dir * c.speed * dt
            if (c.pos > 340f) c.pos = -340f
            if (c.pos < -340f) c.pos = 340f
        }
    }

    private fun render() {
        GLES20.glClearColor(0.62f, 0.80f, 0.95f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // camera (third person, orbit around the player)
        val yaw = GameInput.yaw
        val pitch = GameInput.pitch
        val cp = cos(pitch)
        val sp = sin(pitch)
        var dist = 7f
        var cx = 0f
        var cy = 0f
        var cz = 0f
        while (true) {
            cx = px - sin(yaw) * cp * dist
            cz = pz + cos(yaw) * cp * dist
            cy = 1.5f + sp * dist
            if (dist <= 1.6f || !hitsBuilding(cx, cz, 0.4f)) break
            dist -= 0.8f
        }
        if (cy < 0.6f) cy = 0.6f

        Matrix.setLookAtM(view, 0, cx, cy, cz, px, 1.4f, pz, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uVP, 1, false, vp, 0)
        GLES20.glUniform3f(uCam, cx, cy, cz)
        GLES20.glUniform3f(uLight, 0.45f, 0.85f, 0.30f)
        GLES20.glUniform3f(uFog, 0.62f, 0.80f, 0.95f)

        // city
        GLES20.glUniformMatrix4fv(uModel, 1, false, ident, 0)
        GLES20.glUniform3f(uTint, 1f, 1f, 1f)
        bindMesh(cityVbo)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cityCount)

        // dynamic objects use the unit cube
        bindMesh(cubeVbo)
        drawPlayer()
        drawCars()
        drawHelicopter()
    }

    private fun bindMesh(vbo: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glEnableVertexAttribArray(aMat)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 40, 0)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 40, 12)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, 40, 24)
        GLES20.glVertexAttribPointer(aMat, 1, GLES20.GL_FLOAT, false, 40, 36)
    }

    /**
     * Draws one cube part. Origin = joint position (relative to [b]); the cube is
     * rotated by [swing] degrees around X at the joint, then centred [cy] from it.
     */
    private fun part(
        b: FloatArray,
        jx: Float, jy: Float, jz: Float,
        swing: Float, cy: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, bl: Float
    ) {
        System.arraycopy(b, 0, tmp, 0, 16)
        Matrix.translateM(tmp, 0, jx, jy, jz)
        if (swing != 0f) Matrix.rotateM(tmp, 0, swing, 1f, 0f, 0f)
        Matrix.translateM(tmp, 0, 0f, cy, 0f)
        Matrix.scaleM(tmp, 0, sx, sy, sz)
        GLES20.glUniformMatrix4fv(uModel, 1, false, tmp, 0)
        GLES20.glUniform3f(uTint, r, g, bl)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cubeCount)
    }

    private fun drawPlayer() {
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, px, 0f, pz)
        Matrix.rotateM(base, 0, -heading * 180f / PIF, 0f, 1f, 0f)

        val sw = if (moving) sin(walkPhase) * 40f else 0f

        // legs (black trousers) + white shoes
        part(base, -0.13f, 0.88f, 0f, sw, -0.40f, 0.22f, 0.80f, 0.24f, 0.08f, 0.08f, 0.10f)
        part(base, 0.13f, 0.88f, 0f, -sw, -0.40f, 0.22f, 0.80f, 0.24f, 0.08f, 0.08f, 0.10f)
        part(base, -0.13f, 0.88f, 0f, sw, -0.84f, 0.24f, 0.10f, 0.34f, 0.95f, 0.95f, 0.95f)
        part(base, 0.13f, 0.88f, 0f, -sw, -0.84f, 0.24f, 0.10f, 0.34f, 0.95f, 0.95f, 0.95f)
        // torso (white shirt)
        part(base, 0f, 1.20f, 0f, 0f, 0f, 0.50f, 0.62f, 0.28f, 0.96f, 0.96f, 0.98f)
        // arms: sleeve + skin
        part(base, -0.34f, 1.48f, 0f, -sw, -0.15f, 0.16f, 0.30f, 0.16f, 0.96f, 0.96f, 0.98f)
        part(base, 0.34f, 1.48f, 0f, sw, -0.15f, 0.16f, 0.30f, 0.16f, 0.96f, 0.96f, 0.98f)
        part(base, -0.34f, 1.48f, 0f, -sw, -0.45f, 0.14f, 0.30f, 0.14f, 0.45f, 0.30f, 0.20f)
        part(base, 0.34f, 1.48f, 0f, sw, -0.45f, 0.14f, 0.30f, 0.14f, 0.45f, 0.30f, 0.20f)
        // head + hair
        part(base, 0f, 1.70f, 0f, 0f, 0f, 0.26f, 0.28f, 0.26f, 0.45f, 0.30f, 0.20f)
        part(base, 0f, 1.87f, 0f, 0f, 0f, 0.28f, 0.10f, 0.28f, 0.05f, 0.05f, 0.05f)
    }

    private fun drawCars() {
        for (c in cars) {
            Matrix.setIdentityM(base, 0)
            if (c.alongZ) {
                Matrix.translateM(base, 0, c.lane, 0f, c.pos)
            } else {
                Matrix.translateM(base, 0, c.pos, 0f, c.lane)
                Matrix.rotateM(base, 0, 90f, 0f, 1f, 0f)
            }
            part(base, 0f, 0.65f, 0f, 0f, 0f, 1.9f, 0.7f, 4.2f, c.r, c.g, c.b)
            part(base, 0f, 1.20f, -0.2f, 0f, 0f, 1.6f, 0.5f, 2.2f, 0.12f, 0.17f, 0.25f)
            part(base, -0.95f, 0.35f, -1.4f, 0f, 0f, 0.25f, 0.7f, 0.7f, 0.04f, 0.04f, 0.04f)
            part(base, 0.95f, 0.35f, -1.4f, 0f, 0f, 0.25f, 0.7f, 0.7f, 0.04f, 0.04f, 0.04f)
            part(base, -0.95f, 0.35f, 1.4f, 0f, 0f, 0.25f, 0.7f, 0.7f, 0.04f, 0.04f, 0.04f)
            part(base, 0.95f, 0.35f, 1.4f, 0f, 0f, 0.25f, 0.7f, 0.7f, 0.04f, 0.04f, 0.04f)
        }
    }

    private fun drawHelicopter() {
        val a = time * 0.15f
        val hx = 150f * cos(a)
        val hz = 150f * sin(a)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, hx, 65f, hz)
        Matrix.rotateM(base, 0, -a * 180f / PIF, 0f, 1f, 0f)
        part(base, 0f, 0f, 0f, 0f, 0f, 3f, 2.2f, 6f, 0.20f, 0.35f, 0.75f)
        part(base, 0f, 0.4f, 4.5f, 0f, 0f, 0.5f, 0.5f, 4f, 0.85f, 0.85f, 0.90f)
        part(base, 0f, 1.1f, 0f, 0f, 0f, 0.3f, 0.6f, 0.3f, 0.2f, 0.2f, 0.2f)
        System.arraycopy(base, 0, base2, 0, 16)
        Matrix.translateM(base2, 0, 0f, 1.5f, 0f)
        Matrix.rotateM(base2, 0, time * 900f, 0f, 1f, 0f)
        part(base2, 0f, 0f, 0f, 0f, 0f, 13f, 0.08f, 0.45f, 0.1f, 0.1f, 0.1f)
        part(base2, 0f, 0f, 0f, 0f, 0f, 0.45f, 0.08f, 13f, 0.1f, 0.1f, 0.1f)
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
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vWorld = w.xyz;
    vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
    vColor = aColor;
    vMat = aMat;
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
varying vec3 vWorld;
varying vec3 vNormal;
varying vec3 vColor;
varying float vMat;
void main() {
    vec3 col = vColor * uTint;
    vec3 n = normalize(vNormal);
    float lit = max(dot(n, normalize(uLight)), 0.0);
    if (vMat > 0.5 && abs(n.y) < 0.5) {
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
    float diff = 0.45 + 0.65 * lit;
    vec3 c = col * diff;
    float d = length(vWorld - uCam);
    float fog = clamp((d - 120.0) / 260.0, 0.0, 1.0);
    c = mix(c, uFog, fog);
    gl_FragColor = vec4(c, 1.0);
}
"""
    }
}
