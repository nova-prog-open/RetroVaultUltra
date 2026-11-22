package com.superretro.ultra.engine

import android.view.Surface

object LibretroNativeBridge {
    init {
        System.loadLibrary("superretro_host")
    }

    // Matches RETRO_DEVICE_ID_JOYPAD_* bit positions
    const val BTN_B = 1 shl 0
    const val BTN_Y = 1 shl 1
    const val BTN_SELECT = 1 shl 2
    const val BTN_START = 1 shl 3
    const val BTN_UP = 1 shl 4
    const val BTN_DOWN = 1 shl 5
    const val BTN_LEFT = 1 shl 6
    const val BTN_RIGHT = 1 shl 7
    const val BTN_A = 1 shl 8
    const val BTN_X = 1 shl 9
    const val BTN_L = 1 shl 10
    const val BTN_R = 1 shl 11
    const val BTN_L2 = 1 shl 12
    const val BTN_R2 = 1 shl 13
    const val BTN_L3 = 1 shl 14
    const val BTN_R3 = 1 shl 15

    external fun nativeLoadCore(soPath: String, systemDir: String, saveDir: String): String
    external fun nativeLoadGame(romPath: String, systemDir: String, saveDir: String): String
    external fun nativeUnload()

    external fun nativeSetSurface(surface: Surface?)
    external fun nativeClearSurface()
    external fun nativeSetVideoFilter(filterMode: Int)
    external fun nativeSetAspectMode(aspectMode: Int)

    external fun nativeSetInput(port: Int, buttonMask: Int, lx: Int, ly: Int, rx: Int, ry: Int)
    external fun nativeSetPointer(pressed: Boolean, normX: Float, normY: Float)
    external fun nativeStepFrame(): Boolean
    external fun nativeDrainAudio(outPcm: ShortArray, maxSamples: Int): Int

    external fun nativeSerializeState(): ByteArray?
    external fun nativeUnserializeState(stateBytes: ByteArray): Boolean
    external fun nativeApplyCheats(cheatCodes: Array<String>)
    external fun nativeResetCore()
    external fun nativeGetCoreMeta(): String
    external fun nativeGetLastCoreMessage(): String
}
