# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing and chain making, with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages.

## What's inside

- **Codex:** 338 techniques across 8 disciplines, each with a short "why it works" note, specs, tools, materials, what to learn first, tickable bench steps, practice exercises, self-checks, labelled diagrams, a good-vs-bad comparison, heat maps, common failures with right-vs-wrong pictures, master's notes, variations and safety. Bench mode shows the steps one at a time in large type and keeps the screen awake.
- **Learning paths:** 27 guided curricula (start here: the apprentice year, the bench jeweller's tests, your first silver ring, the stone setter, gold and heritage metals, ornament and colour, production workshop, fittings and findings, the engraver's road, master stone setter, through the ages, the finisher's bench, metal sense, the repair bench, hands at the bench, hollow and forged forms, from rough stone to setting, a safe workshop, the lapidary bench, the chaser's bench, the chain maker, the ring bench, the restorer, the casting workshop, colour in the fire, your first collection, filigree and granulation master) that track what you have mastered.
- **Ages:** 24 illustrated eras from Bronze Age gold and Ur to Art Deco and today, with hallmarks, materials, iconic pieces and linked techniques.
- **Skill tree:** a hexagon map from the core skills out to each discipline's masterwork, with ranks, goal routes and ready-made projects.
- **Fix it:** 177 common bench problems (solder won't flow, porosity, loose stones, cloudy enamel and more), each with the cause, the fix and the guides that teach it. Every guide also lists its own under "If it goes wrong".
- **Watch and My photos:** curated videos and a YouTube search on every guide, plus your own bench photos and notes, kept on your phone.
- **Search** across every technique, age and Fix it problem.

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
| `app/src/main/assets/codex/*.json` | All codex content: disciplines, paths, techniques and eras. Shared with the web preview. |
| `app/src/main/java/com/telchar/codex/data` | Content loader and progress store |
| `app/src/main/java/com/telchar/codex/ui` | Jetpack Compose screens, theme and components |
| `web/` | Browser preview of the app, built from the same content |
| `tools/validate_codex.py` | Content validator (runs in CI, strict) |
| `tools/build_web.py` | Builds the browser preview into `web/dist` |

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.

## Adding content

Content lives in JSON so it can grow without touching code. Each technique can carry `figs`: vector diagrams written in a tiny drawing format (paths `p`, circles `c`, rects `r`, lines `l`, text `t`, with named colours such as `mith`, `ember`, `gold`, `metal`). A step can show a figure inline with `"f": index`, and `heat` adds marks to the technique's heat map. Teaching fields: `prereqs` (technique ids to learn first), `practice` (graded exercises) and `checks` (how to judge your own work). Depth fields: `why` (why the method works), `variations` (other ways to do it) and `pf` (figure indexes shown as right-vs-wrong pictures under Common failures). Run `python3 tools/validate_codex.py --strict` after editing.
