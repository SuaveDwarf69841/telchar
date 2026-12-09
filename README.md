# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing and chain making, with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages and includes **The Forge**, a small jewellery CAD designer.

## Install

Every push to `main` builds a signed APK with GitHub Actions.

1. Open the [latest release](../../releases/tag/latest) on your Android phone.
2. Download `Telchar.apk` and open it. Allow "install unknown apps" for your browser when asked.

## Build locally

Requires JDK 17 and the Android SDK (API 35).

```
./gradlew assembleRelease
```

## Project layout

| Path | What |
| --- | --- |
| `app/src/main/assets/codex/*.json` | All codex content: disciplines, techniques, eras, tables. Shared with the web preview. |
| `app/src/main/java/com/telchar/codex/data` | Content loader and progress store |
| `app/src/main/java/com/telchar/codex/ui` | Jetpack Compose screens, theme and components |
| `app/src/main/java/com/telchar/codex/ui/forge` | The Forge jewellery designer |
| `web/` | Browser preview of the app, built from the same content |
| `tools/validate_codex.py` | Content validator (runs in CI) |

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.
