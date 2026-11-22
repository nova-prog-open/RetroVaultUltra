# SuperRetro Ultra

Frontend retro Android todo-en-uno con host Libretro nativo, biblioteca SAF,
Core-Packs, cheats, carátulas y netplay rollback LAN/Internet.

## Compilar

```powershell
.\gradlew.bat :app:assembleSideloadDebug
.\gradlew.bat :app:assembleStoreDebug
```

- **Sideload** conserva el actualizador experimental de núcleos para pruebas
  locales.
- **Store** apunta a API 36 y solo ejecuta núcleos incluidos en APKs firmados.

Para preparar el Core-Pack ARM64 local:

```powershell
.\tools\Fetch-CorePack.ps1
.\gradlew.bat :corepack-local:assembleDebug
```

Para habilitar netplay por Internet, despliega `netplay-relay/` detrás de TLS y
añade a `gradle.properties`:

```properties
superretro.relayUrl=wss://relay.ejemplo.com/relay
```

Consulta [docs/ROADMAP.md](docs/ROADMAP.md) para el estado y las limitaciones
de compatibilidad. La app no incluye juegos, BIOS, firmware ni claves.
