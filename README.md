# Telchar · The Smith's Codex

An Android learning codex for jewellery and trinket craft, named for the legendary dwarven smith of Nogrod.

Telchar covers silversmithing, goldsmithing, stone setting, filigree and granulation, enamelling, chasing and engraving, casting, finishing and chain making, with step-by-step bench procedures, temperatures, alloys, solder grades, tool lists, common failures and safety notes. It also traces the history of jewellery styles through the ages and includes **The Forge**, a small jewellery CAD designer.

## What's inside

- **Codex:** 38 techniques across 8 disciplines, each with specs, tools, materials, tickable bench steps, labelled diagrams, heat maps, common failures, master's notes and safety.
- **Learning paths:** 5 guided curricula (first silver ring, stone setter, gold and heritage metals, ornament and colour, production workshop) that track what you have mastered.
- **Ages:** 24 illustrated eras from Bronze Age gold and Ur to Art Deco and the CAD era, with hallmarks, materials, iconic pieces and linked techniques.
- **Bench tables:** ring sizes and blank lengths, metals, solders, karat fineness, gemstones for setters, stone weight formulas, wire gauges, saw blades, enamel firing, patinas and burs.
- **Bench calculators:** ring resizing, metal weight conversion (including wax to metal) and karat alloy mixing.
- **The Forge (3D jewellery CAD):** a rotatable, zoomable 3D ring builder with five shank profiles, tapered width and thickness, US sizes, nine gem cuts, 4-prong, 6-prong, 4 and 6 prong basket and bezel heads, halo, three-stone, half and full eternity layouts and pavé shoulders, cathedral shoulders and an under-bridge grown to meet the head, clearance checks with red problem markers, engraving inside bands and monograms or mirror-cut seals on signet faces, and automatic stone placement and shared beads, total carat weight, signet, bangle and cuff, pendant, stud and hoop earring builders, weight across a size range, casting shrinkage compensation on export, undo and redo, exact metal weight from the mesh in every metal, carat estimate, manufacturability checks and binary STL export for printing or casting. Also a 2D ring plan and pendant designer with dimensioned drawings, bill of materials, quote estimate, saved designs and a shareable spec sheet.
- **Forge Studio (free-form jewellery CAD):** a JewelCAD, MatrixGold and Blender style modeller inside The Forge. A scene of objects you move, rotate and scale by touch (with axis locks, nudges and group selection); 9 primitives and 19 jewellery parts (shanks, 13 gem cuts, prongs, bezels, galleries, beads, jump rings, bails, twisted wire, filigree scrolls, rope and beaded borders, chains, hearts, stars, leaves, lettering, seat cutters, casting sprues); a sketch pad whose spline curves become revolves, extrusions, wire on a path, custom ring profiles, rail sweeps and lofts; a modifier stack (linear and polar arrays, array on curve, flow along curve, mirror, twist, taper, bend to ring, subdivision, smoothing, hammer texture, engine-turned surface patterns, inflate, shell); fast BSP booleans with one-tap seat cutting; stones set by tapping a surface, even or graduated rows along a curve, pavé across a whole surface with shared beads raised between stones, and one-tap prongs, bezels, galleries, baskets and halos; diamond brilliance and fire in the viewport, section view, measuring, sculpting with mirror symmetry, wall-thickness heat map; live weights per alloy, carat-accurate stone schedule, stone clash and finger-clearance checks, fitting a band to a target weight, ring resizing, a bench cut list of wire and sheet lengths, quotes and a shareable spec sheet; STL and OBJ import and export with casting shrinkage, PNG snapshots, seven templates, a design library, a desktop-CAD command map and eight guided CAD lessons tied to the Codex.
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
| `app/src/main/java/com/telchar/codex/ui/forge` | The Forge jewellery designer |
| `app/src/main/java/com/telchar/codex/ui/forge/Studio*.kt`, `Csg.kt` | Forge Studio: scene model and modifiers, screen, viewport and sketch pad, lessons, booleans |
| `app/src/test/java/com/telchar/codex/ui/forge/StudioGeometryTest.kt` | Geometry unit tests run by CI: volumes, booleans, carats, ring sizes, lessons, templates |
| `web/` | Browser preview of the app, built from the same content |
| `tools/validate_codex.py` | Content validator (runs in CI, strict) |
| `tools/build_web.py` | Builds the browser preview into `web/dist` |

## Content notes

Temperatures, solder flow points and alloy figures are typical values from common suppliers and references; always check the data sheet for the specific product you buy. Safety notes are a starting point, not a substitute for proper training and ventilation.

## Adding content

Content lives in JSON so it can grow without touching code. Each technique can carry `figs`: vector diagrams written in a tiny drawing format (paths `p`, circles `c`, rects `r`, lines `l`, text `t`, with named colours such as `mith`, `ember`, `gold`, `metal`). A step can show a figure inline with `"f": index`, and `heat` adds marks to the technique's heat map. Run `python3 tools/validate_codex.py --strict` after editing.
