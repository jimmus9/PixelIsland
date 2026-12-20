package com.pixelisland.app

import com.pixelisland.app.model.BluetoothDeviceKind
import com.pixelisland.app.service.BluetoothDeviceClassifier
import org.junit.Assert.assertEquals
import org.junit.Test

class BluetoothClassifierTest {

    @Test
    fun `classifies popular product names accurately`() {
        assertEquals(
            BluetoothDeviceKind.EARBUDS,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Pixel Buds Pro 2", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.HEADPHONES,
            BluetoothDeviceClassifier.classifyBluetoothDevice("WH-1000XM5", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.SPEAKER,
            BluetoothDeviceClassifier.classifyBluetoothDevice("JBL Charge 5", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.WATCH,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Pixel Watch 3", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.CAR,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Mazda Connect", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.GAMEPAD,
            BluetoothDeviceClassifier.classifyBluetoothDevice("DualSense Wireless Controller", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.KEYBOARD,
            BluetoothDeviceClassifier.classifyBluetoothDevice("MX Keys Mini", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.MOUSE,
            BluetoothDeviceClassifier.classifyBluetoothDevice("MX Master 3S", null, null)
        )
        assertEquals(
            BluetoothDeviceKind.COMPUTER,
            BluetoothDeviceClassifier.classifyBluetoothDevice("MacBook Pro", null, null)
        )
    }

    @Test
    fun `falls back to BluetoothClass codes when device name is generic`() {
        assertEquals(
            BluetoothDeviceKind.SPEAKER,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Audio Box", 0x0400, 0x0414)
        )
        assertEquals(
            BluetoothDeviceKind.CAR,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Multimedia", 0x0400, 0x0420)
        )
        assertEquals(
            BluetoothDeviceKind.GAMEPAD,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Generic HID", 0x0500, 0x0508)
        )
        assertEquals(
            BluetoothDeviceKind.WATCH,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Tracker", 0x0700, 0x0704)
        )
        assertEquals(
            BluetoothDeviceKind.ACCESSORY,
            BluetoothDeviceClassifier.classifyBluetoothDevice("Unknown Device", null, null)
        )
    }
}
