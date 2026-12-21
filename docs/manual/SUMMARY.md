# Summary

<!--
Chapter order of the book. `tools/gen-book.py` reads this file.

- `# Title` starts a part (shown as a heading in the sidebar).
- `- [Title](file.md)` is a chapter; indent by two spaces for a sub-chapter.
- `docs/manual/*.md` are hand-written. Paths starting with `../` render another
  file of the repo into the book (e.g. `../FINDINGS.md` becomes `findings.html`).
- `@api-core`, `@api-effect`, `@api-sys`, `@api-enums`, `@api-index`,
  `@api-cfltk-index`, `@api-rs-names` are generated from the Scala and cfltk sources.
-->

[Introduction](introduction.md)

# Getting started

- [Building and running](getting-started.md)
- [The three layers](layers.md)

# Tutorial

- [A first window](tutorial-first-window.md)
- [Callbacks and events](tutorial-callbacks.md)
- [Layouts: Flex, Grid, Pack and by hand](tutorial-layouts.md)
- [Menus](tutorial-menus.md)
- [Dialogs](tutorial-dialogs.md)
- [A text editor](tutorial-text-editor.md)
- [Drawing and custom widgets](tutorial-drawing.md)
- [Images](tutorial-images.md)
- [Timers and threads](tutorial-timers-threads.md)
- [The fp layer: IO, Resource, Stream](tutorial-fp.md)
- [Tic-tac-toe, from nothing to a game](tutorial-tictactoe.md)
- [A calculator, step by step](tutorial-calculator.md)
- [The 7GUIs: seven classic tasks](tutorial-7guis.md)
- [An address book: forms, lists and files](tutorial-address-book.md)
- [A drawing program](tutorial-paint.md)
- [Model, update, view in fp](tutorial-mvu.md)

# Concepts

- [How it works, from first principles](how-it-works.md)
- [Ownership and deletion](concepts-ownership.md)
- [Threads and the event loop](concepts-threading.md)
- [Strings and C memory](concepts-strings-memory.md)
- [Images and pixel buffers](concepts-images.md)
- [Drawing and surfaces](concepts-drawing.md)
- [Rules of the fp layer](concepts-fp-rules.md)
- [Names: FLTK, cfltk, fltk-sys, fltk-core, fltk-rs](concepts-names.md)

# Gotchas and recipes

- [Gotchas](gotchas.md)
- [Recipes](recipes.md)

# API reference (generated)

- [How to read the reference](api-guide.md)
- [Type index](@api-index)
- [fltk-core](@api-core)
- [Enums](@api-enums)
- [fltk-effect](@api-effect)
- [fltk-sys and cfltk](@api-sys)
- [cfltk function index](@api-cfltk-index)
- [fltk-rs names](@api-rs-names)

# Reference

- [Versions and older documentation](versions.md)
- [Glossary](glossary.md)
- [Examples catalog](../EXAMPLES.md)
- [fp and core side by side](../FP-VS-CORE.md)
- [Findings: bugs and quirks](../FINDINGS.md)
- [Examples not ported yet](../PENDING-EXAMPLES.md)
- [Journal](../JOURNAL.md)
- [Draft upstream reports](../upstream-reports.md)
- [Research notes](../research/README.md)
  - [Other FLTK bindings](../research/other-bindings.md)
  - [The FLTK manual, checked](../research/fltk-docs.md)
  - [Upstream status of our findings](../research/fltk-upstream-status.md)
  - [The cfltk/fltk-rs ecosystem](../research/moalyousef-ecosystem.md)
  - [Functional UI architectures](../research/fp-architectures.md)
  - [GC'd languages and C++ toolkits](../research/gc-cpp-interop.md)
  - [Recipe and tutorial catalog](../research/recipe-catalog.md)
- [Licenses and notices](../../NOTICE.md)
