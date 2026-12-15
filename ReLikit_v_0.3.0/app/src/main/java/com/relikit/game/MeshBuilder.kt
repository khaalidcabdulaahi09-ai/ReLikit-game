package com.relikit.game

import kotlin.math.cos
import kotlin.math.sin

/**
 * Collects triangles. Vertex layout (10 floats):
 * pos(3) normal(3) color(3) material(1)
 *
 * material: 0 plain, 1 facade with windows, 2 paving tiles, 3 asphalt,
 *           4 grass, 5 glass tower, 8 sky
 */
class MeshBuilder {
    private var d = FloatArray(1 shl 18)
    private var n = 0
    private val PIF = Math.PI.toFloat()

    val vertexCount: Int get() = n / 10

    private fun vtx(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, m: Float
    ) {
        if (n + 10 > d.size) d = d.copyOf(d.size * 2)
        d[n++] = x; d[n++] = y; d[n++] = z
        d[n++] = nx; d[n++] = ny; d[n++] = nz
        d[n++] = r; d[n++] = g; d[n++] = b
        d[n++] = m
    }

    fun quad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, m: Float
    ) {
        vtx(ax, ay, az, nx, ny, nz, r, g, b, m)
        vtx(bx, by, bz, nx, ny, nz, r, g, b, m)
        vtx(cx, cy, cz, nx, ny, nz, r, g, b, m)
        vtx(ax, ay, az, nx, ny, nz, r, g, b, m)
        vtx(cx, cy, cz, nx, ny, nz, r, g, b, m)
        vtx(dx, dy, dz, nx, ny, nz, r, g, b, m)
    }

    /** Horizontal rectangle facing up. */
    fun flat(
        x0: Float, z0: Float, x1: Float, z1: Float, y: Float,
        r: Float, g: Float, b: Float, m: Float = 0f
    ) {
        quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 0f, 1f, 0f, r, g, b, m)
    }

    /** Box centred on (cx, cz), standing on y0. No bottom face. */
    fun box(
        cx: Float, y0: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, m: Float
    ) {
        val x0 = cx - sx / 2f
        val x1 = cx + sx / 2f
        val y1 = y0 + sy
        val z0 = cz - sz / 2f
        val z1 = cz + sz / 2f
        quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1f, 0f, 0f, r, g, b, m)
        quad(x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1f, 0f, 0f, r, g, b, m)
        quad(x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0f, 0f, 1f, r, g, b, m)
        quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0f, 0f, -1f, r, g, b, m)
        quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0f, 1f, 0f, r, g, b, m)
    }

    private fun sv(
        cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float,
        v: Float, u: Float, r: Float, g: Float, b: Float, m: Float
    ) {
        val nx = sin(v) * cos(u)
        val ny = cos(v)
        val nz = sin(v) * sin(u)
        vtx(cx + nx * rx, cy + ny * ry, cz + nz * rz, nx, ny, nz, r, g, b, m)
    }

    /** Ellipsoid with smooth normals. */
    fun sphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int, slices: Int,
        r: Float, g: Float, b: Float, m: Float
    ) {
        for (i in 0 until stacks) {
            val v0 = PIF * i / stacks
            val v1 = PIF * (i + 1) / stacks
            for (j in 0 until slices) {
                val u0 = 2f * PIF * j / slices
                val u1 = 2f * PIF * (j + 1) / slices
                sv(cx, cy, cz, rx, ry, rz, v0, u0, r, g, b, m)
                sv(cx, cy, cz, rx, ry, rz, v1, u0, r, g, b, m)
                sv(cx, cy, cz, rx, ry, rz, v1, u1, r, g, b, m)
                sv(cx, cy, cz, rx, ry, rz, v0, u0, r, g, b, m)
                sv(cx, cy, cz, rx, ry, rz, v1, u1, r, g, b, m)
                sv(cx, cy, cz, rx, ry, rz, v0, u1, r, g, b, m)
            }
        }
    }

    /** Vertical (optionally tapered) cylinder standing on y0. */
    fun cyl(
        cx: Float, y0: Float, cz: Float,
        rb: Float, rt: Float, h: Float, seg: Int,
        r: Float, g: Float, b: Float, m: Float,
        capTop: Boolean, capBottom: Boolean
    ) {
        val y1 = y0 + h
        for (j in 0 until seg) {
            val a0 = 2f * PIF * j / seg
            val a1 = 2f * PIF * (j + 1) / seg
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)
            vtx(cx + c0 * rb, y0, cz + s0 * rb, c0, 0f, s0, r, g, b, m)
            vtx(cx + c1 * rb, y0, cz + s1 * rb, c1, 0f, s1, r, g, b, m)
            vtx(cx + c1 * rt, y1, cz + s1 * rt, c1, 0f, s1, r, g, b, m)
            vtx(cx + c0 * rb, y0, cz + s0 * rb, c0, 0f, s0, r, g, b, m)
            vtx(cx + c1 * rt, y1, cz + s1 * rt, c1, 0f, s1, r, g, b, m)
            vtx(cx + c0 * rt, y1, cz + s0 * rt, c0, 0f, s0, r, g, b, m)
            if (capTop) {
                vtx(cx, y1, cz, 0f, 1f, 0f, r, g, b, m)
                vtx(cx + c0 * rt, y1, cz + s0 * rt, 0f, 1f, 0f, r, g, b, m)
                vtx(cx + c1 * rt, y1, cz + s1 * rt, 0f, 1f, 0f, r, g, b, m)
            }
            if (capBottom) {
                vtx(cx, y0, cz, 0f, -1f, 0f, r, g, b, m)
                vtx(cx + c1 * rb, y0, cz + s1 * rb, 0f, -1f, 0f, r, g, b, m)
                vtx(cx + c0 * rb, y0, cz + s0 * rb, 0f, -1f, 0f, r, g, b, m)
            }
        }
    }

    fun toArray(): FloatArray = d.copyOf(n)
}
