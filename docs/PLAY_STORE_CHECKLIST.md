# Guía de Publicación en Google Play Console — RetroVault Ultra

Identificador de paquete definitivo: `com.retrovault.ultra`
Archivo AAB firmado para subir: `app/build/outputs/bundle/storeRelease/app-store-release.aab`

---

## 1. Respaldo obligatorio del Upload Keystore
- Keystore local generado (ignorado por Git): `keystore/retrovault-upload.jks`
- Propiedades de firma (ignoradas por Git): `release-signing.properties`
- **Haz respaldo cifrado** de `keystore/retrovault-upload.jks`, alias `retrovault` y `release-signing.properties` fuera de tu PC (p. ej. gestor de contraseñas / disco externo). Si los pierdes, tendrás que tramitar un *Upload Key Reset* ante soporte de Google Play.
- En Play Console, al subir la primera versión en **Prueba interna / cerrada**, acepta **Play App Signing** para que Google gestione la clave de distribución final.

---

## 2. Ficha de Play Store (Copy libre de marcas de terceros y sin promesa de juegos)

### Español
- **Nombre de la app (≤ 30 caracteres):** `RetroVault Ultra`
- **Descripción breve (≤ 80 caracteres):**
  `Organizador multi-sistema retro, mandos táctiles, cheats y juego LAN local.`
- **Descripción completa:**
  > RetroVault Ultra es un entorno gratuito, sin anuncios y personalizable para organizar y ejecutar tus propias copias de respaldo legales en Android.
  >
  > Funciones incluidas al 100% gratis (las donaciones son opcionales y no desbloquean contenido):
  > • Biblioteca moderna estilo consola con lector de carpetas SAF y carátulas comunitarias.
  > • Múltiples motores de código abierto integrados de fábrica (licencias MIT, BSD, MPL-2.0 y GPL) sin descargar código ejecutable adicional.
  > • Controles táctiles personalizables en pantalla, filtros CRT/pixel y compatibilidad con mandos físicos Bluetooth/USB.
  > • Auto-Cheats automáticos desde bases comunitarias y guardado rápido (Savestates + SRAM).
  > • Multijugador local por Wi-Fi (LAN Rollback).
  > • Incluye la demo original integrada «Star Blaster 16» para probar de inmediato.
  >
  > AVISO IMPORTANTE: RetroVault Ultra NO incluye juegos comerciales, ROMs, imágenes de disco, archivos BIOS propietarios ni claves de cifrado. El usuario debe aportar sus propias copias obtenidas legalmente. El soporte de consolas 3D modernas se encuentra marcado como experimental según el hardware GPU del dispositivo.

### English
- **App name:** `RetroVault Ultra`
- **Short description:**
  `Multi-system retro library manager, custom touch controls, cheats & LAN play.`
- **Full description:**
  > RetroVault Ultra is an ad-free, 100% free front-end and multi-engine host designed to organize and launch your own legally obtained game backups on Android.
  >
  > Everything included for free (voluntary support tiers unlock no features):
  > • Clean cartridge/grid library via Android Storage Access Framework (SAF) + optional box-art caching.
  > • 16 open-source engines bundled directly inside the Play Store release (MIT, BSD, MPL-2.0, GPL) with zero dynamic code downloads.
  > • Editable on-screen touch layouts, pixel/CRT shaders, and physical gamepad support.
  > • Automatic community cheat lookup, Savestates, and SRAM persistence.
  > • Local Wi-Fi LAN Rollback multiplayer + built-in original demo "Star Blaster 16".
  >
  > IMPORTANT NOTICE: RetroVault Ultra DOES NOT include games, ROMs, disc images, proprietary BIOS files, or decryption keys. Users must supply their own legally obtained backups.

---

## 3. Recursos gráficos obligatorios (Checklist de activos)
- **Ícono 512×512 PNG** (hasta 1 MB, sin logos de consolas comerciales).
- **Gráfico de funciones 1024×500 JPG/PNG** (usa estética retro original / `Star Blaster 16`).
- **Capturas de teléfono (mínimo 2, recomendación 4–6)** y **capturas de tablet 7" y 10"** (recomendado 4):
  - Usar **únicamente** la biblioteca con `Star Blaster 16`, pantallas de `Personalizar`, `Consolas`, `Auto-Cheats` (en `Star Blaster 16`), `Multiplayer` y partida en vivo de `Star Blaster 16`.
  - **Evita estrictamente** mostrar carátulas, capturas o nombres de Mario, Sonic, Crash, PlayStation, Nintendo o Sega en capturas públicas de la ficha.

---

## 4. Política de Privacidad pública
1. Sube `docs/PRIVACY_POLICY.md` a una URL pública HTTPS (ej. GitHub Pages, dominio propio o Notion público) tras actualizar el correo de soporte real en la sección de contacto.
2. Ingresa esa URL en **Play Console → Contenido de la app → Política de privacidad**.
3. Opcional: agrégala en `gradle.properties` como `retrovault.privacyPolicyUrl=https://...` antes de generar un AAB nuevo para habilitar también el botón «Abrir en navegador» dentro de la app.

---

## 5. Productos In-App (Donaciones voluntarias consumibles)
En **Play Console → Monetización → Productos integrados en la aplicación**, crea estos **4 IDs exactos** (productos consumibles / de compra única repetible):
1. `retrovault_donation_coffee` — Un café ($1.99 USD equiv.)
2. `retrovault_donation_cartridge` — Un cartucho ($4.99 USD equiv.)
3. `retrovault_donation_console` — Una consola ($9.99 USD equiv.)
4. `retrovault_donation_arcade` — Una arcade ($24.99 USD equiv.)

*(Nota: la variante `store` fuerza `DONATION_URL=""` para que nunca exista ningún botón de pago externo fuera de Google Play Billing.)*

---

## 6. Cuestionarios de Play Console
- **Seguridad de los datos (Data Safety):**
  - ¿Recopila o comparte datos del usuario? **No** (salvo la gestión estándar de transacciones de Google Play Billing procesada por Google LLC).
- **Acceso a la aplicación:** todas las funciones son accesibles sin inicio de sesión (no se requiere usuario de prueba).
- **Anuncios:** **No** contiene anuncios.
- **Público objetivo / Familias:** recomendar **13+ / Adolescentes y adultos** (por descarga abierta de metadatos/cheats comunitarios y carga de archivos del usuario).
- **Clasificación IARC:** Herramienta / Entretenimiento (sin violencia directa salvo demo arcade 16-bit de naves pixel art).
- **Código fuente abierto (GPL):** asegúrate de mantener accesible un enlace al código fuente público de los núcleos y frontend junto al correo de soporte de la ficha de Play Store para cumplir la oferta escrita GPLv2/GPLv3.

---

## 7. Prueba cerrada obligatoria (cuentas personales nuevas)
- Antes de habilitar Producción, Google Play requiere una **prueba cerrada con al menos 12 testers inscritos durante 14 días continuos** tras aprobar la revisión en pista cerrada.
