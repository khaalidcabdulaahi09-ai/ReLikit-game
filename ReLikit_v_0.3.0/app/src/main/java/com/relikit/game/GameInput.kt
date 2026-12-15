package com.relikit.game

/** Shared state: written by Compose (UI thread) / GL thread, read by the other side. */
object GameInput {
    @Volatile var joyX = 0f      // -1 (left) .. 1 (right)
    @Volatile var joyY = 0f      // -1 (back) .. 1 (forward)
    @Volatile var yaw = 1.5708f  // camera horizontal angle (radians)
    @Volatile var pitch = 0.22f  // camera vertical angle (radians)
    @Volatile var run = false
    @Volatile var jump = false

    // player position, written by the renderer, used by the minimap
    @Volatile var px = 4f
    @Volatile var pz = 28f
}
