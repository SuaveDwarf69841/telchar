# Telchar Forge for Blender

![Telchar Forge splash](docs/splash.png)

Telchar Forge turns Blender into a jewellery CAD in the Telchar style. It covers what a dedicated jewellery CAD does (sized shanks, stone library, heads, halos, pavé, cutters, weights, STL for casting), adds a GemCAD-style facet designer with a light return ray tracer, and ships a render studio so pieces look like product shots. Every part is parametric: change the size, stone or angle and the mesh rebuilds live.

It pairs with **The Forge** in the Telchar Android app. Both work in millimetres, share the same metals, stones and ring-size formula, and read and write the same binary STL.

| Softbox studio | Forge dark studio |
| --- | --- |
| ![Softbox render](docs/render_softbox.jpg) | ![Forge render](docs/render_forge.jpg) |

Both renders come straight out of `tools/hero.py`: a US 6.5 platinum band with a 150° eternity row, an 8.3 × 6 mm oval in 18k double claws and a 1.2 mm halo, built and lit entirely by the add-on.

## Install

Needs Blender 4.2 or newer (tested on Blender 5.3).

1. Build the zips: `python blender/tools/package.py` (or download them from a release).
2. **Add-on:** Blender > Edit > Preferences > Get Extensions > ⌄ menu > *Install from Disk…* and pick `telchar_forge-1.1.0.zip`.
3. **Branded workspace (optional):** Blender > ☰ > *Install Application Template…* and pick `telchar_forge_app_template.zip`. Then *File > New > Telchar Forge* starts Blender with the Telchar splash, the forge skin, a millimetre scene and trimmed workspaces (Forge, Sculpt & Model, Materials, Renders, Geometry Nodes, Scripting).
4. **Skin only:** Preferences > Themes > *Install…* and pick `blender/theme/telchar_forge.xml`, or press **Skin** in the Telchar sidebar.

Open the sidebar in the 3D view (`N`) and pick the **Telchar** tab, or use *Add > Telchar*.

## What is in it

**Workspace.** One click sets 1 unit = 1 mm, close clipping for tiny parts, a millimetre grid, a matcap that reads metal, Cycles studio settings, and the Telchar skin (the app's void, mithril, ember and gold palette across every editor).

**Ring sizes.** Live US, UK, EU, inner diameter and circumference. *Measure ring size* reads the size off any band you modelled yourself.

**Shanks and bands.** D shape, comfort, court, flat, flat court and knife edge profiles, tapered width and thickness from top to bottom, an open gap for bypass or adjustable rings, cathedral shoulders that rise to the head, and a signet flat top. The same band makes oval bangles (small, medium, large) and open cuffs. *Engrave inside* cuts any text into the inside of the band.

**Findings.** Loop and tube bails that sit on a pendant's top edge, stud posts with the back groove and a butterfly back (made as a mirrored pair if you like), and cable chain along any curve with its weight.

![Cathedral solitaire, bezel stud with butterfly back, pear pendant on a bail and chain](docs/pieces.jpg)

**Stones.** 13 cuts built from real facet designs: round, oval, pear, marquise and cushion brilliants, princess, trillion, emerald, asscher, baguette, single cut, rose cut and cabochon. 17 materials with real refractive index, dispersion and specific gravity, so the carat readout is true (a 6.5 mm round brilliant diamond comes out at 1.01 ct).

**Facet designer (GemCAD-style).** Every stone is a list of tiers you cut on a 96 index gear: side, angle, index positions (`3/6` means every 6 from 3, or list them as `03-09-15`), and either a fixed depth or a meetpoint (girdle top, girdle bottom, table, or a table corner). Because tiers cut to meetpoints, you can change an angle and the facets still meet. Save and share designs as `.tcut` files. *Export cutting diagram* writes an SVG with crown, pavilion and profile views, the index wheel and the cutting table, plus a plain text copy for the bench.

![Round brilliant cutting diagram](docs/diagram_round_brilliant.svg)

**Light performance.** A ray tracer follows light through the facets with Fresnel reflection, total internal reflection and three wavelengths. It reports brightness, contrast (head shadow), fire and leakage, and shows the face-up pattern. *Optimise angles* searches pavilion and crown angles for the stone's own refractive index and applies the best balance. For diamond it lands at about 40° pavilion, where real ideal cuts sit.

![Light return: shallow pavilion with fish-eye, ideal cut, long lower halves](docs/light_return_compare.png)

**Settings.** Prong heads (single or double claw, any count, gallery rails), bezels with a burnished lip and seat ledge, and seat cutters for every selected stone. Heads follow their stone: resize the stone and the head rebuilds. *Cut seats* booleans all cutters into a metal part with one modifier (the fast Manifold solver where Blender has it).

**Layouts.** Halo around any shape with a seat rail, eternity and channel rows around a shank (full or partial, one to five rows), and stones along any curve seated flush on a surface, with optional graduation. Repeated stones share one mesh, so big pavé fields stay light.

**Weight and stones.** Live metal weight for the whole piece after booleans, in any alloy, with a cast estimate. The spec sheet lists every part, the weight in all 13 metals, and stones grouped by type and size with carat totals.

**Bench checks.** *Walls* measures metal thickness everywhere and paints thin spots red, close ones amber and safe ones mithril, against the casting minimum for each metal. *Stones* finds stones that touch or sit closer than a setter can work, measured on the real facets, and selects them.

**Render studio.** True-to-alloy metal materials (yellow, rose and white golds, platinum, palladium, silver, copper, brass, titanium) in polished, satin, brushed, sandblast and hammered finishes, gem materials with dispersion and colour by depth, three lighting rigs (Softbox, Catalogue white, Forge dark) built from a procedural light tent, a seamless floor, a 100 mm macro camera framed on the piece, draft, preview and final quality, and a turntable.

**Pieces from the app.** In the Telchar app, a ring or setting guide's design sheet can send a `.tpiece` file. *Open app piece* (Add > Telchar, or the Print & Cast panel) builds it here: the shank at the same size, profile, widths, thicknesses, metal and finish, plus the stone in its prongs or bezel when there is one. The format is described in the main README.

**Print and cast.** Watertight binary STL in millimetres, scaled up for casting shrinkage, with the same header as the app. STL import for files from the app or any other CAD.

## Files

```
blender/
  telchar_forge/        the add-on (Blender extension)
    facet.py            facet engine, outlines and preset cuts
    optics.py           light return ray tracer
    diagram.py          SVG cutting diagrams
    geom.py             shanks, prongs, bezels, cutters, rails
    studio.py           materials, lighting, camera, render settings
    checks.py           wall thickness and stone spacing checks
    theme.py            the Telchar skin
  app_template/         File > New > Telchar Forge (startup.blend + splash)
  theme/                theme preset XML
  tests/check_ui.py     draws every panel against a recording layout to catch broken props or buttons
  tools/                package.py, hero.py (showcase render), build_template.py
```

Run `tools/hero.py` with Blender's Python module (`pip install bpy`) to rebuild the showcase ring and render it headless.
