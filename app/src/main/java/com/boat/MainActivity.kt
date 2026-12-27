package com.boat

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import android.graphics.Canvas as AndroidCanvas

// ================= Constants & palette =================
private const val TARGET_NAME = "ESP32_LAUNCH"
private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

private const val ST_DISCONNECTED = "Disconnected"
private const val ST_CONNECTING = "Connecting..."
private const val ST_CONNECTED = "Connected"
private const val ST_FAILED = "Failed"
private const val ST_LOST = "Link lost"

val Cyan = Color(0xFF3DD9FF)
val Teal = Color(0xFF14B8A6)
val Emerald = Color(0xFF22E07A)
val Amber = Color(0xFFFFB020)
val Crimson = Color(0xFFE11D2E)
val TextDim = Color(0xFFD0DAE8)
val PanelShape = RoundedCornerShape(28.dp)
val PlateShape = RoundedCornerShape(26.dp)

val MetalV = Brush.verticalGradient(
    listOf(Color(0xFFFAFBFC), Color(0xFFC9D0D8), Color(0xFF8A94A0), Color(0xFFDDE2E8))
)
val MetalDark = Brush.verticalGradient(
    listOf(Color(0xFFB9C1CB), Color(0xFF6C7683), Color(0xFF3B444F), Color(0xFF8A94A0))
)
val RedDome = Brush.verticalGradient(
    listOf(Color(0xFFFF7A84), Color(0xFFE11D2E), Color(0xFF9E0B18))
)

val LocalGlass = compositionLocalOf { 0.18f }

// ================= Liquid glass (clear glass, wallpaper stays visible) =================
@Composable
fun Modifier.liquid(
    shape: Shape = PanelShape,
    tint: Color = Color.White,
    tintAlpha: Float? = null
): Modifier {
    val base = tintAlpha ?: (LocalGlass.current * 0.55f)
    return this
        .clip(shape)
        .drawBehind {
            // light scrim so white text stays readable
            drawRect(Color.Black.copy(alpha = 0.12f))
            // clear glass body
            drawRect(
                Brush.linearGradient(
                    listOf(
                        tint.copy(alpha = base * 1.3f),
                        tint.copy(alpha = base * 0.30f),
                        tint.copy(alpha = base * 0.80f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            // top sheen
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                    startY = 0f, endY = size.height * 0.35f
                )
            )
            // specular glint: top-left
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = size.maxDimension * 0.55f
                )
            )
            // soft rim light: bottom-right
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width, size.height),
                    radius = size.maxDimension * 0.45f
                )
            )
        }
        .border(
            1.5.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.70f)
                )
            ),
            shape
        )
}

fun Modifier.card(): Modifier {
    val s = RoundedCornerShape(20.dp)
    return this
        .clip(s)
        .background(Color.White.copy(alpha = 0.10f))
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f))
            ),
            s
        )
}

fun Modifier.metalPlate(): Modifier = this
    .clip(PlateShape)
    .background(
        Brush.verticalGradient(
            listOf(Color(0xFF6A7583), Color(0xFF3E4752), Color(0xFF2C343E), Color(0xFF4B5562))
        )
    )
    .drawBehind {
        var y = 0f
        while (y < size.height) {
            drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
            y += 4f
        }
    }
    .border(
        2.dp,
        Brush.verticalGradient(
            listOf(Color(0xFFF2F4F7), Color(0xFF7F8A97), Color(0xFFE0E5EA))
        ),
        PlateShape
    )

private fun two(n: Int): String = abs(n).toString().padStart(2, '0')

fun buildPacket(t: Int, s: Int): String =
    (if (t >= 0) "F" else "B") + two(t) + (if (s >= 0) "R" else "L") + two(s)

private fun polar(c: Offset, r: Float, deg: Float): Offset {
    val a = Math.toRadians(deg.toDouble())
    return Offset(c.x + (r * sin(a)).toFloat(), c.y - (r * cos(a)).toFloat())
}

data class Dev(val name: String, val address: String)

// ================= Activity =================
@SuppressLint("MissingPermission")
class MainActivity : ComponentActivity() {

    private val prefs by lazy { getSharedPreferences("boat", MODE_PRIVATE) }

    // control state
    private var throttle by mutableIntStateOf(0)       // -99..99  (+F / -B)
    private var steer by mutableIntStateOf(0)          // -60..60  (+R / -L)
    private var powerOn by mutableStateOf(true)

    // settings state
    private var maxThrottle by mutableIntStateOf(99)
    private var maxSteer by mutableIntStateOf(60)
    private var wheelLock by mutableIntStateOf(135)
    private var dim by mutableIntStateOf(0)
    private var glassPct by mutableIntStateOf(18)
    private var autoOff by mutableStateOf(false)
    private var wallVersion by mutableIntStateOf(0)
    private var showSettings by mutableStateOf(false)
    private var showPicker by mutableStateOf(false)
    private var editorBmp by mutableStateOf<Bitmap?>(null)

    // bluetooth state
    private var btOn by mutableStateOf(false)
    private var paired by mutableStateOf<List<BluetoothDevice>>(emptyList())
    private var selected by mutableStateOf<BluetoothDevice?>(null)
    private var connected by mutableStateOf(false)
    private var status by mutableStateOf(ST_DISCONNECTED)
    private var deviceName by mutableStateOf("")

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var outStream: OutputStream? = null

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refreshPaired()
        }

    private val enableLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshPaired()
        }

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) loadForEditor(uri)
        }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshPaired()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val ctl = WindowInsetsControllerCompat(window, window.decorView)
        ctl.hide(WindowInsetsCompat.Type.systemBars())
        ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        maxThrottle = prefs.getInt("maxT", 99).coerceIn(10, 99)
        maxSteer = prefs.getInt("maxS", 60).coerceIn(10, 60)
        wheelLock = prefs.getInt("lock", 135).coerceIn(60, 180)
        dim = prefs.getInt("dim2", 0).coerceIn(0, 80)
        glassPct = prefs.getInt("glass", 18).coerceIn(5, 40)
        autoOff = prefs.getBoolean("autoOff", false)

        askPermissions()

        setContent {
            // 100 ms sender: send on change, plus keepalive every 250 ms
            LaunchedEffect(Unit) {
                var last = ""
                var lastTime = 0L
                while (true) {
                    delay(100)
                    if (connected) {
                        val pkt = buildPacket(throttle, steer)
                        val now = SystemClock.elapsedRealtime()
                        if (pkt != last || now - lastTime >= 250) {
                            val ok = withContext(Dispatchers.IO) { write(pkt) }
                            if (ok) {
                                last = pkt
                                lastTime = now
                            } else {
                                connectionLost()
                            }
                        }
                    } else {
                        last = ""
                    }
                }
            }

            val wall by produceState<ImageBitmap?>(null, wallVersion) {
                value = withContext(Dispatchers.IO) {
                    val f = File(filesDir, "wallpaper.jpg")
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
                }
            }

            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalGlass provides glassPct / 100f) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF06101F))) {
                        // original wallpaper, no blur
                        val w = wall
                        if (w != null) {
                            Image(
                                bitmap = w,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            DefaultWallpaper()
                        }
                        if (dim > 0) {
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim / 100f)))
                        }

                        val devs = paired.map { Dev(it.name ?: it.address, it.address) }

                        BoatScreen(
                            status = status,
                            connected = connected,
                            deviceName = deviceName,
                            devices = devs,
                            selectedAddr = selected?.address,
                            throttle = throttle,
                            steer = steer,
                            powerOn = powerOn,
                            autoOff = autoOff,
                            maxThrottle = maxThrottle,
                            maxSteer = maxSteer,
                            lockDeg = wheelLock,
                            onOpenPicker = { openPicker() },
                            onThrottle = { if (powerOn) throttle = it.coerceIn(-maxThrottle, maxThrottle) },
                            onSteer = { steer = it },
                            onPower = { on ->
                                powerOn = on
                                if (!on) emergencyStop()
                            },
                            onConnect = { connectSelected() },
                            onStop = { emergencyStop() },
                            onSettings = { showSettings = true }
                        )

                        AnimatedVisibility(
                            visible = showSettings,
                            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 3 }),
                            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 3 })
                        ) {
                            SettingsOverlay(
                                status = status,
                                connected = connected,
                                deviceName = deviceName,
                                maxThrottle = maxThrottle,
                                maxSteer = maxSteer,
                                wheelLock = wheelLock,
                                dim = dim,
                                glass = glassPct,
                                autoOff = autoOff,
                                onAutoOff = { v ->
                                    autoOff = v
                                    prefs.edit().putBoolean("autoOff", v).apply()
                                },
                                onMaxThrottle = { v ->
                                    maxThrottle = v.coerceIn(10, 99)
                                    throttle = throttle.coerceIn(-maxThrottle, maxThrottle)
                                    prefs.edit().putInt("maxT", maxThrottle).apply()
                                },
                                onMaxSteer = { v ->
                                    maxSteer = v.coerceIn(10, 60)
                                    prefs.edit().putInt("maxS", maxSteer).apply()
                                },
                                onWheelLock = { v ->
                                    wheelLock = v.coerceIn(60, 180)
                                    prefs.edit().putInt("lock", wheelLock).apply()
                                },
                                onDim = { v ->
                                    dim = v.coerceIn(0, 80)
                                    prefs.edit().putInt("dim2", dim).apply()
                                },
                                onGlass = { v ->
                                    glassPct = v.coerceIn(5, 40)
                                    prefs.edit().putInt("glass", glassPct).apply()
                                },
                                onOpenPicker = { openPicker() },
                                onPickWallpaper = { pickImage.launch("image/*") },
                                onResetWallpaper = {
                                    File(filesDir, "wallpaper.jpg").delete()
                                    wallVersion++
                                },
                                onClose = { showSettings = false }
                            )
                        }

                        AnimatedVisibility(
                            visible = showPicker,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            DevicePicker(
                                btOn = btOn,
                                devices = devs,
                                selectedAddr = selected?.address,
                                connected = connected,
                                onSelect = { d ->
                                    if (!connected) selected = paired.firstOrNull { it.address == d.address }
                                },
                                onTurnOn = { onBtRowClick() },
                                onConnect = {
                                    showPicker = false
                                    connectSelected()
                                },
                                onClose = { showPicker = false }
                            )
                        }

                        val eb = editorBmp
                        if (eb != null) {
                            WallpaperEditor(
                                src = eb,
                                onSave = { saveWallpaper(it) },
                                onCancel = { editorBmp = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this, btReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        refreshPaired()
    }

    override fun onStop() {
        super.onStop()
        try { unregisterReceiver(btReceiver) } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        closeQuiet()
    }

    // ---------- helpers ----------
    private fun toast(m: String) = runOnUiThread {
        Toast.makeText(this, m, Toast.LENGTH_LONG).show()
    }

    private fun adapter(): BluetoothAdapter? =
        (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private fun hasBtPerm(): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun askPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            val need = listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            ).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (need.isNotEmpty()) permLauncher.launch(need.toTypedArray())
        }
    }

    private fun refreshPaired() {
        val a = adapter()
        btOn = a?.isEnabled == true
        if (a == null || !btOn || !hasBtPerm()) {
            paired = emptyList()
            return
        }
        try {
            val list = a.bondedDevices.orEmpty().sortedWith(
                compareBy<BluetoothDevice>({ it.name != TARGET_NAME }, { it.name ?: "" })
            )
            paired = list
            val cur = selected
            if (cur == null || list.none { it.address == cur.address }) {
                selected = list.firstOrNull { it.name == TARGET_NAME } ?: list.firstOrNull()
            }
        } catch (e: SecurityException) {
            paired = emptyList()
        }
    }

    private fun openPicker() {
        if (!hasBtPerm()) askPermissions()
        refreshPaired()
        showPicker = true
    }

    private fun onBtRowClick() {
        if (!hasBtPerm()) {
            askPermissions()
            return
        }
        if (adapter()?.isEnabled != true) {
            try {
                enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (e: Exception) {
                toast("Please turn Bluetooth on from phone settings")
            }
        } else {
            refreshPaired()
        }
    }

    // ---------- protocol ----------
    @Synchronized
    private fun write(text: String): Boolean {
        val o = outStream ?: return false
        return try {
            o.write(text.toByteArray(Charsets.US_ASCII))
            o.flush()
            true
        } catch (e: IOException) {
            false
        }
    }

    private fun emergencyStop() {
        throttle = 0
        if (connected) Thread { write("S") }.start()
    }

    // ---------- connection ----------
    private fun connectSelected() {
        if (connected) {
            disconnect()
            return
        }
        if (status == ST_CONNECTING) return
        if (!hasBtPerm()) {
            askPermissions()
            return
        }
        if (adapter()?.isEnabled != true) {
            onBtRowClick()
            return
        }
        val d = selected
        if (d == null) {
            toast("Pair $TARGET_NAME in phone Bluetooth settings first")
            return
        }
        connectTo(d)
    }

    private fun connectTo(d: BluetoothDevice) {
        status = ST_CONNECTING
        deviceName = d.name ?: d.address
        throttle = 0
        steer = 0
        Thread {
            var s: BluetoothSocket? = null
            var ok = false
            try {
                adapter()?.cancelDiscovery()
                s = d.createRfcommSocketToServiceRecord(SPP_UUID)
                s.connect()
                ok = true
            } catch (e: Exception) {
                try { s?.close() } catch (_: Exception) {}
                try {
                    s = d.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                    s.connect()
                    ok = true
                } catch (e2: Exception) {
                    try { s?.close() } catch (_: Exception) {}
                }
            }
            if (ok && s != null) {
                socket = s
                outStream = s.outputStream
                connected = true
                status = ST_CONNECTED
            } else {
                closeQuiet()
                connected = false
                status = ST_FAILED
            }
        }.start()
    }

    private fun disconnect() {
        throttle = 0
        steer = 0
        Thread {
            write("S")
            closeQuiet()
            connected = false
            status = ST_DISCONNECTED
        }.start()
    }

    private fun connectionLost() {
        closeQuiet()
        connected = false
        throttle = 0
        steer = 0
        status = ST_LOST
    }

    private fun closeQuiet() {
        try { outStream?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        outStream = null
        socket = null
    }

    // ---------- wallpaper ----------
    private fun loadForEditor(uri: Uri) {
        Thread {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 3600 || bounds.outHeight / sample > 3600) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                var bmp = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (bmp == null) {
                    toast("Could not read that image")
                    return@Thread
                }
                val rot = try {
                    contentResolver.openInputStream(uri)?.use { st ->
                        when (ExifInterface(st).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                            6 -> 90f
                            3 -> 180f
                            8 -> 270f
                            else -> 0f
                        }
                    } ?: 0f
                } catch (e: Exception) {
                    0f
                }
                if (rot != 0f) {
                    val m = Matrix().apply { postRotate(rot) }
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                }
                editorBmp = bmp
            } catch (e: Exception) {
                toast("Photo failed: ${e.message}")
            }
        }.start()
    }

    private fun saveWallpaper(bmp: Bitmap) {
        Thread {
            try {
                File(filesDir, "wallpaper.jpg").outputStream().use {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 100, it)
                }
                wallVersion++
                editorBmp = null
                toast("Wallpaper saved")
            } catch (e: Exception) {
                toast("Save failed: ${e.message}")
            }
        }.start()
    }
}

// ================= Main screen =================
@Composable
fun BoatScreen(
    status: String,
    connected: Boolean,
    deviceName: String,
    devices: List<Dev>,
    selectedAddr: String?,
    throttle: Int,
    steer: Int,
    powerOn: Boolean,
    autoOff: Boolean,
    maxThrottle: Int,
    maxSteer: Int,
    lockDeg: Int,
    onOpenPicker: () -> Unit,
    onThrottle: (Int) -> Unit,
    onSteer: (Int) -> Unit,
    onPower: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onStop: () -> Unit,
    onSettings: () -> Unit
) {
    Row(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---------- LEFT: full metal throttle ----------
        Column(
            Modifier
                .width(124.dp)
                .fillMaxHeight()
                .metalPlate()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PowerToggle(powerOn, onPower)
            Spacer(Modifier.height(4.dp))
            Text("FWD", color = Emerald, fontSize = 12.sp, fontWeight = FontWeight.Black)
            ThrottleSlider(
                value = throttle,
                maxV = maxThrottle,
                enabled = powerOn,
                autoOff = autoOff,
                onChange = onThrottle,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            Text("BACK", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }

        // ---------- CENTER: info card ----------
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .liquid()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val col = when (status) {
                ST_CONNECTED -> Emerald
                ST_CONNECTING -> Amber
                ST_FAILED, ST_LOST -> Crimson
                else -> TextDim
            }
            val headerName = if (connected) deviceName
            else devices.firstOrNull { it.address == selectedAddr }?.name ?: "No device"

            Row(verticalAlignment = Alignment.CenterVertically) {
                val bs = RoundedCornerShape(14.dp)
                Row(
                    Modifier
                        .clip(bs)
                        .background(col.copy(alpha = 0.20f))
                        .border(2.dp, col, bs)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BtIcon(col, 20.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(status, color = col, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "$headerName (Paired)",
                    color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }

            // paired devices row -> opens picker window
            Row(
                Modifier
                    .fillMaxWidth()
                    .card()
                    .clickable(onClick = onOpenPicker)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BtIcon(Color(0xFF7CC0FF), 30.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Bluetooth / Paired Devices", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        if (devices.isEmpty()) "Tap to open paired devices"
                        else "PAIRED DEVICES: " + devices.joinToString("  •  ") { it.name },
                        color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text("›", color = TextDim, fontSize = 30.sp)
            }

            // steer + tx
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val a = abs(steer)
                val side = when {
                    steer > 0 -> "R "
                    steer < 0 -> "L "
                    else -> ""
                }
                Text(
                    "STEER: $side$a° / $maxSteer°",
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TX: ", color = TextDim, fontSize = 18.sp)
                    Text(
                        buildPacket(throttle, steer),
                        color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPill(
                    text = if (connected) "DISCONNECT" else "CONNECT",
                    tint = if (connected) Color(0xFF64748B) else Color(0xFF6C5CE7),
                    modifier = Modifier.weight(1.25f),
                    icon = { BtIcon(Color.White, 18.dp) },
                    onClick = onConnect
                )
                MetalStopButton(Modifier.weight(1f), onStop)
                GlassPill(
                    text = "SETTINGS",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.weight(1.2f),
                    icon = { GearIcon(Color.White) },
                    onClick = onSettings
                )
            }
        }

        // ---------- RIGHT: metal steering wheel ----------
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            SteeringWheel(
                steer = steer,
                maxSteer = maxSteer,
                lockDeg = lockDeg,
                onSteer = onSteer,
                modifier = Modifier
                    .fillMaxHeight(0.94f)
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
            )
        }
    }
}

// ================= Device picker (liquid glass window) =================
@Composable
fun DevicePicker(
    btOn: Boolean,
    devices: List<Dev>,
    selectedAddr: String?,
    connected: Boolean,
    onSelect: (Dev) -> Unit,
    onTurnOn: () -> Unit,
    onConnect: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.22f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
            .windowInsetsPadding(WindowInsets.displayCutout),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.62f)
                .fillMaxHeight(0.88f)
                .liquid(RoundedCornerShape(32.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BtIcon(Color(0xFF7CC0FF), 28.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Paired Devices", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(
                        if (btOn) "Select a device, then press CONNECT" else "Bluetooth is OFF",
                        color = if (btOn) TextDim else Amber, fontSize = 12.sp
                    )
                }
                GlassPill("✕", Color(0xFFCBD5E1), Modifier.width(56.dp), onClick = onClose)
            }
            Spacer(Modifier.height(12.dp))

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!btOn) {
                    Text(
                        "Turn Bluetooth on to see paired devices.",
                        color = TextDim, fontSize = 14.sp, modifier = Modifier.padding(8.dp)
                    )
                } else if (devices.isEmpty()) {
                    Text(
                        "No paired devices. Pair $TARGET_NAME in phone Bluetooth settings first.",
                        color = TextDim, fontSize = 14.sp, modifier = Modifier.padding(8.dp)
                    )
                }
                devices.forEach { d ->
                    val sel = d.address == selectedAddr
                    val rs = RoundedCornerShape(20.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(rs)
                            .background(if (sel) Teal.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f))
                            .border(if (sel) 2.dp else 1.dp, if (sel) Cyan else Color.White.copy(alpha = 0.30f), rs)
                            .clickable { onSelect(d) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BtIcon(if (sel) Cyan else TextDim, 26.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(d.address, color = TextDim, fontSize = 12.sp)
                        }
                        if (sel) Text("✓", color = Cyan, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!btOn) {
                    GlassPill("TURN ON", Amber, Modifier.weight(1f), onClick = onTurnOn)
                }
                GlassPill("CANCEL", Color(0xFFCBD5E1), Modifier.weight(1f), onClick = onClose)
                GlassPill(
                    text = if (connected) "DISCONNECT" else "CONNECT",
                    tint = if (connected) Color(0xFF64748B) else Color(0xFF6C5CE7),
                    modifier = Modifier.weight(1.3f),
                    onClick = onConnect
                )
            }
        }
    }
}

// ================= Settings (half-screen liquid glass window) =================
@Composable
fun SettingsOverlay(
    status: String,
    connected: Boolean,
    deviceName: String,
    maxThrottle: Int,
    maxSteer: Int,
    wheelLock: Int,
    dim: Int,
    glass: Int,
    autoOff: Boolean,
    onAutoOff: (Boolean) -> Unit,
    onMaxThrottle: (Int) -> Unit,
    onMaxSteer: (Int) -> Unit,
    onWheelLock: (Int) -> Unit,
    onDim: (Int) -> Unit,
    onGlass: (Int) -> Unit,
    onOpenPicker: () -> Unit,
    onPickWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.18f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
            .windowInsetsPadding(WindowInsets.displayCutout)
    ) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .padding(10.dp)
                .liquid(RoundedCornerShape(32.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GearIcon(Color.White)
                Spacer(Modifier.width(10.dp))
                Text("Settings", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                GlassPill("DONE", Color(0xFF22C55E), Modifier.width(100.dp), onClick = onClose)
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Bluetooth connectivity (liquid glass)
                val col = when (status) {
                    ST_CONNECTED -> Emerald
                    ST_CONNECTING -> Amber
                    ST_FAILED, ST_LOST -> Crimson
                    else -> TextDim
                }
                Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
                    Text("Bluetooth connectivity", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(col, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (connected) "$status - $deviceName" else status,
                            color = col, fontSize = 14.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GlassPill(
                        "PAIRED DEVICES", Color(0xFF6C5CE7), Modifier.fillMaxWidth(),
                        icon = { BtIcon(Color.White, 18.dp) }, onClick = onOpenPicker
                    )
                }

                // throttle mode
                Row(Modifier.fillMaxWidth().card().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Throttle auto-off", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (autoOff) "ON: angul chharle throttle 0 (stop) hoye jabe"
                            else "OFF: jekhane chharben (up/down) sekhanei latch thakbe",
                            color = TextDim, fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    LiquidSwitch(autoOff, onAutoOff)
                }

                SettingStep(
                    "Throttle limit",
                    "Maximum F/B value sent (ESP accepts up to 99)",
                    maxThrottle, 10, 99, "", onMaxThrottle
                )
                SettingStep(
                    "Servo / steering range",
                    "Maximum L/R value sent (60 = full rudder swing set in ESP code)",
                    maxSteer, 10, 60, "", onMaxSteer
                )
                SettingStep(
                    "Wheel rotation for full steering",
                    "Degrees to rotate the wheel to reach the steering limit",
                    wheelLock, 60, 180, "°", onWheelLock
                )
                SettingStep(
                    "Glass strength",
                    "Higher = more frosted, lower = clearer",
                    glass, 5, 40, "%", onGlass
                )
                Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
                    Text("Wallpaper", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Pick a photo, then crop, zoom and rotate before saving (full quality)", color = TextDim, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassPill("CHOOSE & EDIT", Color(0xFF6C5CE7), Modifier.weight(1f), onClick = onPickWallpaper)
                        GlassPill("RESET", Color(0xFFCBD5E1), Modifier.weight(1f), onClick = onResetWallpaper)
                    }
                }
                SettingStep(
                    "Wallpaper dim",
                    "0 = original wallpaper. Increase only if controls are hard to read",
                    dim, 0, 80, "%", onDim
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun SettingStep(
    title: String,
    desc: String,
    value: Int,
    min: Int,
    maxV: Int,
    unit: String,
    onChange: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth().card().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(desc, color = TextDim, fontSize = 12.sp)
            }
            Text("$value$unit", color = Cyan, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepBtn("−") { onChange((value - 1).coerceIn(min, maxV)) }
            Slider(
                value = value.toFloat(),
                onValueChange = { onChange(it.roundToInt().coerceIn(min, maxV)) },
                valueRange = min.toFloat()..maxV.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Cyan,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
            )
            StepBtn("+") { onChange((value + 1).coerceIn(min, maxV)) }
        }
    }
}

@Composable
fun StepBtn(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun LiquidSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier
            .size(width = 58.dp, height = 34.dp)
            .clip(CircleShape)
            .background(if (on) Emerald.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.18f))
            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            .clickable { onChange(!on) }
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .align(if (on) Alignment.CenterEnd else Alignment.CenterStart)
                .size(28.dp)
                .clip(CircleShape)
                .background(MetalV)
        )
    }
}

// ================= Wallpaper editor (crop / zoom / rotate, full quality) =================
@Composable
fun WallpaperEditor(
    src: Bitmap,
    onSave: (Bitmap) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)
    val img = remember(src) { src.asImageBitmap() }
    val iw = src.width.toFloat()
    val ih = src.height.toFloat()

    var q by remember { mutableIntStateOf(0) }            // number of 90° turns
    var rot by remember { mutableFloatStateOf(0f) }       // total rotation (deg)
    var zoomM by remember { mutableFloatStateOf(1f) }     // zoom over "cover" scale
    var off by remember { mutableStateOf(Offset.Zero) }   // pan in screen px

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val a = if (abs(q) % 2 == 0) iw else ih
        val b = if (abs(q) % 2 == 0) ih else iw
        val base = max(wPx / a, hPx / b)
        val sc = base * zoomM

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, gestureRot ->
                        zoomM = (zoomM * zoom).coerceIn(0.5f, 6f)
                        rot += gestureRot
                        off += pan
                    }
                }
        ) {
            withTransform({
                translate(size.width / 2f + off.x, size.height / 2f + off.y)
                rotate(rot, Offset.Zero)
                scale(sc, sc, Offset.Zero)
            }) {
                drawImage(img, topLeft = Offset(-iw / 2f, -ih / 2f))
            }
        }

        // top bar
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPill("CANCEL", Color(0xFFCBD5E1), Modifier.width(120.dp), onClick = onCancel)
            Text(
                "Drag to move  •  Pinch to zoom  •  Twist to rotate\nWhat you see = saved wallpaper",
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            GlassPill("SAVE", Color(0xFF22C55E), Modifier.width(120.dp), onClick = {
                val k = (3200f / wPx).coerceAtLeast(1f)
                val outW = (wPx * k).roundToInt().coerceAtLeast(1)
                val outH = (hPx * k).roundToInt().coerceAtLeast(1)
                val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val cv = AndroidCanvas(out)
                cv.drawColor(android.graphics.Color.BLACK)
                val m = Matrix()
                m.postTranslate(-iw / 2f, -ih / 2f)
                m.postScale(sc * k, sc * k)
                m.postRotate(rot)
                m.postTranslate(wPx * k / 2f + off.x * k, hPx * k / 2f + off.y * k)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
                cv.drawBitmap(src, m, paint)
                onSave(out)
            })
        }

        // bottom tools
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(12.dp)
                .liquid(RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Zoom", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(52.dp))
                Slider(
                    value = zoomM,
                    onValueChange = { zoomM = it },
                    valueRange = 0.5f..6f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Cyan,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                GlassPill("⟲ 90°", Color(0xFFCBD5E1), Modifier.width(92.dp), onClick = {
                    val fine = rot - q * 90f
                    q -= 1
                    rot = q * 90f + fine
                    zoomM = 1f
                    off = Offset.Zero
                })
                Spacer(Modifier.width(8.dp))
                GlassPill("90° ⟳", Color(0xFFCBD5E1), Modifier.width(92.dp), onClick = {
                    val fine = rot - q * 90f
                    q += 1
                    rot = q * 90f + fine
                    zoomM = 1f
                    off = Offset.Zero
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tilt", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(52.dp))
                Slider(
                    value = (rot - q * 90f).coerceIn(-45f, 45f),
                    onValueChange = { rot = q * 90f + it },
                    valueRange = -45f..45f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Cyan,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                GlassPill("RESET", Color(0xFFF59E0B), Modifier.width(192.dp), onClick = {
                    q = 0
                    rot = 0f
                    zoomM = 1f
                    off = Offset.Zero
                })
            }
        }
    }
}

// ================= Components =================
@Composable
fun GlassPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier
            .height(48.dp)
            .liquid(CircleShape, tint, 0.50f)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun MetalStopButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(54.dp)
            .clip(CircleShape)
            .background(MetalV)
            .padding(4.dp)
            .clip(CircleShape)
            .background(RedDome)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("STOP", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
    }
}

@Composable
fun BtIcon(color: Color, iconSize: Dp) {
    Canvas(Modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.25f, h * 0.30f)
            lineTo(w * 0.75f, h * 0.70f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.75f, h * 0.30f)
            lineTo(w * 0.25f, h * 0.70f)
        }
        drawPath(p, color, style = Stroke(w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GearIcon(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val c = center
        val r = size.minDimension / 2f
        for (i in 0 until 8) {
            val a = i * 45f
            drawLine(
                color = color,
                start = polar(c, r * 0.60f, a),
                end = polar(c, r * 0.96f, a),
                strokeWidth = r * 0.32f,
                cap = StrokeCap.Butt
            )
        }
        drawCircle(color, radius = r * 0.68f, center = c, style = Stroke(r * 0.28f))
    }
}

@Composable
fun PowerToggle(on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle(!on) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(38.dp)) {
            val c = center
            val r = size.minDimension / 2f
            drawCircle(brush = MetalV, radius = r, center = c)
            drawCircle(Color(0xFF59626E), radius = r, center = c, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xFF2E3742), radius = r * 0.42f, center = c)
            val dir = if (on) -1f else 1f
            val tip = Offset(c.x, c.y + dir * r * 0.78f)
            drawLine(color = Color(0xFF39424D), start = c, end = tip, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color = Color(0xFFE9EDF1), start = c, end = tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Color(0xFFF5F7F9), radius = 5.5.dp.toPx(), center = tip)
        }
        Spacer(Modifier.width(6.dp))
        Column {
            Text("POWER", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(
                if (on) "ENABLE" else "LOCKED",
                color = if (on) Emerald else Crimson,
                fontSize = 11.sp, fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun DefaultWallpaper() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF2A6FB0), Color(0xFF0B2A4A), Color(0xFF050D1A))
            )
        )
        val w = size.width
        val h = size.height
        for (i in 0 until 7) {
            val baseY = h * (0.38f + i * 0.09f)
            val amp = h * 0.012f * (1f + i * 0.45f)
            val p = Path()
            p.moveTo(0f, baseY)
            var x = 0f
            while (x <= w) {
                p.lineTo(x, baseY + sin((x / w) * 6.28318f * (2f + i) + i) * amp)
                x += 10f
            }
            drawPath(p, Cyan.copy(alpha = 0.14f), style = Stroke(2.dp.toPx()))
        }
    }
}

// ================= Throttle (full metal; latch or auto-off) =================
@Composable
fun ThrottleSlider(
    value: Int,
    maxV: Int,
    enabled: Boolean,
    autoOff: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest by rememberUpdatedState(value)

    BoxWithConstraints(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .pointerInput(maxV, enabled, autoOff) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!enabled) return@awaitEachGesture
                    val pad = 30.dp.toPx()
                    val h = size.height.toFloat()
                    val span = h - 2f * pad
                    val dead = (maxV / 40).coerceAtLeast(1)
                    val thumbY = pad + (0.5f - (latest.toFloat() / maxV) / 2f) * span
                    val grab = if (abs(down.position.y - thumbY) <= 48.dp.toPx()) thumbY - down.position.y else 0f

                    fun conv(y: Float): Int {
                        val t = ((y + grab - pad) / span).coerceIn(0f, 1f)
                        val v = ((0.5f - t) * 2f * maxV).roundToInt().coerceIn(-maxV, maxV)
                        return if (abs(v) <= dead) 0 else v
                    }

                    onChange(conv(down.position.y))
                    down.consume()
                    do {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull()
                        if (c != null) {
                            onChange(conv(c.position.y))
                            c.consume()
                        }
                    } while (ev.changes.any { it.pressed })
                    // latch: value stays. auto-off: release -> 0
                    if (autoOff) onChange(0)
                }
            }
    ) {
        val density = LocalDensity.current
        val hPx = with(density) { maxHeight.toPx() }
        val padPx = with(density) { 30.dp.toPx() }
        val thumbHPx = with(density) { 50.dp.toPx() }
        val span = hPx - 2f * padPx
        val frac = value.toFloat() / maxV
        val thumbCenter = padPx + (0.5f - frac / 2f) * span
        val accent = if (value < 0) Amber else Cyan

        Canvas(Modifier.fillMaxSize()) {
            val pad = 30.dp.toPx()
            val sp = size.height - 2f * pad
            val cx = size.width / 2f
            val railW = 20.dp.toPx()

            // chrome rail
            drawRoundRect(
                brush = MetalDark,
                topLeft = Offset(cx - railW / 2f, pad),
                size = Size(railW, sp),
                cornerRadius = CornerRadius(railW / 2f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.5f),
                topLeft = Offset(cx - railW / 2f, pad),
                size = Size(railW, sp),
                cornerRadius = CornerRadius(railW / 2f),
                style = Stroke(1.5.dp.toPx())
            )
            // dark groove
            val grooveW = 9.dp.toPx()
            drawRoundRect(
                color = Color(0xFF05090F),
                topLeft = Offset(cx - grooveW / 2f, pad + 3.dp.toPx()),
                size = Size(grooveW, sp - 6.dp.toPx()),
                cornerRadius = CornerRadius(grooveW / 2f)
            )

            // engraved metal ticks
            for (i in -10..10) {
                val y = pad + (0.5f - i / 20f) * sp
                val major = i % 5 == 0
                val len = if (major) 14.dp.toPx() else 8.dp.toPx()
                val col = if (major) Color(0xFFF1F4F7) else Color(0xFFA9B3BF)
                val sw = if (major) 2.5.dp.toPx() else 1.5.dp.toPx()
                val gap = railW / 2f + 3.dp.toPx()
                drawLine(color = Color.Black.copy(alpha = 0.45f), start = Offset(cx - gap - len, y + 1.5f), end = Offset(cx - gap, y + 1.5f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = Color.Black.copy(alpha = 0.45f), start = Offset(cx + gap, y + 1.5f), end = Offset(cx + gap + len, y + 1.5f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = col, start = Offset(cx - gap - len, y), end = Offset(cx - gap, y), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = col, start = Offset(cx + gap, y), end = Offset(cx + gap + len, y), strokeWidth = sw, cap = StrokeCap.Round)
            }

            // glowing fill from center to thumb
            val midY = size.height / 2f
            val ty = pad + (0.5f - value.toFloat() / maxV / 2f) * sp
            val top = min(midY, ty)
            val bottom = max(midY, ty)
            if (bottom - top > 1f) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(cx - 8.dp.toPx(), top),
                    size = Size(16.dp.toPx(), bottom - top),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - grooveW / 2f + 1.dp.toPx(), top),
                    size = Size(grooveW - 2.dp.toPx(), bottom - top),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }

        // full metal knob with grip grooves
        val ts = RoundedCornerShape(14.dp)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (thumbCenter - thumbHPx / 2f).roundToInt()) }
                .size(width = 96.dp, height = 50.dp)
                .clip(ts)
                .background(MetalV)
                .border(2.dp, Color(0xFF59626E), ts)
                .border(4.dp, Color.White.copy(alpha = 0.35f), ts),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 0 until 4) {
                    val xl = size.width * (0.07f + i * 0.035f)
                    val xr = size.width * (0.86f + i * 0.035f)
                    drawLine(Color(0xFF59626E).copy(alpha = 0.8f), Offset(xl, size.height * 0.22f), Offset(xl, size.height * 0.78f), 1.6.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.8f), Offset(xl + 2f, size.height * 0.22f), Offset(xl + 2f, size.height * 0.78f), 1.dp.toPx())
                    drawLine(Color(0xFF59626E).copy(alpha = 0.8f), Offset(xr, size.height * 0.22f), Offset(xr, size.height * 0.78f), 1.6.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.8f), Offset(xr + 2f, size.height * 0.22f), Offset(xr + 2f, size.height * 0.78f), 1.dp.toPx())
                }
            }
            val label = if (value < 0) "−${abs(value)}%" else "$value%"
            Text(label, color = Color(0xFF1B2430), fontSize = 19.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ================= Steering wheel (thick metal, auto-center) =================
@Composable
fun SteeringWheel(
    steer: Int,
    maxSteer: Int,
    lockDeg: Int,
    onSteer: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var deg by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val needle = steer.toFloat() / maxSteer * 120f

    BoxWithConstraints(modifier) {
        val s = maxHeight

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(lockDeg, maxSteer) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        job?.cancel()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        fun ang(p: Offset): Float =
                            Math.toDegrees(atan2((p.x - cx).toDouble(), -(p.y - cy).toDouble())).toFloat()

                        val base = deg
                        val start = ang(down.position)
                        down.consume()
                        do {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull()
                            if (c != null) {
                                var d = ang(c.position) - start
                                while (d > 180f) d -= 360f
                                while (d < -180f) d += 360f
                                deg = (base + d).coerceIn(-lockDeg.toFloat(), lockDeg.toFloat())
                                onSteer(
                                    (deg / lockDeg * maxSteer).roundToInt().coerceIn(-maxSteer, maxSteer)
                                )
                                c.consume()
                            }
                        } while (ev.changes.any { it.pressed })

                        // release: value -> 0 and wheel springs back to center
                        onSteer(0)
                        job = scope.launch {
                            animate(
                                initialValue = deg,
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.6f,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) { v, _ -> deg = v }
                        }
                    }
                }
        ) {
            val sz = size.minDimension
            val c = center
            val chrome = Brush.sweepGradient(
                listOf(
                    Color(0xFFF7F9FB), Color(0xFF7F8A97), Color(0xFFE9EDF1),
                    Color(0xFF5F6A77), Color(0xFFF7F9FB)
                ),
                center = c
            )

            // outer chrome bezel (thick)
            drawCircle(brush = chrome, radius = sz * 0.45f, center = c, style = Stroke(sz * 0.10f))
            drawCircle(Color.Black.copy(alpha = 0.40f), radius = sz * 0.50f, center = c, style = Stroke(sz * 0.006f))
            for (i in 0 until 12) {
                val p = polar(c, sz * 0.45f, i * 30f + 15f)
                drawCircle(Color(0xFFE3E7EC), radius = sz * 0.017f, center = p)
                drawCircle(Color(0xFF55606C), radius = sz * 0.009f, center = p)
            }

            // dial face
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF2B3542), Color(0xFF0D131C)),
                    center = c, radius = sz * 0.40f
                ),
                radius = sz * 0.40f, center = c
            )

            // gauge ticks
            for (i in 0..24) {
                val a = -120f + i * 10f
                val major = (i % 3 == 0)
                val len = if (major) sz * 0.045f else sz * 0.028f
                drawLine(
                    color = if (major) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.5f),
                    start = polar(c, sz * 0.385f, a),
                    end = polar(c, sz * 0.385f - len, a),
                    strokeWidth = if (major) 3.dp.toPx() else 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // rotating thick metal steering wheel
            rotate(degrees = deg, pivot = c) {
                for (a in listOf(0f, 115f, 245f)) {
                    val e = polar(c, sz * 0.285f, a)
                    drawLine(color = Color(0xFF2F3843), start = c, end = e, strokeWidth = sz * 0.125f, cap = StrokeCap.Round)
                    drawLine(color = Color(0xFFC9D0D8), start = c, end = e, strokeWidth = sz * 0.095f, cap = StrokeCap.Round)
                    drawLine(color = Color.White.copy(alpha = 0.65f), start = c, end = e, strokeWidth = sz * 0.028f, cap = StrokeCap.Round)
                }
                drawCircle(Color(0xFF2F3843), radius = sz * 0.285f, center = c, style = Stroke(sz * 0.105f))
                drawCircle(brush = chrome, radius = sz * 0.285f, center = c, style = Stroke(sz * 0.088f))
                drawCircle(Color.White.copy(alpha = 0.55f), radius = sz * 0.305f, center = c, style = Stroke(sz * 0.008f))
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = sz * 0.242f, center = c, style = Stroke(sz * 0.005f))
                drawLine(
                    color = Color(0xFFD62839),
                    start = polar(c, sz * 0.245f, 0f),
                    end = polar(c, sz * 0.325f, 0f),
                    strokeWidth = sz * 0.02f, cap = StrokeCap.Round
                )
                drawCircle(brush = chrome, radius = sz * 0.135f, center = c)
                drawCircle(Color(0xFF2F3843), radius = sz * 0.135f, center = c, style = Stroke(sz * 0.010f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFF7F9FB), Color(0xFF7F8A97)),
                        center = c, radius = sz * 0.10f
                    ),
                    radius = sz * 0.10f, center = c
                )
                drawCircle(Color(0xFF59626E), radius = sz * 0.10f, center = c, style = Stroke(sz * 0.006f))
            }

            // gauge needle (fixed layer)
            val tip = polar(c, sz * 0.37f, needle)
            val tail = polar(c, sz * 0.05f, needle + 180f)
            drawLine(color = Color.Black.copy(alpha = 0.4f), start = tail + Offset(2f, 3f), end = tip + Offset(2f, 3f), strokeWidth = sz * 0.022f, cap = StrokeCap.Round)
            drawLine(color = Color(0xFFF1F4F7), start = tail, end = tip, strokeWidth = sz * 0.018f, cap = StrokeCap.Round)
            drawCircle(brush = chrome, radius = sz * 0.035f, center = c)
            drawCircle(Color(0xFF39424D), radius = sz * 0.013f, center = c)
        }

        Text(
            "${abs(steer)}°",
            color = Color.White,
            fontSize = (s.value * 0.07f).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = s * 0.17f)
        )
    }
}
