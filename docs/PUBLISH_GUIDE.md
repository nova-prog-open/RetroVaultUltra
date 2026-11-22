# Guía de Publicación (GitHub Releases, Obtainium, IzzyOnDroid y F-Droid)

Esta guía resume todo lo necesario para publicar la variante **`foss`** de **RetroVault Ultra (`com.retrovault.ultra`)** sin Google Play Billing, sin rastreadores y conservando la privacidad de tu identidad personal.

---

## 0. Privacidad del autor y respaldo de llaves

1. **Identidad pública en GitHub / GitLab:**
   - Usa la cuenta/organización **`nova-prog-open`** (igual que en `NovaMusic`) con correo privado (`Settings -> Emails -> Keep my email addresses private`) y commits locales firmados como:
     `git config user.name "RetroVault Contributors"`
     `git config user.email "noreply@retrovault.app"`
2. **Respalda tu keystore de firma:**
   - Archivo generado localmente: `keystore/retrovault-upload.jks` (`alias: retrovault`) y `release-signing.properties`.
   - **Nunca subas** `*.jks`, `*.keystore`, `*.p12`, `release-signing.properties` ni `app/src/store/jniLibs/` o `dist/`. Todos están excluidos en `.gitignore`.
   - Guárdalos en USB o nube cifrada: si los pierdes, los usuarios existentes no podrán actualizar sin desinstalar.
3. **Configura tu enlace de donación externo (opcional):**
   - Edita [`.github/FUNDING.yml`](../.github/FUNDING.yml) y/o pasa `-Psuperretro.donationUrl=https://ko-fi.com/tuusuario` en `gradle.properties` (solo afecta `foss` y `sideload`; `store` siempre lo bloquea en `""`).

---

## 1. Subir a GitHub y publicar `v1.2.0` (GitHub Releases + Obtainium)

1. Crea un repositorio público nuevo en `nova-prog-open` llamado **`RetroVaultUltra`** (vacío, ya tienes `LICENSE` GPL-3.0 y `fastlane/metadata/` incluidos).
2. Haz commit limpio y sube la rama `main` + etiqueta `v1.2.0`:
   ```powershell
   cd <repo-root>
   git config user.name "RetroVault Contributors"
   git config user.email "noreply@retrovault.app"
   git remote add origin git@github.com:nova-prog-open/RetroVaultUltra.git
   git add -A
   git commit -m "chore: RetroVault Ultra v1.2.0 FOSS & Play Store setup"
   git tag -a v1.2.0 -m "RetroVault Ultra v1.2.0"
   git push -u origin main
   git push origin v1.2.0
   ```
3. *(CI automático en futuros tags `v*`)* En **Settings -> Secrets and variables -> Actions** de GitHub, agrega los 4 secretos usados por [`.github/workflows/release.yml`](../.github/workflows/release.yml):
   - `RETROVAULT_KEYSTORE_BASE64`: salida base64 de `keystore/retrovault-upload.jks`
   - `RETROVAULT_KEYSTORE_PASSWORD`
   - `RETROVAULT_KEY_ALIAS`: `retrovault`
   - `RETROVAULT_KEY_PASSWORD`
4. **Publicar el Release `v1.2.0` ahora mismo** adjuntando ambos archivos generados en `dist\`:
   - `dist/RetroVaultUltra-v1.2.0-foss-universal.apk`
   - `dist/RetroVaultUltra-v1.2.0-foss-universal.apk.sha256`

### Instalación / Actualización con Obtainium
Cualquier usuario puede agregar `https://github.com/nova-prog-open/RetroVaultUltra` en **Obtainium** para instalar y recibir futuras actualizaciones automáticamente.

---

## 2. Enviar a IzzyOnDroid (recomendado primero — 1 a 5 días)

IzzyOnDroid distribuye el APK firmado directamente desde tus GitHub Releases verificando reproducibilidad / limpieza de dependencias propietarias (`billing-ktx` excluido en `foss` y `dependenciesInfo` deshabilitado).

1. Abre un Issue en: `https://gitlab.com/IzzyOnDroid/repo/-/issues/new`
2. Título sugerido: `App inclusion request: RetroVault Ultra (com.retrovault.ultra)`
3. Cuerpo sugerido:

```markdown
* **App Name:** RetroVault Ultra
* **Application ID:** com.retrovault.ultra
* **Source Code URL:** https://github.com/nova-prog-open/RetroVaultUltra
* **Release APK URL:** https://github.com/nova-prog-open/RetroVaultUltra/releases/latest
* **License:** GPL-3.0-or-later
* **Build Flavor:** `foss` (`assembleFossRelease` — zero Google Play Billing / Play Services / Firebase dependencies; `dependenciesInfo` disabled).
* **Metadata / Fastlane:** Included in `fastlane/metadata/android/` (`en-US` and `es-ES` descriptions, icon, featureGraphic, and clean screenshots).
* **APK Signature:** Signed with RSA-2048 key (`SHA-256: 6D:C2:A7:FB:2A:73:25:14:F2:57:BA:8B:E2:08:A2:9A:E8:E8:35:5D:4F:69:E6:29:5E:4D:9C:96:5D:FD:35:0D`).
* **Notes / Anti-Features:** Uses community HTTPS repositories on demand for optional box-art, cheat databases, dolphin-emu Sys data, and optional Libretro Buildbot core downloads (`NonFreeNet` / `TetheredNet` notice applicable for external core binary downloads; built-in demo "Star Blaster 16" compiles 100% from C++ source).
```

---

## 3. F-Droid Oficial (RFP / `fdroiddata`)

F-Droid oficial compila la app desde cero en su servidor y **suele exigir que no se descarguen ejecutables `.so` externos compilados fuera de F-Droid**. Si decides enviarla a F-Droid oficial después de IzzyOnDroid, abre el RFP en `https://gitlab.com/fdroid/rfp/-/issues/new` o MR en `fdroiddata` con `metadata/com.retrovault.ultra.yml`:

```yaml
Categories:
  - Games
License: GPL-3.0-or-later
AuthorName: RetroVault Contributors
SourceCode: https://github.com/nova-prog-open/RetroVaultUltra
IssueTracker: https://github.com/nova-prog-open/RetroVaultUltra/issues
Donate: https://github.com/nova-prog-open/RetroVaultUltra#apoyar-el-proyecto
AntiFeatures:
  - NonFreeNet

AutoName: RetroVault Ultra

RepoType: git
Repo: https://github.com/nova-prog-open/RetroVaultUltra.git

Builds:
  - versionName: 1.2.0
    versionCode: 3
    commit: v1.2.0
    subdir: app
    gradle:
      - foss

AutoUpdateMode: Version
UpdateCheckMode: Tags ^v.*$
CurrentVersion: 1.2.0
CurrentVersionCode: 3
```
