# Podklad

Podklad

Moderní Android aplikace pro správu a export CSV definovaných formulářů.
- Import CSV definic a jejich validace
- Moderní Material 3 UI

## Technické informace

_Doplněno při auditu dokumentace 2026-12-14 (automaticky ověřeno ze stromu repozitáře, jazyků a workflow). Původní text výše zůstal zachován._

- **Repozitář:** [RaviSileb/Podklad](https://github.com/RaviSileb/Podklad) · viditelnost PUBLIC · poslední push 2026-12-09
- **Jazyky:** Kotlin 57610 B
- **Velikost:** 26 souborů · 6 commitů (včetně datových snapshotů, pokud jde o datový repo)
- **CI:** build.yml, release.yml

### Struktura

```text
.github
.gitignore
README.md
app
build.gradle.kts
gradle.properties
gradle
gradlew
gradlew.bat
settings.gradle.kts
```

### Build a spuštění

```bash
./gradlew assembleDebug   # debug APK (případně modul dle struktury repa)
./gradlew testDebugUnitTest
```
Instalace na zařízení: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (cestu ověř podle modulu).

### Testy

V repu je 1 testovacích souborů. Spuštění: `./gradlew testDebugUnitTest` (unit) a dle potřeby `connectedDebugAndroidTest`.

### Konfigurace a bezpečnost

Tajné hodnoty (API klíče, hesla, signing) nikdy nepatří do gitu — používej proměnné prostředí, `.env` mimo repo (vzor `.env.example`, pokud existuje), GitHub Secrets v CI a na Androidu Android Keystore. Konkrétní proměnné hledej v konfiguračních souborech repa.

### Související repozitáře

Přehled všech repozitářů účtů IvarBeIis a RaviSileb, srovnání vývoje a kuchařka: [RaviSileb/seznam_repo](https://github.com/RaviSileb/seznam_repo).
