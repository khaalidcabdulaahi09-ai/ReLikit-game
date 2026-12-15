package com.relikit.game

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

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
    val ctx = LocalContext.current
    val soon = { Toast.makeText(ctx, "Dhawaan / Coming soon", Toast.LENGTH_SHORT).show() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                GLSurfaceView(c).apply {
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

        // ---- top-left: pause, logo, minimap
        RoundBtn(
            "II", 40, soon,
            Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 10.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) { append("Re") }
                withStyle(SpanStyle(color = Color(0xFFFFC107))) { append("Likit") }
            },
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 62.dp, top = 8.dp)
        )
        MiniMap(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 58.dp)
                .size(104.dp)
        )

        // ---- top-centre: coins and gems
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(Color(0xFFFFC107), "125,000")
            Box(modifier = Modifier.width(12.dp))
            Chip(Color(0xFF4FC3F7), "12,500")
        }

        // ---- top-right: players + settings
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(Color(0xFF66BB6A), "1/50", plus = false)
            Box(modifier = Modifier.width(8.dp))
            RoundBtn("⚙", 40, soon, Modifier)
        }

        // ---- right column: Get In / Ride / Jump
        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 62.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SideButton("🚗", "Get In", soon)
            SideButton("🏍", "Ride", soon)
            SideButton("🤸", "Jump") { GameInput.jump = true }
        }

        // ---- bottom-right: fist + run
        Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionCircle("👊", false, soon)
            RunButton()
        }

        // ---- bottom-left: joystick (walk in every direction) + chat bar
        Joystick(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 26.dp, bottom = 64.dp)
                .size(150.dp)
        )
        ChatBar(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 10.dp),
            soon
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
                        GameInput.pitch = (GameInput.pitch - d.y * 0.005f).coerceIn(0.03f, 1.2f)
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
            drawCircle(color = Color(0x88222A33), radius = r)
            drawCircle(color = Color(0xAAFFFFFF), radius = r, style = Stroke(width = 3f))
            // direction arrows
            val a = r * 0.78f
            val s = r * 0.10f
            fun arrow(dx: Float, dy: Float) {
                val c = Offset(center.x + dx * a, center.y + dy * a)
                val p = Path()
                if (dx == 0f) {
                    p.moveTo(c.x, c.y + dy * s)
                    p.lineTo(c.x - s, c.y - dy * s)
                    p.lineTo(c.x + s, c.y - dy * s)
                } else {
                    p.moveTo(c.x + dx * s, c.y)
                    p.lineTo(c.x - dx * s, c.y - s)
                    p.lineTo(c.x - dx * s, c.y + s)
                }
                p.close()
                drawPath(p, Color(0xBBFFFFFF))
            }
            arrow(0f, -1f)
            arrow(0f, 1f)
            arrow(-1f, 0f)
            arrow(1f, 0f)
            drawCircle(
                color = Color(0xEEE8E8E8),
                radius = size.minDimension * 0.17f,
                center = center + knob
            )
        }
    }
}

@Composable
fun MiniMap(modifier: Modifier) {
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { tick = it }
        }
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFF4F6F48))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = tick
            val rad = size.minDimension / 2f
            val scale = rad / 75f
            val px = GameInput.px
            val pz = GameInput.pz
            val yaw = GameInput.yaw
            val fx = sin(yaw)
            val fz = -cos(yaw)
            val rx = cos(yaw)
            val rz = sin(yaw)
            fun tr(wx: Float, wz: Float): Offset {
                val dx = wx - px
                val dz = wz - pz
                return Offset(
                    center.x + (dx * rx + dz * rz) * scale,
                    center.y - (dx * fx + dz * fz) * scale
                )
            }
            val roadW = 20f * scale
            val road = Color(0xFFE6E6E6)
            for (k in -5..4) {
                val rc = (k + 0.5f) * CityBuilder.P
                drawLine(road, tr(rc, pz - 140f), tr(rc, pz + 140f), strokeWidth = roadW)
                drawLine(road, tr(px - 140f, rc), tr(px + 140f, rc), strokeWidth = roadW)
            }
            val arrow = Path()
            arrow.moveTo(center.x, center.y - 13f)
            arrow.lineTo(center.x - 8f, center.y + 9f)
            arrow.lineTo(center.x, center.y + 4f)
            arrow.lineTo(center.x + 8f, center.y + 9f)
            arrow.close()
            drawPath(arrow, Color(0xFF1E88E5))
            drawCircle(
                color = Color.White,
                radius = rad - 1.5f,
                style = Stroke(width = 3f + (t * 0L).toFloat())
            )
        }
        Text(
            text = "N",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp)
        )
    }
}

@Composable
fun RunButton() {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(if (down) Color(0xDDFFC107) else Color(0xCC15181C))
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
        Text(text = "🏃", fontSize = 32.sp)
    }
}

@Composable
fun ActionCircle(emoji: String, small: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(if (small) 56.dp else 70.dp)
            .clip(CircleShape)
            .background(Color(0xCC15181C))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = 30.sp)
    }
}

@Composable
fun SideButton(emoji: String, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC15181C))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = emoji, fontSize = 22.sp)
        Text(text = label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RoundBtn(label: String, sizeDp: Int, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xCC15181C))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun ChatBar(modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xBB15181C))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "💬", fontSize = 18.sp)
        Box(modifier = Modifier.width(8.dp))
        Text(
            text = "Type a message...",
            color = Color(0xFFCCCCCC),
            fontSize = 12.sp,
            modifier = Modifier.width(130.dp)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E88E5))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(text = "➤", color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
fun Chip(dot: Color, label: String, plus: Boolean = true) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC0B1B3A))
            .padding(start = 8.dp, end = if (plus) 4.dp else 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Box(modifier = Modifier.width(8.dp))
        Text(text = label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (plus) {
            Box(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF2ECC40)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
