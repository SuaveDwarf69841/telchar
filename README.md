# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing and chain making, with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages.

## What's inside

- **Codex:** 226 techniques across 8 disciplines, each with specs, tools, materials, what to learn first, tickable bench steps, practice exercises, self-checks, labelled diagrams, heat maps, common failures, master's notes and safety. Bench mode shows the steps one at a time in large type and keeps the screen awake.
- **Learning paths:** 14 guided curricula (start here: the apprentice year, the bench jeweller's tests, first silver ring, stone setter, gold and heritage metals, ornament and colour, production workshop, fittings and findings, the repair bench, hollow and forged forms, rough stone to setting, the casting workshop, colour in the fire, your first collection) that track what you have mastered.
- **Ages:** 24 illustrated eras from Bronze Age gold and Ur to Art Deco and today, with hallmarks, materials, iconic pieces and linked techniques.
- **Recall:** spaced-repetition drills built from the codex. Every spec, temperature and warning in a guide becomes a four-choice card, and cards come back just as they start to fade (1, 3, 7, 14, 30, 60 days). Your deck grows from the guides you read, mark, practise and master; "Drill ›" on a guide tests you on that guide alone.
- **Troubleshooter:** "What went wrong?" 54 bench problems (firescale, porosity, solder that won't flow, loose stones, cracked enamel, chains, plating, wax and moulds, hinges and more) with what you see, likely causes most common first, the fix for each, how to avoid it next time and the guides that teach the cure. Guides list the problems they cure.
- **Styles atlas:** 36 styles from Egyptian inlay and Etruscan granulation to Art Deco, Navajo and Zuni, and Brutalist, each with what to look for on a piece, a bench note, its age and the techniques that made it, plus an "Identify the style" quiz on the same spaced schedule as Recall.
- **Practice log:** log an attempt at any guide's practice exercises, tick the self-checks your piece passes, add time and notes. Each attempt is graded (Keep at it, Getting it, Nearly there, Bench-proven) and lists the checks to aim for next time; a fully passed attempt offers to mark the technique mastered. The hall keeps your bench record.
- **Glossary:** 113 bench words from alloy to yellow ochre, each with the guides that teach it. Every guide lists the glossary words it uses; tap one for its definition. Search finds words too.
- **Motion diagrams:** every guide diagram has ▶ Play, which redraws it stroke by stroke in the order it was drawn, so a procedure unfolds as it would at the bench (also in bench mode).
- **Design in the Forge:** ring and setting guides (15 of them) open a design sheet: ring size, metal, profile, width, thickness and, for settings, the stone and its setting, with a live shank weight. Send it as a `.tpiece` file to open in Telchar Forge for Blender.
- **Search** across every technique, word and age.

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

## The .tpiece format

A small JSON file the app sends to the Blender add-on. Units are mm, sizes US; names match the add-on's own lists.

```json
{ "telchar_piece": 1,
  "from": { "id": "prong-setting", "title": "Prong setting" },
  "shank": { "us": 7, "profile": "COMFORT", "width_top": 2.6, "width_bottom": 2.0,
             "thick_top": 1.8, "thick_bottom": 1.5, "metal": "14k yellow", "finish": "POLISHED" },
  "stone": { "gem": "Diamond", "shape": "round", "size": 6.5, "ratio": 1, "head": "PRONGS" } }
```

`stone` is `null` for a plain band. `profile` is one of D, COMFORT, COURT, FLAT, FLAT_COURT, KNIFE; `head` is PRONGS, BEZEL or NONE.

## Roadmap

See [ROADMAP.md](ROADMAP.md) for the development cycles planned next.

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.

## Adding content

Content lives in JSON so it can grow without touching code. Each technique can carry `figs`: vector diagrams written in a tiny drawing format (paths `p`, circles `c`, rects `r`, lines `l`, text `t`, with named colours such as `mith`, `ember`, `gold`, `metal`). A step can show a figure inline with `"f": index`, and `heat` adds marks to the technique's heat map. Teaching fields: `prereqs` (technique ids to learn first), `practice` (graded exercises) and `checks` (how to judge your own work). Run `python3 tools/validate_codex.py --strict` after editing.
