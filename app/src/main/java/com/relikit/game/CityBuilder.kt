package com.relikit.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Builds the whole static city as one mesh. */
object CityBuilder {
    const val P = 80f // block spacing: 60 block + 20 road

    /** Building footprints for collision: x0, z0, x1, z1 repeated. */
    @JvmField
    var rects = FloatArray(0)

    /** Billboards: x, y, z, rotYdeg, width, height. */
    @JvmField
    var billboards: List<FloatArray> = emptyList()

    private val glassPal = arrayOf(
        floatArrayOf(0.30f, 0.46f, 0.66f),
        floatArrayOf(0.22f, 0.38f, 0.60f),
        floatArrayOf(0.36f, 0.53f, 0.72f)
    )
    private val concPal = arrayOf(
        floatArrayOf(0.90f, 0.86f, 0.76f),
        floatArrayOf(0.93f, 0.93f, 0.91f),
        floatArrayOf(0.80f, 0.72f, 0.60f),
        floatArrayOf(0.70f, 0.72f, 0.76f),
        floatArrayOf(0.62f, 0.40f, 0.30f)
    )

    fun build(): MeshBuilder {
        val mb = MeshBuilder()
        val rnd = java.util.Random(20260)
        val rl = ArrayList<Float>()
        val bb = ArrayList<FloatArray>()

        // asphalt everywhere
        mb.flat(-1200f, -1200f, 1200f, 1200f, 0f, 0.24f, 0.25f, 0.27f, 3f)
        roads(mb)
        crosswalks(mb)

        for (i in -4..4) {
            for (j in -4..4) {
                val cx = i * P
                val cz = j * P

                // paved sidewalk slab
                mb.box(cx, 0f, cz, 60f, 0.2f, 60f, 0.80f, 0.74f, 0.66f, 2f)

                streetProps(mb, cx, cz, rnd)

                val isMosque = (i == 2 && j == 1)
                val isPark = ((i + j * 3 + 9) % 6 == 0) && !(i == 0 && j == 0) && !isMosque

                if (isMosque) {
                    mosque(mb, cx, cz, rl)
                } else if (isPark) {
                    mb.box(cx, 0.2f, cz, 52f, 0.06f, 52f, 0.30f, 0.56f, 0.22f, 4f)
                    mb.flat(cx - 1.6f, cz - 26f, cx + 1.6f, cz + 26f, 0.28f, 0.82f, 0.76f, 0.66f, 2f)
                    mb.flat(cx - 26f, cz - 1.6f, cx + 26f, cz + 1.6f, 0.28f, 0.82f, 0.76f, 0.66f, 2f)
                    for (q in 0 until 7) {
                        val ox = (rnd.nextFloat() - 0.5f) * 44f
                        val oz = (rnd.nextFloat() - 0.5f) * 44f
                        if (abs(ox) < 3.5f || abs(oz) < 3.5f) continue
                        palm(mb, cx + ox, oz + cz, 6f + rnd.nextFloat() * 3f, rnd)
                    }
                    for (q in 0 until 9) {
                        val ox = (rnd.nextFloat() - 0.5f) * 44f
                        val oz = (rnd.nextFloat() - 0.5f) * 44f
                        if (abs(ox) < 3.5f || abs(oz) < 3.5f) continue
                        tree(mb, cx + ox, cz + oz, rnd)
                    }
                } else {
                    val f = max(0f, 1f - hypot(i.toFloat(), j.toFloat()) / 5f)
                    for (a in 0..1) {
                        for (b in 0..1) {
                            val bx = cx + (if (a == 0) -13.5f else 13.5f)
                            val bz = cz + (if (b == 0) -13.5f else 13.5f)
                            val w = 16f + rnd.nextFloat() * 8f
                            val dd = 16f + rnd.nextFloat() * 8f
                            val h = 14f + rnd.nextFloat() * 22f + f * rnd.nextFloat() * 90f
                            val glassChance = if (f > 0.3f) 0.7f else 0.35f
                            val glass = rnd.nextFloat() < glassChance
                            val c = if (glass) glassPal[rnd.nextInt(glassPal.size)]
                            else concPal[rnd.nextInt(concPal.size)]
                            val mat = if (glass) 5f else 1f
                            mb.box(bx, 0.2f, bz, w, h, dd, c[0], c[1], c[2], mat)
                            var topY = 0.2f + h
                            if (h > 50f) {
                                val h2 = h * 0.22f
                                mb.box(bx, topY, bz, w * 0.7f, h2, dd * 0.7f, c[0], c[1], c[2], mat)
                                topY += h2
                            }
                            mb.box(bx, topY, bz, w * 0.35f, 3f, dd * 0.35f, 0.30f, 0.31f, 0.33f, 0f)
                            if (h > 60f) {
                                mb.cyl(bx, topY + 3f, bz, 0.35f, 0.12f, 16f, 6, 0.8f, 0.2f, 0.2f, 0f, true, false)
                            }
                            if (h > 24f && bb.size < 16 && abs(i) <= 2 && abs(j) <= 2 &&
                                rnd.nextInt(4) == 0
                            ) {
                                val bw = min(w * 0.8f, 16f)
                                val bY = 0.2f + 9f + rnd.nextFloat() * (h * 0.3f)
                                if (b == 0) {
                                    bb.add(floatArrayOf(bx, bY, bz - dd / 2f - 0.25f, 180f, bw, bw * 0.5f))
                                } else {
                                    bb.add(floatArrayOf(bx, bY, bz + dd / 2f + 0.25f, 0f, bw, bw * 0.5f))
                                }
                            }

                            rl.add(bx - w / 2f); rl.add(bz - dd / 2f)
                            rl.add(bx + w / 2f); rl.add(bz + dd / 2f)
                        }
                    }
                }
            }
        }

        rects = rl.toFloatArray()
        billboards = bb
        return mb
    }

    // ------------------------------------------------------------------ roads

    private fun strip(
        mb: MeshBuilder, alongZ: Boolean, rc: Float,
        a0: Float, a1: Float, l0: Float, l1: Float, y: Float,
        r: Float, g: Float, b: Float
    ) {
        if (alongZ) mb.flat(rc + l0, a0, rc + l1, a1, y, r, g, b)
        else mb.flat(a0, rc + l0, a1, rc + l1, y, r, g, b)
    }

    private fun roads(mb: MeshBuilder) {
        for (k in -5..4) {
            val rc = (k + 0.5f) * P
            for (dz in 0..1) {
                val alongZ = dz == 0
                for (m in -6..4) {
                    val s = max((m + 0.5f) * P + 14f, -380f)
                    val e = min((m + 1.5f) * P - 14f, 380f)
                    if (s >= e) continue

                    // yellow solid edge lines next to the curbs
                    strip(mb, alongZ, rc, s, e, 8.9f, 9.25f, 0.05f, 0.96f, 0.78f, 0.10f)
                    strip(mb, alongZ, rc, s, e, -9.25f, -8.9f, 0.05f, 0.96f, 0.78f, 0.10f)

                    // raised median with yellow/black stripes
                    if (alongZ) mb.box(rc, 0f, (s + e) / 2f, 1.5f, 0.18f, e - s, 0.16f, 0.16f, 0.17f, 0f)
                    else mb.box((s + e) / 2f, 0f, rc, e - s, 0.18f, 1.5f, 0.16f, 0.16f, 0.17f, 0f)
                    var t = s
                    var idx = 0
                    while (t < e) {
                        val t1 = min(t + 3f, e)
                        if (idx % 2 == 0) strip(mb, alongZ, rc, t, t1, -0.7f, 0.7f, 0.19f, 0.98f, 0.80f, 0.08f)
                        else strip(mb, alongZ, rc, t, t1, -0.7f, 0.7f, 0.19f, 0.08f, 0.08f, 0.09f)
                        t = t1
                        idx++
                    }

                    // white dashed lane dividers
                    var d = s
                    while (d < e) {
                        val d1 = min(d + 3.5f, e)
                        strip(mb, alongZ, rc, d, d1, 4.25f, 4.55f, 0.05f, 0.95f, 0.95f, 0.92f)
                        strip(mb, alongZ, rc, d, d1, -4.55f, -4.25f, 0.05f, 0.95f, 0.95f, 0.92f)
                        d += 7f
                    }
                }
            }
        }
    }

    private fun crosswalks(mb: MeshBuilder) {
        for (k in -5..4) {
            for (m in -5..4) {
                val ix = (k + 0.5f) * P
                val iz = (m + 0.5f) * P
                for (s in 0..10) {
                    val off = -7.5f + s * 1.5f
                    mb.flat(ix + off - 0.35f, iz - 13.5f, ix + off + 0.35f, iz - 10.5f, 0.05f, 0.92f, 0.92f, 0.90f)
                    mb.flat(ix + off - 0.35f, iz + 10.5f, ix + off + 0.35f, iz + 13.5f, 0.05f, 0.92f, 0.92f, 0.90f)
                    mb.flat(ix - 13.5f, iz + off - 0.35f, ix - 10.5f, iz + off + 0.35f, 0.05f, 0.92f, 0.92f, 0.90f)
                    mb.flat(ix + 10.5f, iz + off - 0.35f, ix + 13.5f, iz + off + 0.35f, 0.05f, 0.92f, 0.92f, 0.90f)
                }
            }
        }
    }

    // ------------------------------------------------------------------ props

    private fun streetProps(mb: MeshBuilder, cx: Float, cz: Float, rnd: java.util.Random) {
        val ts = floatArrayOf(-16f, 0f, 16f)
        for (t in ts) {
            palm(mb, cx + t, cz - 28f, 6.5f + rnd.nextFloat() * 2f, rnd)
            palm(mb, cx + t, cz + 28f, 6.5f + rnd.nextFloat() * 2f, rnd)
            palm(mb, cx - 28f, cz + t, 6.5f + rnd.nextFloat() * 2f, rnd)
            palm(mb, cx + 28f, cz + t, 6.5f + rnd.nextFloat() * 2f, rnd)
        }
        // street lamps
        for (sx in floatArrayOf(-8f, 8f)) {
            lamp(mb, cx + sx, cz + 28.8f, -1f)
            lamp(mb, cx + sx, cz - 28.8f, 1f)
        }
        // bench and flower planter on the +z sidewalk
        bench(mb, cx + 22f, cz + 28f)
        planter(mb, cx - 22f, cz + 28.6f, rnd)
    }

    private fun palm(mb: MeshBuilder, x: Float, z: Float, h: Float, rnd: java.util.Random) {
        mb.cyl(x, 0.2f, z, 0.24f, 0.14f, h, 6, 0.46f, 0.34f, 0.22f, 0f, true, false)
        val y = 0.2f + h
        val a0 = rnd.nextFloat() * 6.28f
        for (q in 0 until 8) {
            frond(mb, x, y, z, a0 + q * 0.785f)
        }
    }

    private fun frond(mb: MeshBuilder, x: Float, y: Float, z: Float, a: Float) {
        val dx = cos(a)
        val dz = sin(a)
        val px = -dz
        val pz = dx
        val rr = floatArrayOf(0f, 1.7f, 3.3f, 4.3f)
        val yy = floatArrayOf(0f, 0.55f, 0.05f, -1.1f)
        val ww = floatArrayOf(0.06f, 0.55f, 0.45f, 0.08f)
        for (s in 0 until 3) {
            val ax = x + dx * rr[s]
            val az = z + dz * rr[s]
            val bx = x + dx * rr[s + 1]
            val bz = z + dz * rr[s + 1]
            mb.quad(
                ax + px * ww[s], y + yy[s], az + pz * ww[s],
                bx + px * ww[s + 1], y + yy[s + 1], bz + pz * ww[s + 1],
                bx - px * ww[s + 1], y + yy[s + 1], bz - pz * ww[s + 1],
                ax - px * ww[s], y + yy[s], az - pz * ww[s],
                0f, 1f, 0f, 0.12f, 0.48f + s * 0.04f, 0.17f, 0f
            )
        }
    }

    private fun tree(mb: MeshBuilder, x: Float, z: Float, rnd: java.util.Random) {
        mb.cyl(x, 0.2f, z, 0.32f, 0.22f, 4.5f, 6, 0.40f, 0.30f, 0.20f, 0f, true, false)
        val g = 0.42f + rnd.nextFloat() * 0.15f
        mb.sphere(x, 0.2f + 6.2f, z, 3.4f, 3.0f, 3.4f, 7, 10, 0.16f, g, 0.18f, 0f)
        mb.sphere(x + 1.2f, 0.2f + 5.4f, z + 0.8f, 2.2f, 2.0f, 2.2f, 6, 8, 0.20f, g + 0.05f, 0.20f, 0f)
    }

    private fun lamp(mb: MeshBuilder, x: Float, z: Float, dirZ: Float) {
        mb.cyl(x, 0.2f, z, 0.14f, 0.10f, 7.5f, 6, 0.14f, 0.14f, 0.16f, 0f, true, false)
        mb.box(x, 0.2f + 7.4f, z + dirZ * 0.9f, 0.22f, 0.12f, 1.8f, 0.14f, 0.14f, 0.16f, 0f)
        mb.box(x, 0.2f + 7.3f, z + dirZ * 1.7f, 0.5f, 0.15f, 0.9f, 0.95f, 0.95f, 0.85f, 0f)
    }

    private fun bench(mb: MeshBuilder, x: Float, z: Float) {
        mb.box(x, 0.2f + 0.45f, z, 1.9f, 0.08f, 0.55f, 0.58f, 0.40f, 0.24f, 0f)
        mb.box(x, 0.2f + 0.75f, z + 0.25f, 1.9f, 0.45f, 0.06f, 0.55f, 0.38f, 0.22f, 0f)
        mb.box(x - 0.8f, 0.2f, z, 0.08f, 0.45f, 0.5f, 0.12f, 0.12f, 0.14f, 0f)
        mb.box(x + 0.8f, 0.2f, z, 0.08f, 0.45f, 0.5f, 0.12f, 0.12f, 0.14f, 0f)
    }

    private fun planter(mb: MeshBuilder, x: Float, z: Float, rnd: java.util.Random) {
        mb.box(x, 0.2f, z, 4f, 0.7f, 1.5f, 0.86f, 0.83f, 0.76f, 0f)
        mb.box(x, 0.9f, z, 3.6f, 0.5f, 1.2f, 0.16f, 0.46f, 0.18f, 0f)
        for (q in 0 until 9) {
            val fx = x + (rnd.nextFloat() - 0.5f) * 3.4f
            val fz = z + (rnd.nextFloat() - 0.5f) * 1.0f
            val pick = rnd.nextInt(3)
            val r = if (pick == 0) 0.9f else if (pick == 1) 0.95f else 0.95f
            val g = if (pick == 0) 0.2f else if (pick == 1) 0.4f else 0.85f
            val b = if (pick == 0) 0.3f else if (pick == 1) 0.6f else 0.2f
            mb.box(fx, 1.35f, fz, 0.3f, 0.3f, 0.3f, r, g, b, 0f)
        }
    }

    // ------------------------------------------------------------------ mosque

    private fun mosque(mb: MeshBuilder, cx: Float, cz: Float, rl: ArrayList<Float>) {
        val cr = floatArrayOf(0.94f, 0.91f, 0.83f)
        val dome = floatArrayOf(0.66f, 0.74f, 0.80f)
        val y0 = 0.3f
        mb.box(cx, 0.2f, cz, 56f, 0.1f, 56f, 0.88f, 0.84f, 0.74f, 2f)
        mb.box(cx, y0, cz, 30f, 13f, 30f, cr[0], cr[1], cr[2], 0f)
        for (t in -2..2) {
            val o = t * 5.5f
            mb.box(cx + o, y0 + 3f, cz - 15.05f, 2f, 5.5f, 0.12f, 0.22f, 0.32f, 0.42f, 0f)
            mb.box(cx + o, y0 + 3f, cz + 15.05f, 2f, 5.5f, 0.12f, 0.22f, 0.32f, 0.42f, 0f)
            mb.box(cx - 15.05f, y0 + 3f, cz + o, 0.12f, 5.5f, 2f, 0.22f, 0.32f, 0.42f, 0f)
            mb.box(cx + 15.05f, y0 + 3f, cz + o, 0.12f, 5.5f, 2f, 0.22f, 0.32f, 0.42f, 0f)
        }
        mb.cyl(cx, y0 + 13f, cz, 9.5f, 9.5f, 3f, 20, cr[0], cr[1], cr[2], 0f, true, false)
        mb.sphere(cx, y0 + 16f, cz, 9.5f, 9f, 9.5f, 10, 22, dome[0], dome[1], dome[2], 0f)
        mb.cyl(cx, y0 + 24.5f, cz, 0.25f, 0.1f, 3f, 6, 0.88f, 0.72f, 0.2f, 0f, true, false)
        mb.sphere(cx, y0 + 27.5f, cz, 0.6f, 0.8f, 0.6f, 6, 8, 0.9f, 0.75f, 0.2f, 0f)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                mb.sphere(cx + sx * 12f, y0 + 13f, cz + sz * 12f, 3.6f, 3.2f, 3.6f, 6, 12, dome[0], dome[1], dome[2], 0f)
                val mx = cx + sx * 17.5f
                val mz = cz + sz * 17.5f
                mb.cyl(mx, y0, mz, 1.5f, 1.2f, 24f, 12, cr[0], cr[1], cr[2], 0f, true, false)
                mb.cyl(mx, y0 + 24f, mz, 2.1f, 2.1f, 0.7f, 12, 0.85f, 0.82f, 0.74f, 0f, true, true)
                mb.cyl(mx, y0 + 24.7f, mz, 1.0f, 0.9f, 6f, 12, cr[0], cr[1], cr[2], 0f, true, false)
                mb.cyl(mx, y0 + 30.7f, mz, 1.25f, 0.05f, 5f, 12, dome[0] - 0.1f, dome[1] - 0.1f, dome[2] - 0.05f, 0f, false, true)
                mb.sphere(mx, y0 + 36f, mz, 0.4f, 0.5f, 0.4f, 5, 8, 0.9f, 0.75f, 0.2f, 0f)
                rl.add(mx - 1.7f); rl.add(mz - 1.7f); rl.add(mx + 1.7f); rl.add(mz + 1.7f)
            }
        }
        rl.add(cx - 15f); rl.add(cz - 15f); rl.add(cx + 15f); rl.add(cz + 15f)
    }
}
