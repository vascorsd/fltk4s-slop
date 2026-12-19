# Research: what others learned, and what we take from it

The goal is for this repository to collect what is known about binding FLTK from a garbage-collected
language: FLTK's own documentation and bug tracker, the cfltk/fltk-rs ecosystem, every other binding,
and functional UI architectures. Each note cites its sources (a URL at a pinned commit, or a file and
line in the pinned FLTK/cfltk sources). Anything not checked against a source says so.

## Notes

| File | What it covers |
|---|---|
| [other-bindings.md](other-bindings.md) | 15 bindings in 12 languages (2026-12-15): callbacks, ownership, strings, images, threads |
| [fltk-docs.md](fltk-docs.md) | The FLTK 1.4 manual and class reference, read whole and checked against our FINDINGS and manual |
| [fltk-upstream-status.md](fltk-upstream-status.md) | Each "FLTK behaviour" or "cfltk bug" finding looked up in FLTK's and cfltk's trackers and release notes |
| [moalyousef-ecosystem.md](moalyousef-ecosystem.md) | The cfltk/fltk-rs author's other repositories and the fltk-rs organisation: patterns, helpers, demos |
| [fp-architectures.md](fp-architectures.md) | Elm-style and stream-based UI architectures over FLTK and in Scala, compared with fltk-effect |
| [gc-cpp-interop.md](gc-cpp-interop.md) | How other GC'd languages bind C++ toolkits (Qt, GTK, wx, SWT, …): ownership patterns, by name |
| [recipe-catalog.md](recipe-catalog.md) | Recipes and tutorials taken from other toolkits' teaching material, mapped to our API |

## Round 2 plan (2026-12-18)

1. **Research** (the notes above). No GUI runs; downloaded sources are read, never built or run.
2. **Recheck assumptions**: every contradiction or new item from the notes becomes either a FINDINGS
   change (with its source), a test, or an entry in HANDOFF's open work.
3. **How it works, drawn**: a manual chapter that builds the model from first principles (C ABI,
   C++ objects, the GC, who owns what, how a click travels through the layers) with diagrams.
4. **Recipes**: one small, compiled program per recipe, with its screenshot, in the manual.
5. **Tutorials**: programs built step by step (beginner: tic-tac-toe; then larger ones), each step a
   compiled program with a screenshot.

Screenshots for 4 and 5 need a quiet desktop and are taken in a separate run.
