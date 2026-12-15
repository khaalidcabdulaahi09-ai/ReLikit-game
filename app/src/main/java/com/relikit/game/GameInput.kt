package com.relikit.game

/** Shared input state: written by Compose (UI thread), read by the GL thread. */
object GameInput {
    @Volatile var joyX = 0f      // -1 (left) .. 1 (right)
    @Volatile var joyY = 0f      // -1 (back) .. 1 (forward)
    @Volatile var yaw = 1.5708f  // camera horizontal angle (radians)
    @Volatile var pitch = 0.30f  // camera vertical angle (radians)
    @Volatile var run = false
}
