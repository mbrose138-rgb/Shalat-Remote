package com.rosestudios.shalat

/**
 * Samsung TV infrared protocol ("Samsung32"), used by the UE40D5003BW and
 * almost every Samsung TV from about 2005 to today.
 *
 * Frame: 4.5 ms mark + 4.5 ms space header, then 32 bits sent LSB first:
 *   [address][address][command][~command]
 * Each bit is a 560 µs mark followed by a 560 µs space (0) or 1690 µs space (1),
 * then a closing 560 µs mark. Carrier is 38 kHz. Frames repeat every 108 ms.
 */
object SamsungIr {
    const val CARRIER_HZ = 38_000
    const val TV_ADDRESS = 0x07
    const val FRAME_PERIOD_US = 108_000

    private const val HDR_MARK = 4500
    private const val HDR_SPACE = 4500
    private const val BIT_MARK = 560
    private const val ZERO_SPACE = 560
    private const val ONE_SPACE = 1690

    /** Returns an on/off pattern in microseconds for one full frame, padded to 108 ms. */
    fun frame(command: Int, address: Int = TV_ADDRESS): IntArray {
        val out = ArrayList<Int>(72)
        out += HDR_MARK
        out += HDR_SPACE
        val bytes = intArrayOf(address and 0xFF, address and 0xFF, command and 0xFF, command.inv() and 0xFF)
        for (b in bytes) {
            for (i in 0 until 8) {
                out += BIT_MARK
                out += if ((b shr i) and 1 == 1) ONE_SPACE else ZERO_SPACE
            }
        }
        out += BIT_MARK
        // Trailing gap so back-to-back frames are spaced the way a real remote does.
        out += (FRAME_PERIOD_US - out.sum()).coerceAtLeast(20_000)
        return out.toIntArray()
    }

    /** Several frames joined into one transmit (some TVs need 2+ frames to react). */
    fun frames(command: Int, count: Int): IntArray {
        val one = frame(command)
        return IntArray(one.size * count) { one[it % one.size] }
    }
}

/** Key codes for the Samsung D-series remote (AA59-00507A / BN59-01xxx family). */
enum class Key(val code: Int, val label: String) {
    POWER(0x02, "Power"),
    POWER_ON(0x99, "Power on"),
    POWER_OFF(0x98, "Power off"),
    SOURCE(0x01, "Source"),
    HDMI(0x8B, "HDMI"),
    TV(0x1B, "TV"),

    N1(0x04, "1"), N2(0x05, "2"), N3(0x06, "3"),
    N4(0x08, "4"), N5(0x09, "5"), N6(0x0A, "6"),
    N7(0x0C, "7"), N8(0x0D, "8"), N9(0x0E, "9"),
    N0(0x11, "0"),
    PRE_CH(0x13, "Pre-Ch"),
    TTX(0x2C, "TTX/Mix"),

    VOL_UP(0x07, "Vol +"),
    VOL_DOWN(0x0B, "Vol −"),
    MUTE(0x0F, "Mute"),
    CH_UP(0x12, "Ch +"),
    CH_DOWN(0x10, "Ch −"),
    CH_LIST(0x6B, "Ch list"),

    MENU(0x1A, "Menu"),
    GUIDE(0x4F, "Guide"),
    TOOLS(0x4B, "Tools"),
    INFO(0x1F, "Info"),
    RETURN(0x58, "Return"),
    EXIT(0x2D, "Exit"),
    UP(0x60, "Up"),
    DOWN(0x61, "Down"),
    LEFT(0x65, "Left"),
    RIGHT(0x62, "Right"),
    OK(0x68, "OK"),

    RED(0x6C, "A"), GREEN(0x14, "B"), YELLOW(0x15, "C"), BLUE(0x16, "D"),

    MEDIA_P(0x8C, "Media.P"),
    P_SIZE(0x3E, "P.Size"),
    SUBTITLE(0x25, "Subt."),
    SLEEP(0x03, "Sleep"),
    P_MODE(0x28, "P.Mode"),

    REWIND(0x45, "Rewind"),
    PLAY(0x47, "Play"),
    PAUSE(0x4A, "Pause"),
    FAST_FORWARD(0x48, "Forward"),
    STOP(0x46, "Stop"),
    RECORD(0x49, "Rec"),

    /** Key on Samsung's factory remote; not on the normal remote. */
    FACTORY(0x3B, "Factory");

    /** Keys that keep firing while you hold them, like a real remote. */
    val repeats: Boolean
        get() = this in setOf(VOL_UP, VOL_DOWN, CH_UP, CH_DOWN, UP, DOWN, LEFT, RIGHT, REWIND, FAST_FORWARD)
}

/** A key sequence sent automatically, one key after another. */
data class Sequence(
    val title: String,
    val keys: List<Key>,
    val note: String,
)

/**
 * Service-menu entry codes reported for the UE40D5003BW / 2011 D-series.
 * Sources disagree, so each reported version gets its own button.
 */
val serviceMenuSequences = listOf(
    Sequence(
        "Mute · 1 · 8 · 2 · Power",
        listOf(Key.MUTE, Key.N1, Key.N8, Key.N2, Key.POWER),
        "Start with the TV in standby. Reported working on the UE40D5003.",
    ),
    Sequence(
        "Info · Menu · Mute · Power",
        listOf(Key.INFO, Key.MENU, Key.MUTE, Key.POWER),
        "Start with the TV in standby. Code from Samsung's 2011 service manuals.",
    ),
    Sequence(
        "Info · Factory",
        listOf(Key.INFO, Key.FACTORY),
        "Start with the TV on. Sends the factory remote's hidden Factory key.",
    ),
)
