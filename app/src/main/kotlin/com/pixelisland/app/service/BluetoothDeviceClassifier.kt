package com.pixelisland.app.service

import com.pixelisland.app.model.BluetoothDeviceKind
import java.util.Locale

/**
 * Pure Kotlin classifier matching Bluetooth devices to hardware-accurate icon categories
 * using both product naming clues and standard BluetoothClass numeric codes.
 */
object BluetoothDeviceClassifier {

    // Standard BluetoothClass.Device.Major constants
    private const val MAJOR_COMPUTER = 0x0100
    private const val MAJOR_PHONE = 0x0200
    private const val MAJOR_AUDIO_VIDEO = 0x0400
    private const val MAJOR_PERIPHERAL = 0x0500
    private const val MAJOR_WEARABLE = 0x0700

    // Standard BluetoothClass.Device full constants
    private const val DEVICE_AUDIO_VIDEO_WEARABLE_HEADSET = 0x0404
    private const val DEVICE_AUDIO_VIDEO_HANDSFREE = 0x0408
    private const val DEVICE_AUDIO_VIDEO_LOUDSPEAKER = 0x0414
    private const val DEVICE_AUDIO_VIDEO_HEADPHONES = 0x0418
    private const val DEVICE_AUDIO_VIDEO_PORTABLE_AUDIO = 0x041C
    private const val DEVICE_AUDIO_VIDEO_CAR_AUDIO = 0x0420
    private const val DEVICE_AUDIO_VIDEO_HIFI_AUDIO = 0x0428
    private const val DEVICE_PERIPHERAL_GAMEPAD = 0x0508
    private const val DEVICE_PERIPHERAL_KEYBOARD = 0x0540
    private const val DEVICE_PERIPHERAL_POINTING = 0x0580
    private const val DEVICE_WEARABLE_WRIST_WATCH = 0x0704

    fun classifyBluetoothDevice(
        deviceName: String,
        majorClass: Int?,
        fullDeviceClass: Int?
    ): BluetoothDeviceKind {
        val name = deviceName.lowercase(Locale.ROOT)

        // 1. Specific product name clues (most accurate for modern earbuds, headsets, cars, etc.)
        when {
            containsAny(
                name,
                "buds", "airpods", "earpods", "pods", "ear (", "ear(", "wf-",
                "freebuds", "soundcore liberty", "jabra elite", "beats studio buds",
                "beats fit", "powerbeats", "linkbuds", "auricular"
            ) || containsWord(name, "ear") -> return BluetoothDeviceKind.EARBUDS

            containsAny(
                name,
                "wh-", "quietcomfort", "qc35", "qc45", "qc ultra", "momentum",
                "headphone", "headset", "over-ear", "airpods max", "beats studio",
                "beats solo", "xm3", "xm4", "xm5", "xm6", "bose 700", "sennheiser",
                "diadema", "cascos"
            ) -> return BluetoothDeviceKind.HEADPHONES

            containsAny(
                name,
                "jbl", "flip", "charge", "xtreme", "boombox", "boom", "soundlink",
                "marshall", "sonos", "speaker", "bocina", "parlante", "altavoz",
                "nest audio", "nest mini", "echo", "megaboom", "wonderboom", "srs-"
            ) -> return BluetoothDeviceKind.SPEAKER

            containsAny(
                name,
                "watch", "garmin", "fitbit", "amazfit", "mi band", "galaxy fit",
                "whoop", "oura", "reloj", "band "
            ) -> return BluetoothDeviceKind.WATCH

            containsAny(
                name,
                "uconnect", "carplay", "mazda", "toyota", "honda", "ford",
                "volkswagen", "mercedes", "hyundai", "nissan", "chevrolet",
                "chevy", "subaru", "jeep", "tesla", "volvo", "peugeot",
                "renault", "mybt"
            ) || containsWord(name, "car", "auto", "sync", "bmw", "audi", "vw", "kia") -> return BluetoothDeviceKind.CAR

            containsAny(
                name,
                "xbox", "dualsense", "dualshock", "gamepad", "controller",
                "8bitdo", "joy-con", "pro controller", "mando"
            ) || containsWord(name, "control") -> return BluetoothDeviceKind.GAMEPAD

            containsAny(
                name,
                "keyboard", "teclado", "mx keys", "keychron", "magic keyboard"
            ) -> return BluetoothDeviceKind.KEYBOARD

            containsAny(
                name,
                "mouse", "mx master", "mx anywhere", "magic mouse", "ratón", "raton"
            ) -> return BluetoothDeviceKind.MOUSE

            containsAny(
                name,
                "macbook", "laptop", "thinkpad", "surface", "desktop", "windows", "imac"
            ) || containsWord(name, "pc") -> return BluetoothDeviceKind.COMPUTER
        }

        // 2. Fallback to exact BluetoothClass full device codes
        when (fullDeviceClass) {
            DEVICE_AUDIO_VIDEO_WEARABLE_HEADSET,
            DEVICE_AUDIO_VIDEO_HANDSFREE -> return BluetoothDeviceKind.EARBUDS
            DEVICE_AUDIO_VIDEO_HEADPHONES -> return BluetoothDeviceKind.HEADPHONES
            DEVICE_AUDIO_VIDEO_LOUDSPEAKER,
            DEVICE_AUDIO_VIDEO_PORTABLE_AUDIO,
            DEVICE_AUDIO_VIDEO_HIFI_AUDIO -> return BluetoothDeviceKind.SPEAKER
            DEVICE_AUDIO_VIDEO_CAR_AUDIO -> return BluetoothDeviceKind.CAR
            DEVICE_WEARABLE_WRIST_WATCH -> return BluetoothDeviceKind.WATCH
            DEVICE_PERIPHERAL_GAMEPAD -> return BluetoothDeviceKind.GAMEPAD
            DEVICE_PERIPHERAL_KEYBOARD -> return BluetoothDeviceKind.KEYBOARD
            DEVICE_PERIPHERAL_POINTING -> return BluetoothDeviceKind.MOUSE
        }

        // 3. Fallback to BluetoothClass major device codes
        return when (majorClass) {
            MAJOR_WEARABLE -> BluetoothDeviceKind.WATCH
            MAJOR_AUDIO_VIDEO -> BluetoothDeviceKind.HEADPHONES
            MAJOR_COMPUTER -> BluetoothDeviceKind.COMPUTER
            MAJOR_PHONE -> BluetoothDeviceKind.PHONE
            MAJOR_PERIPHERAL -> BluetoothDeviceKind.ACCESSORY
            else -> BluetoothDeviceKind.ACCESSORY
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun containsWord(text: String, vararg words: String): Boolean {
        val tokens = text.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        return words.any { it in tokens }
    }
}
