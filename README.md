# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing and chain making, with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages.

## What's inside

- **Codex:** 51 techniques across 8 disciplines, each with specs, tools, materials, tickable bench steps, labelled diagrams, heat maps, common failures, master's notes and safety. Bench mode shows the steps one at a time in large type and keeps the screen awake.
- **Learning paths:** 7 guided curricula (first silver ring, stone setter, gold and heritage metals, ornament and colour, production workshop, fittings and findings, the repair bench) that track what you have mastered.
- **Ages:** 24 illustrated eras from Bronze Age gold and Ur to Art Deco and the CAD era, with hallmarks, materials, iconic pieces and linked techniques.
- **Bench tables:** ring sizes and blank lengths, metals, solders, karat fineness, gemstones for setters, stone weight formulas, wire gauges, saw blades, enamel firing, patinas, burs, fineness stamps and hallmarks, UK assay office marks, the polishing sequence and number drill sizes.
- **Bench calculators:** ring resizing, ring size converter (US, UK, ISO, Japanese), ring blank length, metal weight by shape, metal and wax conversion, karat alloy mixing, wire gauge, stone carats and size, bezel strip, chain and jump rings, scrap melt value and job quotes. Your hourly rate, markup, tax and metal prices are remembered, and a quote can start a commission.
- **The workshop:** Bench Trials quizzes written from the Codex figures, a Bench Journal for logging pieces with photos, streaks and backup, bench timers, your own notes on every technique, and a glossary of 86 bench words with spaced-repetition flashcards.
- **Running the bench:** Commissions from enquiry to collection with due dates, quotes, payments, an optional 8 am reminder and CSV export; Bench Stock for tools and supplies with reorder levels and a shopping list. Search covers your own work as well as the Codex.
- **Progress:** mark techniques to study, tick off steps at the bench, and track mastery.

## Install

**[Download Telchar.apk](https://github.com/SuaveDwarf69841/telchar/releases/latest/download/Telchar.apk)** on your Android phone and open it. Allow "install unknown apps" for your browser when asked.

After that, Telchar keeps itself current: whenever a newer build is published it offers **Update now**, downloads it and hands it to Android's installer. Every push to `main` builds, tests and publishes a numbered release (`v1.0.<build>`), signed with the same key so each one installs over the last.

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
| `web/` | Browser preview of the app, built from the same content |
| `tools/validate_codex.py` | Content validator (runs in CI, strict) |
| `tools/build_web.py` | Builds the browser preview into `web/dist` |

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.

## Adding content

Content lives in JSON so it can grow without touching code. Each technique can carry `figs`: vector diagrams written in a tiny drawing format (paths `p`, circles `c`, rects `r`, lines `l`, text `t`, with named colours such as `mith`, `ember`, `gold`, `metal`). A step can show a figure inline with `"f": index`, and `heat` adds marks to the technique's heat map. Run `python3 tools/validate_codex.py --strict` after editing.
