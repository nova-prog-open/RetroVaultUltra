# Guía para Embeber Motores Nativos (.so) en SuperRetro Ultra

## 1. Cores Embebidos dentro de la APK Principal (Licencias Permisivas)
Para cumplir con Android 10–16 (**W^X / SELinux**), toda librería dinámica `.so` cargada mediante `dlopen` debe empaquetarse dentro de `jniLibs` para que el sistema la extraiga en `applicationInfo.nativeLibraryDir`:

```text
app/src/main/jniLibs/
├── arm64-v8a/
│   ├── libcore_sameboy.so      (MIT - GB / GBC)
│   ├── libcore_mgba.so         (MPL-2.0 - GBA)
│   ├── libcore_ares.so         (ISC - NES / SNES / N64 / Sega)
│   ├── libcore_ps1_isc.so      (ISC - PlayStation 1)
│   ├── libcore_play.so         (BSD - PlayStation 2)
│   └── libcore_cemu.so         (MPL-2.0 - Wii U)
└── armeabi-v7a/                (opcional para dispositivos 32-bit)
```

`CoreManager.kt` detecta automáticamente cualquier librería cuyo nombre coincida con `ConsoleSystem.recommendedCoreLib` dentro de `nativeLibraryDir` y la marca como **Embebido Listo**.

## 2. Compilación Rápida con Android NDK
Configuración base recomendada al compilar cores Libretro con CMake para ARM64:

```bash
cmake -B build-arm64 \
  -DCMAKE_TOOLCHAIN_FILE=$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-26 \
  -DCMAKE_BUILD_TYPE=Release
cmake --build build-arm64 -j
```

## 3. Core-Packs Opcionales (Para Cores GPL como Dolphin, Azahar o melonDS)
Para incluir motores GPL sin obligar a liberar el código de tu frontend comercial:
1. Publica o distribuye un APK compañero con `packageName` iniciando en `com.superretro.corepack.*` (o con `<meta-data android:name="com.superretro.corepack" android:value="true" />` en su `AndroidManifest.xml`).
2. Coloca allí las librerías `.so` GPL (bajo licencia GPL correspondiente con su código fuente disponible).
3. `CoreManager.discoverCorePackLibraries()` localizará su `nativeLibraryDir` automáticamente usando `PackageManager`.
