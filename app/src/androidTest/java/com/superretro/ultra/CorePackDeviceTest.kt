package com.superretro.ultra

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.superretro.ultra.domain.model.ConsoleSystem
import com.superretro.ultra.domain.model.CoreAvailability
import com.superretro.ultra.engine.CoreManager
import com.superretro.ultra.engine.LibretroNativeBridge
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CorePackDeviceTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val manager = CoreManager(context)

    @After
    fun unloadCore() {
        LibretroNativeBridge.nativeUnload()
    }

    @Test
    fun corePackProvidesEveryCataloguedConsole() {
        val descriptors = manager.inspectAllConsoles().associateBy { it.console }
        val expected = ConsoleSystem.entries.filterNot { it == ConsoleSystem.SUPER_RETRO_16_DEMO }

        expected.forEach { console ->
            val descriptor = descriptors[console]
            assertNotNull("Sin descriptor para ${console.id}", descriptor)
            descriptor!!
            assertTrue(
                "${console.id}: ${descriptor.notes}",
                descriptor.availability == CoreAvailability.CORE_PACK_INSTALLED ||
                    descriptor.availability == CoreAvailability.EMBEDDED_READY
            )
            assertTrue("Ruta inexistente para ${console.id}", File(descriptor.resolvedSoPath!!).isFile)
        }
    }

    @Test
    fun everyDistinctCoreCanBeLoadedByTheNativeHost() {
        val descriptors = manager.inspectAllConsoles()
            .filter { it.console != ConsoleSystem.SUPER_RETRO_16_DEMO }
            .mapNotNull { it.resolvedSoPath }
            .distinct()

        assertTrue("No se detectaron cores externos", descriptors.isNotEmpty())
        val systemDir = File(context.filesDir, "bios").apply { mkdirs() }.absolutePath
        val saveDir = File(context.filesDir, "saves").apply { mkdirs() }.absolutePath

        descriptors.forEach { path ->
            val error = LibretroNativeBridge.nativeLoadCore(path, systemDir, saveDir)
            assertTrue("No cargó ${File(path).name}: $error", error.isEmpty())
            LibretroNativeBridge.nativeUnload()
        }
    }

    @Test
    fun nativeHostPersistsAndRestoresSaveRam() {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val core = File(nativeDir, "libcore_superretro16.so")
        val systemDir = File(context.filesDir, "bios").apply { mkdirs() }
        val saveDir = File(context.filesDir, "sram-test").apply {
            deleteRecursively()
            mkdirs()
        }

        assertTrue(LibretroNativeBridge.nativeLoadCore(
            core.absolutePath,
            systemDir.absolutePath,
            saveDir.absolutePath
        ).isEmpty())
        assertTrue(LibretroNativeBridge.nativeLoadGame(
            "builtin://star_blaster_16",
            systemDir.absolutePath,
            saveDir.absolutePath
        ).isEmpty())
        LibretroNativeBridge.nativeApplyCheats(arrayOf("SR16-SRAM-MARKER"))
        LibretroNativeBridge.nativeUnload()

        val save = File(saveDir, "save.srm")
        assertTrue("No se creó save.srm", save.isFile)
        assertEquals(64L, save.length())
        assertEquals(0x5A, save.readBytes()[0].toInt() and 0xFF)

        val edited = save.readBytes().also { it[0] = 0x2A }
        save.writeBytes(edited)
        assertTrue(LibretroNativeBridge.nativeLoadCore(
            core.absolutePath,
            systemDir.absolutePath,
            saveDir.absolutePath
        ).isEmpty())
        assertTrue(LibretroNativeBridge.nativeLoadGame(
            "builtin://star_blaster_16",
            systemDir.absolutePath,
            saveDir.absolutePath
        ).isEmpty())
        LibretroNativeBridge.nativeUnload()
        assertEquals(0x2A, save.readBytes()[0].toInt() and 0xFF)
    }
}
