package com.rosestudios.shalat

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ---------- Settings ----------

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("shalat", Context.MODE_PRIVATE)
    var haptics by mutableStateOf(sp.getBoolean("haptics", true)); private set
    var holdRepeat by mutableStateOf(sp.getBoolean("hold_repeat", true)); private set
    var frames by mutableIntStateOf(sp.getInt("frames", 1)); private set

    fun updateHaptics(v: Boolean) { haptics = v; sp.edit().putBoolean("haptics", v).apply() }
    fun updateHoldRepeat(v: Boolean) { holdRepeat = v; sp.edit().putBoolean("hold_repeat", v).apply() }
    fun updateFrames(v: Int) { frames = v; sp.edit().putInt("frames", v).apply() }
}

class Remote(val ir: IrBlaster, val prefs: Prefs)

val LocalRemote = staticCompositionLocalOf<Remote> { error("no remote") }

// ---------- Google-style dark palette ----------

private val Bg = Color(0xFF101314)
private val Surface1 = Color(0xFF1E2224)
private val Surface2 = Color(0xFF2A2F32)
private val OnSurface = Color(0xFFE3E3E3)
private val Muted = Color(0xFF9AA0A6)
private val Blue = Color(0xFF8AB4F8)
private val PowerRed = Color(0xFFF28B82)

private val scheme = darkColorScheme(
    primary = Blue, onPrimary = Color(0xFF062E6F),
    secondaryContainer = Color(0xFF2D3F5B), onSecondaryContainer = Color(0xFFD3E3FD),
    background = Bg, surface = Bg, onSurface = OnSurface, onBackground = OnSurface,
    surfaceVariant = Surface1, onSurfaceVariant = Muted, surfaceContainer = Surface1,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val remote = Remote(IrBlaster(this), Prefs(this))
        setContent {
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalRemote provides remote) { App() }
            }
        }
    }
}

// ---------- Screens ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val remote = LocalRemote.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Shalat Remote", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        Text("Samsung UE40D5003BW", fontSize = 12.sp, color = Muted)
                    }
                },
                actions = {
                    StatusChip(remote.ir.status)
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Surface1) {
                listOf(
                    Triple("Remote", Icons.Default.SettingsRemote, 0),
                    Triple("Numbers", Icons.Default.Dialpad, 1),
                    Triple("More", Icons.Default.Apps, 2),
                ).forEach { (label, icon, i) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, label) }, label = { Text(label) },
                    )
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (remote.ir.status == IrStatus.NO_EMITTER) NoIrCard()
            when (tab) {
                0 -> MainPage()
                1 -> NumbersPage()
                else -> MorePage()
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSettings) SettingsSheet { showSettings = false }
}

@Composable
fun StatusChip(status: IrStatus) {
    val (text, color) = when (status) {
        IrStatus.READY -> "IR ready" to Color(0xFF81C995)
        IrStatus.NO_38KHZ -> "IR (untested)" to Color(0xFFFDD663)
        IrStatus.NO_EMITTER -> "No IR" to PowerRed
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Surface1).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, color = OnSurface)
    }
}

@Composable
fun NoIrCard() {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3C1F1E)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("This phone has no IR blaster", fontWeight = FontWeight.SemiBold, color = PowerRed)
            Spacer(Modifier.height(4.dp))
            Text(
                "The UE40D5003BW has no Wi-Fi or network port, so it can only be controlled by infrared. " +
                    "Install this app on a phone with an IR transmitter (many Xiaomi, Redmi, POCO, Honor and some " +
                    "Huawei phones), or add a USB-C IR blaster that registers as a system IR emitter.",
                fontSize = 13.sp, color = OnSurface,
            )
        }
    }
}

@Composable
fun MainPage() {
    Spacer(Modifier.height(8.dp))
    // Top row: power / source / mute
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        RoundKey(Key.POWER, Icons.Default.PowerSettingsNew, tint = Color(0xFF3C1F1E), iconTint = PowerRed)
        RoundKey(Key.SOURCE, Icons.Default.Input)
        RoundKey(Key.MUTE, Icons.AutoMirrored.Filled.VolumeOff)
    }
    Spacer(Modifier.height(20.dp))

    // Menu shortcuts above the d-pad
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        PillKey(Key.MENU, Icons.Default.Menu)
        PillKey(Key.GUIDE, Icons.Default.CalendarViewDay)
        PillKey(Key.TOOLS, Icons.Default.Build)
    }
    Spacer(Modifier.height(16.dp))

    DPad()

    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        PillKey(Key.RETURN, Icons.AutoMirrored.Filled.KeyboardReturn)
        PillKey(Key.INFO, Icons.Default.Info)
        PillKey(Key.EXIT, Icons.Default.Close)
    }
    Spacer(Modifier.height(20.dp))

    // Volume and channel rockers
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Rocker("VOL", Key.VOL_UP, Key.VOL_DOWN, Icons.Default.Add, Icons.Default.Remove)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PillKey(Key.CH_LIST, Icons.AutoMirrored.Filled.List)
            Spacer(Modifier.height(12.dp))
            PillKey(Key.PRE_CH, Icons.Default.History)
        }
        Rocker("CH", Key.CH_UP, Key.CH_DOWN, Icons.Default.KeyboardArrowUp, Icons.Default.KeyboardArrowDown)
    }
    Spacer(Modifier.height(20.dp))
    ColourRow()
}

@Composable
fun DPad() {
    val size = 216.dp
    Box(Modifier.size(size).clip(CircleShape).background(Surface1)) {
        val arrow = 64.dp
        KeySurface(Key.UP, Modifier.align(Alignment.TopCenter).size(arrow), CircleShape, Color.Transparent) {
            Icon(Icons.Default.KeyboardArrowUp, "Up", Modifier.size(36.dp))
        }
        KeySurface(Key.DOWN, Modifier.align(Alignment.BottomCenter).size(arrow), CircleShape, Color.Transparent) {
            Icon(Icons.Default.KeyboardArrowDown, "Down", Modifier.size(36.dp))
        }
        KeySurface(Key.LEFT, Modifier.align(Alignment.CenterStart).size(arrow), CircleShape, Color.Transparent) {
            Icon(Icons.Default.KeyboardArrowLeft, "Left", Modifier.size(36.dp))
        }
        KeySurface(Key.RIGHT, Modifier.align(Alignment.CenterEnd).size(arrow), CircleShape, Color.Transparent) {
            Icon(Icons.Default.KeyboardArrowRight, "Right", Modifier.size(36.dp))
        }
        KeySurface(Key.OK, Modifier.align(Alignment.Center).size(84.dp), CircleShape, Surface2) {
            Text("OK", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
    }
}

@Composable
fun Rocker(label: String, up: Key, down: Key, upIcon: ImageVector, downIcon: ImageVector) {
    Column(
        Modifier.width(72.dp).clip(RoundedCornerShape(36.dp)).background(Surface1),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KeySurface(up, Modifier.fillMaxWidth().height(64.dp), RoundedCornerShape(36.dp), Color.Transparent) {
            Icon(upIcon, up.label, Modifier.size(30.dp))
        }
        Text(label, fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Medium)
        KeySurface(down, Modifier.fillMaxWidth().height(64.dp), RoundedCornerShape(36.dp), Color.Transparent) {
            Icon(downIcon, down.label, Modifier.size(30.dp))
        }
    }
}

@Composable
fun ColourRow() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Key.RED to Color(0xFFE53935), Key.GREEN to Color(0xFF43A047),
            Key.YELLOW to Color(0xFFFDD835), Key.BLUE to Color(0xFF1E88E5),
        ).forEach { (k, c) ->
            KeySurface(k, Modifier.weight(1f).height(36.dp), RoundedCornerShape(18.dp), Surface1) {
                Box(Modifier.width(28.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c))
            }
        }
    }
}

@Composable
fun NumbersPage() {
    Spacer(Modifier.height(16.dp))
    val rows = listOf(
        listOf(Key.N1, Key.N2, Key.N3),
        listOf(Key.N4, Key.N5, Key.N6),
        listOf(Key.N7, Key.N8, Key.N9),
        listOf(Key.TTX, Key.N0, Key.PRE_CH),
    )
    rows.forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { k ->
                KeySurface(k, Modifier.weight(1f).height(72.dp), RoundedCornerShape(24.dp), Surface1) {
                    val small = k.label.length > 1
                    Text(k.label, fontSize = if (small) 14.sp else 28.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Rocker("VOL", Key.VOL_UP, Key.VOL_DOWN, Icons.Default.Add, Icons.Default.Remove)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PillKey(Key.MUTE, Icons.AutoMirrored.Filled.VolumeOff)
            Spacer(Modifier.height(12.dp))
            PillKey(Key.CH_LIST, Icons.AutoMirrored.Filled.List)
        }
        Rocker("CH", Key.CH_UP, Key.CH_DOWN, Icons.Default.KeyboardArrowUp, Icons.Default.KeyboardArrowDown)
    }
}

@Composable
fun MorePage() {
    ServiceMenuSection()
    ServicePad()

    Section("Playback (USB Media Play)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        RoundKey(Key.REWIND, Icons.Default.FastRewind, size = 56.dp)
        RoundKey(Key.PLAY, Icons.Default.PlayArrow, size = 56.dp)
        RoundKey(Key.PAUSE, Icons.Default.Pause, size = 56.dp)
        RoundKey(Key.FAST_FORWARD, Icons.Default.FastForward, size = 56.dp)
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        RoundKey(Key.STOP, Icons.Default.Stop, size = 56.dp)
        RoundKey(Key.RECORD, Icons.Default.FiberManualRecord, size = 56.dp, iconTint = PowerRed)
    }

    Section("Inputs")
    TextKeyGrid(listOf(Key.SOURCE, Key.TV, Key.HDMI, Key.MEDIA_P))

    Section("Picture & sound")
    TextKeyGrid(listOf(Key.P_SIZE, Key.P_MODE, Key.SUBTITLE, Key.SLEEP))

    Section("Power")
    TextKeyGrid(listOf(Key.POWER, Key.POWER_ON, Key.POWER_OFF))
    Text(
        "Power on / Power off are separate codes. Older D-series sets may ignore them — use Power if so.",
        fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 8.dp),
    )

    Section("Colour keys")
    ColourRow()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceMenuSection() {
    val remote = LocalRemote.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableIntStateOf(0) }

    Section("Service menu")
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A3220)),
    ) {
        Text(
            "Point the phone at the TV and keep it still until the sequence finishes. Codes marked \"standby\" " +
                "need the TV switched off with the remote first, not at the wall. If one doesn't work, try the next. " +
                "Leave the menu with Power. Changing options you don't know can stop the TV working properly, " +
                "so it's safest to only look.",
            fontSize = 12.sp, color = Color(0xFFFDE293), modifier = Modifier.padding(12.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
    serviceMenuSequences.forEach { seq ->
        val busy = running == seq.title
        Surface(
            onClick = {
                if (running == null) {
                running = seq.title
                scope.launch {
                    try {
                        seq.keys.forEachIndexed { i, k ->
                            step = i + 1
                            remote.ir.sendAndWait(k, remote.prefs.frames)
                            if (i < seq.keys.lastIndex) delay(700)
                        }
                    } finally {
                        running = null
                        step = 0
                    }
                }
                }
            },
            enabled = running == null || busy,
            shape = RoundedCornerShape(20.dp),
            color = if (busy) Color(0xFF2D3F5B) else Surface1,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Engineering, null, tint = Blue)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(seq.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = OnSurface)
                    Text(
                        if (busy) "Sending ${seq.keys[step.coerceAtLeast(1) - 1].label} (${step}/${seq.keys.size})…" else seq.note,
                        fontSize = 12.sp, color = Muted,
                    )
                }
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.PlayArrow, "Send", tint = OnSurface)
            }
        }
    }
}

/** Service-menu pad: every tap sends exactly one frame, never repeats. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicePad() {
    val remote = LocalRemote.current
    val view = LocalView.current
    var last by remember { mutableStateOf("") }

    @Composable
    fun K(key: Key, modifier: Modifier, shape: Shape = RoundedCornerShape(16.dp), text: String = key.label) {
        Surface(
            onClick = {
                if (remote.prefs.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                remote.ir.send(key, 1)
                last = text
            },
            shape = shape, color = Surface2, modifier = modifier,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnSurface)
            }
        }
    }

    Section("Service menu controls")
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Surface1)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "One signal per tap. Up/Down: move. Right or OK: open item. Left/Right: change value. " +
                    "Menu: back. Power: leave and save.",
                fontSize = 12.sp, color = Muted,
            )
            Spacer(Modifier.height(12.dp))
            K(Key.UP, Modifier.size(width = 80.dp, height = 56.dp), text = "▲ Up")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                K(Key.LEFT, Modifier.size(width = 80.dp, height = 56.dp), text = "◀ Left")
                Spacer(Modifier.width(8.dp))
                K(Key.OK, Modifier.size(64.dp), CircleShape, "OK")
                Spacer(Modifier.width(8.dp))
                K(Key.RIGHT, Modifier.size(width = 80.dp, height = 56.dp), text = "Right ▶")
            }
            Spacer(Modifier.height(8.dp))
            K(Key.DOWN, Modifier.size(width = 80.dp, height = 56.dp), text = "▼ Down")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                K(Key.MENU, Modifier.weight(1f).height(48.dp))
                K(Key.SOURCE, Modifier.weight(1f).height(48.dp))
                K(Key.INFO, Modifier.weight(1f).height(48.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                K(Key.MUTE, Modifier.weight(1f).height(48.dp))
                K(Key.RETURN, Modifier.weight(1f).height(48.dp))
                K(Key.POWER, Modifier.weight(1f).height(48.dp), text = "Power (exit)")
            }
            if (last.isNotEmpty()) {
                Text("Sent: $last", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
fun Section(title: String) {
    Text(
        title, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
    )
}

@Composable
fun TextKeyGrid(keys: List<Key>) {
    keys.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { k ->
                KeySurface(k, Modifier.weight(1f).height(52.dp), RoundedCornerShape(26.dp), Surface1) {
                    Text(k.label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val prefs = LocalRemote.current.prefs
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface1) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            SettingSwitch("Vibrate on press", prefs.haptics, prefs::updateHaptics)
            SettingSwitch("Repeat while held (volume, channel, arrows)", prefs.holdRepeat, prefs::updateHoldRepeat)
            Spacer(Modifier.height(8.dp))
            Text("Signal strength: frames per press", fontSize = 15.sp)
            Text("Raise this if the TV misses presses from across the room.", fontSize = 12.sp, color = Muted)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                (1..3).forEach { n ->
                    SegmentedButton(
                        selected = prefs.frames == n, onClick = { prefs.updateFrames(n) },
                        shape = SegmentedButtonDefaults.itemShape(n - 1, 3),
                    ) { Text("$n") }
                }
            }
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = Surface2)
            Spacer(Modifier.height(16.dp))
            Text("Shalat Remote 1.2 · RoseStudios", fontSize = 13.sp, color = Muted)
            Text("What's new in 1.2", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
            Text(
                "• Service menu controls on the More page: one signal per tap, no hold-to-repeat",
                fontSize = 13.sp, color = Muted,
            )
            Text("1.1", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
            Text(
                "• Service menu buttons on the More page: three one-tap codes (Mute 1 8 2 Power, " +
                    "Info Menu Mute Power, Info Factory)",
                fontSize = 13.sp, color = Muted,
            )
            Text("1.0", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
            Text(
                "• First release for the Samsung UE40D5003BW (IR, Samsung32 protocol)\n" +
                    "• Main remote, number pad, playback and extra keys\n" +
                    "• Hold-to-repeat, vibration, signal-strength setting",
                fontSize = 13.sp, color = Muted,
            )
        }
    }
}

@Composable
fun SettingSwitch(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp)
        Switch(checked = value, onCheckedChange = onChange)
    }
}

// ---------- Key building blocks ----------

@Composable
fun RoundKey(key: Key, icon: ImageVector, size: Dp = 64.dp, tint: Color = Surface1, iconTint: Color = OnSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        KeySurface(key, Modifier.size(size), CircleShape, tint) {
            Icon(icon, key.label, Modifier.size(size * 0.42f), tint = iconTint)
        }
        Text(key.label, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun PillKey(key: Key, icon: ImageVector) {
    KeySurface(key, Modifier.width(96.dp).height(44.dp), RoundedCornerShape(22.dp), Surface1) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), tint = Muted)
            Spacer(Modifier.width(6.dp))
            Text(key.label, fontSize = 13.sp)
        }
    }
}

/**
 * A pressable key. Sends once on press; if the key repeats and hold-repeat is on,
 * keeps sending every frame period (after a short delay) until released.
 */
@Composable
fun KeySurface(
    key: Key,
    modifier: Modifier,
    shape: Shape,
    color: Color,
    content: @Composable () -> Unit,
) {
    val remote = LocalRemote.current
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    val bg = if (pressed) Color(0xFF3B4A63) else color

    Box(
        modifier
            .clip(shape)
            .background(bg)
            .pointerInput(key) {
                detectTapGestures(onPress = {
                    pressed = true
                    if (remote.prefs.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    coroutineScope {
                        val job = launch {
                            remote.ir.sendAndWait(key, remote.prefs.frames)
                            if (key.repeats && remote.prefs.holdRepeat) {
                                delay(350)
                                while (isActive) {
                                    remote.ir.sendAndWait(key, 1)
                                    if (remote.prefs.haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            }
                        }
                        tryAwaitRelease()
                        if (key.repeats) job.cancel()
                    }
                    pressed = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides OnSurface) { content() }
    }
}
