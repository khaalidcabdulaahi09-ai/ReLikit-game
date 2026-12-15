package com.relikit.game

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

private enum class Phase { SPLASH, GAME }

class MainActivity : ComponentActivity() {
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        setContent { ReLikitApp { glView = it } }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
    }

    override fun onPause() {
        glView?.onPause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

@Composable
fun ReLikitApp(onGlView: (GLSurfaceView) -> Unit) {
    var phase by remember { mutableStateOf(Phase.SPLASH) }

    LaunchedEffect(Unit) {
        delay(2200)
        phase = Phase.GAME
    }

    Crossfade(targetState = phase, animationSpec = tween(600), label = "phase") { p ->
        when (p) {
            Phase.SPLASH -> SplashScreen()
            Phase.GAME -> GameScreen(onGlView)
        }
    }
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.relikit_logo),
            contentDescription = "ReLikit",
            modifier = Modifier
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(28.dp)),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
fun GameScreen(onGlView: (GLSurfaceView) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    setRenderer(GameRenderer())
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    onGlView(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Right side: drag to look around (rotate the camera in any direction)
        LookArea(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.55f)
        )

        Hud(Modifier.align(Alignment.TopCenter))

        Text(
            text = "ReLikit",
            color = Color(0xFFFFC107),
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 12.dp)
        )

        // Bottom-left joystick: walk in every direction
        Joystick(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 32.dp, bottom = 28.dp)
                .size(170.dp)
        )

        RunButton(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = 36.dp)
        )
    }
}

@Composable
fun LookArea(modifier: Modifier) {
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var pressed = true
                while (pressed) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id }
                    if (c == null || !c.pressed) {
                        pressed = false
                    } else {
                        val d = c.positionChange()
                        GameInput.yaw = GameInput.yaw + d.x * 0.006f
                        GameInput.pitch = (GameInput.pitch - d.y * 0.005f).coerceIn(0.05f, 1.2f)
                        c.consume()
                    }
                }
            }
        }
    )
}

@Composable
fun Joystick(modifier: Modifier) {
    var knob by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier.pointerInput(Unit) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.width * 0.32f

            fun update(pos: Offset) {
                val v = pos - center
                val len = v.getDistance()
                val clamped = if (len > radius) v * (radius / len) else v
                knob = clamped
                GameInput.joyX = clamped.x / radius
                GameInput.joyY = -clamped.y / radius
            }

            fun reset() {
                knob = Offset.Zero
                GameInput.joyX = 0f
                GameInput.joyY = 0f
            }

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                update(down.position)
                var pressed = true
                while (pressed) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id }
                    if (c == null || !c.pressed) {
                        pressed = false
                    } else {
                        update(c.position)
                        c.consume()
                    }
                }
                reset()
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(color = Color(0x40FFFFFF), radius = r)
            drawCircle(color = Color(0xAAFFFFFF), radius = r, style = Stroke(width = 4f))
            drawCircle(
                color = Color(0xDDFFFFFF),
                radius = size.minDimension * 0.17f,
                center = center + knob
            )
        }
    }
}

@Composable
fun RunButton(modifier: Modifier) {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(if (down) Color(0xCCFFC107) else Color(0x88000000))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    down = true
                    GameInput.run = true
                    tryAwaitRelease()
                    GameInput.run = false
                    down = false
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "RUN",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun Hud(modifier: Modifier) {
    Row(
        modifier = modifier.padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Chip(Color(0xFFFFC107), "125,000")
        Box(modifier = Modifier.width(10.dp))
        Chip(Color(0xFF29B6F6), "12,500")
        Box(modifier = Modifier.width(10.dp))
        Chip(Color(0xFF66BB6A), "1/50")
    }
}

@Composable
fun Chip(dot: Color, label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xAA0B1B3A))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Box(modifier = Modifier.width(6.dp))
        Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
