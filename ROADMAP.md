# Telchar roadmap

Where the app stands, what a best-in-class craft learning tool needs, and the order we build it in.
Each cycle is one pull request to `main` that keeps CI green (content validator, unit tests, release build, emulator smoke test).

## Where main stands (audited 13 Dec 2026)

- **Codex:** 226 techniques across 8 disciplines, each with steps, specs, tools, pitfalls, tips, safety, diagrams, heat marks, practice exercises, self-checks, prerequisites and video searches.
- **Learning paths:** 14 guided curricula. **Skill tree** with ranks, goal routes, daily quests, EXP, loot and a forge timer.
- **Ages:** 24 eras with hallmarks, materials, iconic pieces and linked techniques.
- **Bench mode**, search, recently read, your own photos per guide, self-updating APK releases.
- **Not in the app:** CAD, calculators and reference tables. These were removed on purpose ("Cut the app back to techniques, learning paths and ages", "Remove every remaining trace of CAD"). Jewellery CAD now lives in the **Telchar Forge for Blender** add-on (PR 1). The old in-app renderer branch (`claude/forge-cycle-13-renderer`) builds on the removed CAD code, so it is not reused.

## What the best learning tools do that Telchar doesn't yet

1. **Make you retrieve, not just read.** Retrieval practice and spaced repetition are the two best-evidenced study methods (Carpenter et al., *Nature Reviews Psychology* 2022; CMU Eberly Center). Telchar is rich to read but never asks you to recall anything.
2. **Diagnose real failures.** At the bench the question is usually "why did that go wrong?": firescale, porosity, solder that won't flow, a loose stone. The answers are spread across 650+ pitfalls with no way in from the symptom.
3. **Teach you to see styles.** History is a list of eras; a learner also needs to recognise a style on sight and know which techniques made it.
4. **Close the loop on practice.** Exercises and self-checks exist, but there is no place to log an attempt, grade it against the checks and see progress over time.
5. **Show motion.** Static diagrams can't show a hammer angle, a torch path or a graver rock.
6. **Connect learning to designing.** Going from a guide (a bezel, a claw setting) to a design in the Blender Forge should be one tap.

Existing hobby apps in this space are mostly beading pattern libraries and shallow DIY tutorials; none goes deep on metalsmithing, setting and historical technique, which is Telchar's lane.

## Cycles, in priority order

| # | Cycle | What ships |
| --- | --- | --- |
| 1 | **Recall** ✓ | Spaced-repetition drills generated from the codex: every spec, heat mark and pitfall becomes a four-choice card (about 1,400 in all). Leitner schedule (1, 3, 7, 14, 30, 60 days). Deck grows from what you read, mark, practise and master. Recall plate on the hall, "Drill ›" on every guide. |
| 2 | **Troubleshooter** ✓ | "What went wrong?" Pick a symptom (firescale, pits, solder balled up, cracked shank, cloudy enamel, loose stone…), get the likely causes ranked, the fix, and links to the guides. New `troubles` content with a validator rule that every link resolves. |
| 3 | **Styles atlas** ✓ | Named styles and movements (Etruscan granulation, Georgian, Victorian mourning, Arts and Crafts, Art Nouveau plique-à-jour, Art Deco, Mughal kundan, Celtic and Viking, Mid-century, contemporary) with how to recognise them, the techniques behind them and an "identify the period" recall deck. |
| 4 | **Practice log** ✓ | Log an attempt at any practice exercise with photos, grade it against the guide's self-checks, see attempts over time. Mastery can require a passing logged attempt, so it is earned, not ticked. |
| 5 | **Glossary everywhere** ✓ | 113 bench terms with "see technique" links; every guide lists the words it uses, tap for the definition; glossary in search. |
| 6 | **Motion diagrams** ✓ | Animate the existing vector figures step by step (draw-on paths, moving torch and hammer marks) so procedures play like a demonstration. |
| 7 | **Design in the Forge** ✓ app side (add-on importer to follow in the Blender PR) | From a setting or construction guide, export a parameter file the Blender add-on opens as a starting design (stone size, bezel wall, prong count, metal). Keeps CAD in Blender, where it was moved. |
| 8 | **Polish and accessibility** ✓ Android pass done; web preview parity still to do | Bring Recall and later features to the browser preview; accessibility pass (TalkBack labels, large text), performance on low-end phones. |

Cycles 2 to 5 are content-heavy and can be researched in parallel; 6 and 7 depend on nothing else.

## Phase 2

Phase 1 built the learning tools. Phase 2 widens what they cover and joins them up, one pull request on top of PR 10.

| # | Cycle | What ships |
| --- | --- | --- |
| 9 | **Recall for words and problems** ✓ | Glossary words ("Which bench word means…?") and troubleshooter causes ("What most often causes…?") join Recall, drawn from the guides you study. |
| 10 | **Troubleshooter, second bench** ✓ | 24 more problems (54 in all): chains and findings, wax and moulds, plating, mokume and fold-forming, engraving, stone damage from heat, tarnish and wear on finished work. |
| 11 | **Styles atlas, second shelf** ✓ | 15 more styles (36 in all): Egyptian inlay, Hellenistic, Roman, Gothic, Berlin iron, Scottish pebble, Taxco silver, Navajo and Zuni, Meiji, Scandinavian modern, Bauhaus, 1970s gold, Korean ornament, Portuguese filigree, Georgian paste. |
| 12 | **Web preview parity** ✓ (practice log and design sheet stay Android-only) | Recall, troubleshooter, styles atlas, glossary and design sheet in the browser preview, so the app can be tried on any computer. |
