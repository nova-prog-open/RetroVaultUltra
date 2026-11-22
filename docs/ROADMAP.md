# Estado técnico — SuperRetro Ultra

Última actualización: 22 de noviembre de 2026.

SuperRetro Ultra es una app todo-en-uno: los juegos se ejecutan mediante el
host Libretro incluido y núcleos contenidos en la app o en APKs Core-Pack. No
lanza emuladores externos. Todas las funciones son gratuitas; las compras son
donaciones voluntarias y no desbloquean funciones.

## Fase 1 — Base, biblioteca y motor: completada

- Host C++/NDK Libretro, video GLES3, audio, entrada (`JOYPAD`, `ANALOG`, `POINTER`), savestates y cheats.
- Biblioteca SAF, 22 sistemas, favoritos, temas y controles táctiles editables.
- Demo nativa Star Blaster 16 y netplay rollback LAN con descubrimiento mDNS.
- Auto-Cheats automáticos gratuitos desde fuentes reales (Libretro DB, Buildbot `cheats.zip` offline de ~39 MB, GeckoCodes GC/Wii, CTRPF 3DS, PCSX2 `.pnach`, Cemu) con descarga automática al seleccionar o abrir juego e importación manual.
- Menú de pausa en partida (`EmulatorPlayerScreen`) con cabecera (`Reanudar`) y pie (`Reiniciar`, `Salir a Biblioteca`) fijados fuera de la lista desplazable de cheats.
- Guardado SRAM persistente y atómico por juego, además de savestates.
- Mandos físicos con sticks izquierdo/derecho y ocultación automática de la
  capa táctil cuando hay un controlador conectado.

## Fase 2 — Núcleos internos/Core-Pack: integración completada

- Catálogo oficial para NES, SNES, GB/GBC, GBA, N64, NDS, GameCube, Wii, 3DS,
  Wii U, Master System, Game Gear, Mega Drive, Sega CD, 32X, Saturn,
  Dreamcast, Neo Geo/arcade FBNeo, PS1 y PS2.
- Herramienta reproducible `tools/Fetch-CorePack.ps1`: descarga del Buildbot,
  valida ELF/ARM64 y genera hashes SHA-256.
- Core-Pack local con manifiesto de licencias y sin ROMs, BIOS ni claves.
- Prueba Android real: todos los sistemas resuelven un núcleo y los 16 núcleos
  distintos cargan/inicializan en la tablet PM1042T-W.

Esta prueba valida el enlace y la inicialización, no la compatibilidad de todos
los juegos. La verificación por título y rendimiento sigue siendo continua.

## Fase 3 — Multiplayer por Internet: implementada, despliegue pendiente

- Salas privadas con código de seis caracteres desde la pantalla Multiplayer.
- Transporte WebSocket binario sobre `NetplayTransport`, compatible con el
  motor rollback existente y redes NAT/4G/5G.
- Relay Node en `netplay-relay/`: empareja dos roles, limita paquetes/salas,
  expira salas, aplica heartbeat y expone `/health`; no persiste contenido.
- Configuración por `superretro.relayUrl=wss://.../relay`.

Antes de uso público queda desplegar el relay detrás de TLS y hacer pruebas de
latencia entre dos dispositivos reales. LAN funciona sin ese servidor.

## Certificación de dispositivo (PM1042T-W, Android 13, ARM Mali-G57)

- **PlayStation 1 (`PCSX-ReARMed`)**: juego real visible (`Crash Bandicoot 2`), audio/video HLE BIOS y ~54 FPS.
- **Nintendo 64 (`Mupen64Plus-Next`)**: juego real visible con render GLES3 (`F-ZERO X`, ~54 FPS) + guardado SRAM verificado (`296,960` bytes).
- **Game Boy Advance (`mGBA`)**: juego real visible (`Alien Hominid`, ~54 FPS) + guardado SRAM verificado (`512` bytes).
- **Nintendo DS (`melonDS DS`)**: pantalla dual real visible (`Mario Kart DS`, ~54 FPS), entrada táctil (`RETRO_DEVICE_POINTER`) verificada y 1,048 cheats auto-cargados.
- **Nintendo 3DS (`Azahar v2127.0-rc4`)**: juego real visible con render GLES3 (`Mario Kart 7`, 41–47 FPS, 29 cheats CTRPF auto-cargados) tras fijar `citra_graphics_api = "OpenGL"` en el host nativo. Avanzar tras la creación de Mii requiere datos NAND/Mii aportados legalmente por el usuario.
- **Mega Drive (`Genesis Plus GX`)**: ejecución y auto-cheats verificados en vivo (`ALIENSOL`, ~54 FPS, 60 cheats).
- **Neo Geo (`FBNeo`)**: staging del `.zip` completo sin extraer y copia de `neogeo.zip` verificados; video del núcleo renderizando a 54 FPS (exige romsets/BIOS completos compatibles con FBNeo actual).
- **GameCube y Wii (`Dolphin`)**: descarga automática de `dolphin-emu/Sys` (`Dolphin.zip`), preparación conjunta de WBFS divididos (`.wbfs` + `.wbf1`, `RSBE01` 7.1 GB), CPU `JIT ARM64` y lectura BS2/DVD a 54 FPS internos verificados; en la GPU Mali-G57 probada (`OpenGL ES 3.2`) la imagen sigue en negro tras inicializar contextos compartidos, por lo que continúa sin certificar salida gráfica en ese hardware.
- **PS2 (`Play!`) y Wii U (`Cemu`)**: núcleos cargados e inicializados en pruebas instrumentadas (`CorePackDeviceTest`); la certificación por juego queda pendiente con copias, firmware y claves aportados legalmente por el usuario.

Los juegos de disco seleccionados mediante SAF se copian a caché privada antes
de iniciar. Los WBFS divididos (`.wbfs` + `.wbf1`) se preparan juntos; requieren
espacio interno libre equivalente y ahora muestran un indicador de espera.

## Fase 4 — PlayStation 2/Play!: integración experimental completada

- Play! ARM64 (BSD-2-Clause) está catalogado y empaquetado como núcleo interno.
- El host inicializa sus rutas privadas Android y JavaVM, evitando los bloqueos
  detectados durante la prueba de dispositivo.
- El núcleo ya carga en Android 13. Falta certificar juegos individuales,
  controles, render y rendimiento; no se promete compatibilidad universal.

## Fase 5 — Wii U/Cemu y distribución: base completada

- Cemu ARM64 está catalogado, empaquetado y carga en la tablet.
- Se evita un fallo conocido de `dlclose` reteniendo Cemu hasta terminar el
  proceso.
- Hay dos variantes de distribución:
  - `sideload`: actualizador experimental de núcleos, `targetSdk 28`.
  - `store`: `targetSdk 36`, sin código ejecutable descargado; usa únicamente
    bibliotecas del APK y Core-Packs APK firmados.
- El descargador local valida HTTPS, nombre exacto, tamaño, ELF, clase, endian,
  ABI y calcula SHA-256.

Pendiente de certificación: ejecutar juegos Wii U reales con el backend gráfico
del dispositivo, documentar claves/firmware aportados legalmente por el usuario
y completar las obligaciones de distribución de cada licencia antes de una
publicación pública.

## Carátulas

- Descarga directa y coincidencia difusa con Libretro Thumbnails.
- Índices por carpeta `Named_Boxarts` para evitar truncamiento de repositorios
  grandes, caché local, normalización de acentos y límites de descarga.
- La disponibilidad depende de que el título exista en la base comunitaria.

## Preparación para publicación (`com.retrovault.ultra`)

- **Identidad y licencia pública:** **RetroVault Ultra** (`com.retrovault.ultra`), `versionCode 3`, `versionName 1.2.0`, licencia raíz `GPL-3.0-or-later` (`LICENSE`), `.github/FUNDING.yml`, `.github/workflows/release.yml` y metadatos Fastlane completos (`en-US` / `es-ES`).
- **Canal F-Droid / IzzyOnDroid / GitHub Releases (`foss`):**
  - Flavor `foss` 100 % libre de dependencias propietarias (`com.android.billingclient` excluido en Gradle; `PROPRIETARY_MATCHES=0`), `dependenciesInfo` deshabilitado y enlace externo voluntario en el diálogo de donación.
  - Artefacto firmado en `dist/RetroVaultUltra-v1.2.0-foss-universal.apk` + `.sha256` y guía completa en [PUBLISH_GUIDE.md](PUBLISH_GUIDE.md).
- **Canal Google Play (`store`):** `targetSdk 36`, 16 núcleos OSI integrados en `app/src/store/jniLibs/arm64-v8a` (ARM64 + alineación ELF de 16 KB `0x4000`), `DYNAMIC_CORES_ENABLED = false`, `DONATION_URL = ""`, validación de firma en `CoreManager.discoverCorePackLibraries` y guía en [PLAY_STORE_CHECKLIST.md](PLAY_STORE_CHECKLIST.md).
- **Legal y privacidad:** `PRIVACY_POLICY.md` y `OPEN_SOURCE_LICENSES.md` completos accesibles desde Personalizar.
- **Firma release R8:** `keystore/retrovault-upload.jks` + `release-signing.properties` (alias `retrovault`, símbolos nativos `SYMBOL_TABLE`) listos y probados.
