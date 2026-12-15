package com.relikit.game

/**
 * Collects triangles. Vertex layout (10 floats):
 * pos(3) normal(3) color(3) material(1)   material 1 = building facade (windows)
 */
class MeshBuilder {
    private var d = FloatArray(1 shl 18)
    private var n = 0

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
    fun flat(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, r: Float, g: Float, b: Float) {
        quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 0f, 1f, 0f, r, g, b, 0f)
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

    fun toArray(): FloatArray = d.copyOf(n)
}
