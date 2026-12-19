# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing, chain making and lapidary (sawing, cabochons, faceting, carving, intarsia and inlay), with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages.

## What's inside

- **Codex:** 366 techniques across 9 disciplines, each with a short "why it works" note, specs, tools, materials, what to learn first, tickable bench steps, practice exercises, self-checks, labelled diagrams, a good-vs-bad comparison, heat maps, common failures with right-vs-wrong pictures, master's notes, variations and safety. Bench mode shows the steps one at a time in large type and keeps the screen awake.
- **Learning paths:** 30 guided curricula (start here: the apprentice year, the bench jeweller's tests, your first silver ring, the stone setter, gold and heritage metals, ornament and colour, production workshop, fittings and findings, the engraver's road, master stone setter, through the ages, the finisher's bench, metal sense, the repair bench, hands at the bench, hollow and forged forms, from rough stone to setting, a safe workshop, the lapidary bench, the chaser's bench, the chain maker, the ring bench, the restorer, the casting workshop, colour in the fire, your first collection, filigree and granulation master, the master lapidary) that track what you have mastered.
- **Ages:** 24 illustrated eras from Bronze Age gold and Ur to Art Deco and today, with hallmarks, materials, iconic pieces and linked techniques.
- **Skill tree:** a hexagon map from the core skills out to each discipline's masterwork, with ranks, goal routes and ready-made projects.
- **Fix it:** 183 common bench problems (solder won't flow, porosity, loose stones, cloudy enamel and more), each with the cause, the fix and the guides that teach it. Every guide also lists its own under "If it goes wrong".
- **Watch and My photos:** curated videos and a YouTube search on every guide, plus your own bench photos and notes, kept on your phone.
- **Recall:** spaced-repetition drills built from the codex. Every spec, temperature and warning in a guide becomes a four-choice card, and cards come back just as they start to fade (1, 3, 7, 14, 30, 60 days). Your deck grows from the guides you read, mark, practise and master; "Drill ›" on a guide tests you on that guide alone.
- **Troubleshooter:** "What went wrong?" 111 bench problems (firescale, porosity, solder that won't flow, loose stones, cracked enamel, chains, plating, wax and moulds, hinges and more) with what you see, likely causes most common first, the fix for each, how to avoid it next time and the guides that teach the cure. Guides list the problems they cure.
- **Styles atlas:** 53 styles from Egyptian inlay and Etruscan granulation to Art Deco, Navajo and Zuni, and Brutalist, each with what to look for on a piece, a bench note, its age and the techniques that made it, plus an "Identify the style" quiz on the same spaced schedule as Recall.
- **Practice log:** log an attempt at any guide's practice exercises, tick the self-checks your piece passes, add time and notes. Each attempt is graded (Keep at it, Getting it, Nearly there, Bench-proven) and lists the checks to aim for next time; a fully passed attempt offers to mark the technique mastered. The hall keeps your bench record.
- **Glossary:** 369 bench words from alloy to yellow ochre, each with the guides that teach it. Every guide lists the glossary words it uses; tap one for its definition. Search finds words too.
- **Motion diagrams:** every guide diagram has ▶ Play, which redraws it stroke by stroke in the order it was drawn, so a procedure unfolds as it would at the bench (also in bench mode).
- **Search** across every technique, word, age and Fix it problem.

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

## Roadmap

See [ROADMAP.md](ROADMAP.md) for the development cycles planned next.

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.

## Adding content

Content lives in JSON so it can grow without touching code. Each technique can carry `figs`: vector diagrams written in a tiny drawing format (paths `p`, circles `c`, rects `r`, lines `l`, text `t`, with named colours such as `mith`, `ember`, `gold`, `metal`). A step can show a figure inline with `"f": index`, and `heat` adds marks to the technique's heat map. Teaching fields: `prereqs` (technique ids to learn first), `practice` (graded exercises) and `checks` (how to judge your own work). Depth fields: `why` (why the method works), `variations` (other ways to do it) and `pf` (figure indexes shown as right-vs-wrong pictures under Common failures). Run `python3 tools/validate_codex.py --strict` after editing.

## Credits

App icon photo: "Blacksmith's fire" by David Whelan, released under CC0 (public domain dedication), via [Wikimedia Commons](https://commons.wikimedia.org/wiki/File:Blacksmith%27s_fire_(30148481152).jpg).

Lapidary guide photos come from Wikimedia Commons under free licences (CC0, public domain, CC BY and CC BY-SA). Each photo's author, licence and Commons page are listed in `app/src/main/assets/codex/45p_photos_lapidary.json` and shown with the photo in the app.

Technique photos come from Wikimedia Commons under free licences (CC BY and CC BY-SA, listed in `99p_photos.json`), and from the open-access collections of [The Metropolitan Museum of Art](https://www.metmuseum.org/about-the-met/policies-and-documents/open-access) and [The Cleveland Museum of Art](https://www.clevelandart.org/open-access) under CC0 (listed in `99q_photos_museums.json`). Each photo's credit, licence and source page are shown with it in the app.
