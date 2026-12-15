package com.relikit.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Builds the whole static city as one mesh (roads, sidewalks, buildings, parks, palms). */
object CityBuilder {
    const val P = 74f // block spacing (60 block + 14 road)

    /** Building footprints for collision: x0, z0, x1, z1 repeated. */
    @JvmField
    var rects = FloatArray(0)

    private val palette = arrayOf(
        floatArrayOf(0.55f, 0.62f, 0.70f),
        floatArrayOf(0.80f, 0.76f, 0.68f),
        floatArrayOf(0.35f, 0.45f, 0.60f),
        floatArrayOf(0.70f, 0.72f, 0.75f),
        floatArrayOf(0.82f, 0.58f, 0.44f),
        floatArrayOf(0.25f, 0.30f, 0.38f)
    )

    fun build(): MeshBuilder {
        val mb = MeshBuilder()
        val rnd = java.util.Random(20260)
        val rl = ArrayList<Float>()

        // Ground (asphalt)
        mb.flat(-900f, -900f, 900f, 900f, 0f, 0.20f, 0.21f, 0.23f)

        // Road centre dashes
        for (k in -5..4) {
            val rc = (k + 0.5f) * P
            for (zi in 0 until 85) {
                val z0 = -340f + zi * 8f
                val mid = z0 + 2f
                val m = Math.round(mid / P - 0.5f)
                val ic = (m + 0.5f) * P
                if (abs(mid - ic) < 11f) continue
                mb.flat(rc - 0.18f, z0, rc + 0.18f, z0 + 4f, 0.04f, 0.95f, 0.95f, 0.90f)
                mb.flat(z0, rc - 0.18f, z0 + 4f, rc + 0.18f, 0.04f, 0.95f, 0.95f, 0.90f)
            }
        }

        // Crosswalks
        for (k in -5..4) {
            for (m in -5..4) {
                val ix = (k + 0.5f) * P
                val iz = (m + 0.5f) * P
                for (s in 0..10) {
                    val off = -6f + s * 1.2f
                    mb.flat(ix + off - 0.3f, iz - 10.5f, ix + off + 0.3f, iz - 7.5f, 0.04f, 0.9f, 0.9f, 0.9f)
                    mb.flat(ix + off - 0.3f, iz + 7.5f, ix + off + 0.3f, iz + 10.5f, 0.04f, 0.9f, 0.9f, 0.9f)
                    mb.flat(ix - 10.5f, iz + off - 0.3f, ix - 7.5f, iz + off + 0.3f, 0.04f, 0.9f, 0.9f, 0.9f)
                    mb.flat(ix + 7.5f, iz + off - 0.3f, ix + 10.5f, iz + off + 0.3f, 0.04f, 0.9f, 0.9f, 0.9f)
                }
            }
        }

        // Blocks
        for (i in -4..4) {
            for (j in -4..4) {
                val cx = i * P
                val cz = j * P

                // sidewalk slab
                mb.box(cx, 0f, cz, 60f, 0.2f, 60f, 0.70f, 0.68f, 0.64f, 0f)

                // palms along the sidewalk
                val ts = floatArrayOf(-15f, 0f, 15f)
                for (t in ts) {
                    palm(mb, cx + t, cz - 27.8f, 6f + rnd.nextFloat() * 2f)
                    palm(mb, cx + t, cz + 27.8f, 6f + rnd.nextFloat() * 2f)
                    palm(mb, cx - 27.8f, cz + t, 6f + rnd.nextFloat() * 2f)
                    palm(mb, cx + 27.8f, cz + t, 6f + rnd.nextFloat() * 2f)
                }

                val isPark = ((i + j * 3 + 7) % 6 == 0) && !(i == 0 && j == 0)
                if (isPark) {
                    mb.box(cx, 0.2f, cz, 52f, 0.05f, 52f, 0.30f, 0.56f, 0.22f, 0f)
                    // path cross
                    mb.flat(cx - 1.5f, cz - 26f, cx + 1.5f, cz + 26f, 0.27f, 0.78f, 0.72f, 0.60f)
                    mb.flat(cx - 26f, cz - 1.5f, cx + 26f, cz + 1.5f, 0.27f, 0.78f, 0.72f, 0.60f)
                    for (q in 0 until 10) {
                        val ox = (rnd.nextFloat() - 0.5f) * 44f
                        val oz = (rnd.nextFloat() - 0.5f) * 44f
                        if (abs(ox) < 3f || abs(oz) < 3f) continue
                        palm(mb, cx + ox, cz + oz, 6f + rnd.nextFloat() * 3f)
                    }
                } else {
                    val f = max(0f, 1f - hypot(i.toFloat(), j.toFloat()) / 5f)
                    for (a in 0..1) {
                        for (b in 0..1) {
                            val bx = cx + (if (a == 0) -13.5f else 13.5f)
                            val bz = cz + (if (b == 0) -13.5f else 13.5f)
                            val w = 16f + rnd.nextFloat() * 8f
                            val dd = 16f + rnd.nextFloat() * 8f
                            val h = 14f + rnd.nextFloat() * 22f + f * rnd.nextFloat() * 85f
                            val c = palette[rnd.nextInt(palette.size)]
                            mb.box(bx, 0.2f, bz, w, h, dd, c[0], c[1], c[2], 1f)
                            // roof machinery
                            mb.box(bx, 0.2f + h, bz, w * 0.4f, 3f, dd * 0.4f, 0.30f, 0.31f, 0.33f, 0f)
                            if (h > 60f) {
                                mb.box(bx, 0.2f + h + 3f, bz, 0.6f, 14f, 0.6f, 0.8f, 0.2f, 0.2f, 0f)
                            }
                            rl.add(bx - w / 2f); rl.add(bz - dd / 2f)
                            rl.add(bx + w / 2f); rl.add(bz + dd / 2f)
                        }
                    }
                }
            }
        }

        rects = rl.toFloatArray()
        return mb
    }

    private fun palm(mb: MeshBuilder, x: Float, z: Float, h: Float) {
        mb.box(x, 0.2f, z, 0.4f, h, 0.4f, 0.45f, 0.32f, 0.20f, 0f)
        mb.box(x, 0.2f + h, z, 5.0f, 0.25f, 1.1f, 0.15f, 0.55f, 0.20f, 0f)
        mb.box(x, 0.2f + h + 0.05f, z, 1.1f, 0.25f, 5.0f, 0.18f, 0.60f, 0.22f, 0f)
        mb.box(x, 0.2f + h + 0.3f, z, 2.2f, 0.3f, 2.2f, 0.12f, 0.45f, 0.18f, 0f)
    }
}
