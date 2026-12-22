# Handoff: how to pick this up and keep it correct

For anyone continuing this work, human or AI, starting from a fresh checkout and no context. Short
rules are in [../CLAUDE.md](../CLAUDE.md); the history is in [JOURNAL.md](JOURNAL.md).

## The purpose

A proper Scala Native binding for FLTK that people can rely on:
- **fltk-sys**: complete, generated, raw. Mechanical; regenerate rather than edit.
- **fltk-core**: the API people use. Typed, safe against the C++ ownership rules (no use-after-free
  reachable from Scala), every FLTK/cfltk quirk either fixed in code or documented with a test.
- **fltk-effect**: a thin functional layer (IO, Resource, fs2 streams) over core, never a second
  implementation.
- **Evidence for all of it**: 324 self-checking programs (194 ported from upstream projects),
  regression tests for every bug found here or reported elsewhere, fp versions of the
  examples that must behave and draw exactly like the core ones, a stress test and a 5-minute soak.

Nothing is published and no human has reviewed the code (see the README notice). The bar is: every
claim proved by a test or a source reference.

## Where things are

| What | Where |
|---|---|
| Raw bindings and their generator | `modules/fltk-sys`, `tools/bindgen` |
| Typed API | `modules/fltk-core/src/main/scala/fltk/` (`ops/ops.scala` is generated: the Scala name → cfltk function table) |
| Functional layer | `modules/fltk-effect/src/main/scala/fltk/effect/` |
| Ported programs (standalone, only fltk-core) | `examples/ports/src/main/scala/<origin>/`, with `assets/` and `licenses/`; run one with `examples/ports/run.sh rs.Editor` |
| Core checks and tests | `examples/upstream/src/main/scala/<origin>/<Name>Check.scala` (each runs its program and drives it from outside through `harness.Find`), the harness in `harness/`; `regress/` (bugs, gotchas), `upstreambugs/` (proof that upstream bugs still exist), `learn/` (checks for the programs in `examples/learn`) |
| Standalone recipes and tutorial steps | `examples/learn` (only fltk-core; run with `examples/learn/run.sh`) |
| fp versions | `examples/fp/src/main/scala/<origin>/`, same names as the core ones |
| Code both example binaries use | `examples/shared/src/main/scala/` (the screenshot harness, `sharedExamples` in `build.sbt`); FLTK helpers the ports and fp both use are in `examples/common/src/main/scala/` (`commonExamples`). fp doesn't depend on the ports: both define objects with the same names |
| Long-running tests | `examples/stress`, `examples/soak` |
| Every known bug and quirk | [FINDINGS.md](FINDINGS.md) |
| Catalog of examples, screenshots, memory/CPU | [EXAMPLES.md](EXAMPLES.md), `docs/screenshots/`, `docs/example-resources.tsv` |
| FLTK programs not yet ported | [PENDING-EXAMPLES.md](PENDING-EXAMPLES.md) |
| Core vs fp comparison | [FP-VS-CORE.md](FP-VS-CORE.md) |
| Licenses and provenance | [../NOTICE.md](../NOTICE.md), `examples/ports/licenses/` |
| The manual (static HTML) | `docs/book/index.html`, built from `docs/manual/` by `tools/gen-book.py` |

## How to verify everything

Run this from a clean build after any change you can't fully reason about (merges, core changes,
work done in parallel). It takes about 25 minutes. The desktop must be quiet: nobody touching mouse
or keyboard, screen awake, no other GUI programs running.

```sh
sbt --batch "clean; compile"                       # no warnings expected
sbt --batch "stress/nativeLink; soak/nativeLink; fp/nativeLink"
docs/gen-examples.sh                               # all core examples; only new examples get screenshots
SKIP_LINK=1 examples/fp/fp-compare.sh              # twice; 0 different both times
SKIP_LINK=1 examples/fp/fp-compare.sh
SCALANATIVE_MAX_HEAP_SIZE=32m target/out/native0.5/scala-3.10.1/stress/stress
target/out/native0.5/scala-3.10.1/soak/soak        # 5 minutes; memory must stay flat
target/out/native0.5/scala-3.10.1/fp/fp --soak     # 5 minutes, the same through fltk-effect
git grep -n -I -E "/Users/|/home/|/private/|/var/folders" -- . ":!CLAUDE.md" ":!docs/HANDOFF.md"   # must print nothing
```

Latest results (2026-12-22, `69ab71f`, the fix for tasks queued behind a nested loop): on macOS,
core smoke 324/324, fp smoke 169/169, stress passed. At `a7bed29`, before it: a 60 s fp soak passed;
at `39a2328`: fp-compare 130 identical, 0 different, 48 skipped (`compare-skip.txt`), core and fp
soaks (5 minutes) passed (58,794 and 33,534 cycles, memory flat). On Linux, in containers
(`SUITES="core fp stress" tools/linux/test.sh <build> '.*'`): the bundled build passes all of it,
core 324/324, fp 169/169, stress (11 of 11 runs). The system build (Arch's FLTK 1.4.5, an x86_64
image, emulated on this arm64 machine, many times slower): core 316/324, fp 168/169, stress passed;
each failure is a check slower than its deadline there (7 the harness reports so,
`fltktest/threads` its own 25 s, the fp `rs/fb` 4 frames in 500 ms where it wants 6). The first full
runs found bugs, fixed since: FINDINGS 15.3-15.5 and §11 (reading back an undrawn window, measuring
at size 0, a flood of queued tasks starving the event loop, a task queued behind a nested loop not
running in it).
The last pass that included a clean build is in the message of commit `6edb57a`.

## How the tests work, and how to add one

- **A core example** is `object X extends harness.Example` with `def source` (provenance), `run()`
  (the program), `selfTest()` (runs about 0.3 s after start, on the GUI thread: drive the UI with
  `doCallback`, `handleEvent`, setters, and assert the result) and optionally `finalCheck()` (at the
  deadline, or right after `run()` returns). The build registers every such object; its scaladoc
  becomes its catalog description. `smoke.sh` runs each one in its own process for 1 s and fails on
  any exception, including ones thrown inside FLTK callbacks.
- **A regression test** is the same, with `Source.regression(summary, Ref(...)*)` linking its
  evidence. Prove it: it must fail on the old behaviour (restore it temporarily) and pass on the fix.
- **An fp version** is `object X extends harness.FpExample` in `examples/fp`, same `name`,
  `mirrors = Some(<core file>)`, and the same assertions as the core version. `fp-compare.sh` runs
  both versions in the same session and compares their screenshots byte for byte. If the picture
  depends on time, add it to `examples/fp/compare-skip.txt` with the reason. Focus, cursor or hover
  differences are never a reason: rerun on a quiet desktop.
- **Screenshots** in `docs/screenshots/` are baselines. `gen-examples.sh` only adds missing ones.
  Use `REGEN_SHOTS=1 docs/gen-examples.sh <regex>` only when an example's look really changed.

## How to work

1. **Look before you change.** Read the FLTK source (`native/fltk-sys-1.5.24/cfltk/fltk/src`) and
   the cfltk wrapper (`native/fltk-sys-1.5.24/cfltk/src`, `include/cfltk`) for anything touching
   memory, ownership or the event loop. Most bugs in FINDINGS come from cfltk wrappers that differ
   from FLTK.
2. **Fix in the lowest layer that owns the problem**: core protects against FLTK/cfltk traps; the
   effect layer only adapts core to IO and streams.
3. **Prove it**: a regression test that fails without the fix, then the full verification above if
   the change is shared code.
4. **Record it**: a FINDINGS entry (what, evidence, fix or workaround, test), the JOURNAL if it was
   a phase of work.
5. **Commit small**, each commit explaining why.

### Parallel agents

Large mechanical work (porting dozens of examples) was done by several agents, each in its own git
worktree, merged with `--no-ff`. Lessons:
- Give each a disjoint slice and tell it to add new files rather than edit shared ones. Shared
  lists (`compare-skip.txt`, docs) still conflict, but trivially.
- `native/` is gitignored, so a fresh worktree has no libraries. Agents symlinked
  `native/lib` and `native/fltk-sys-1.5.24` to the main checkout. They must remove the links before
  finishing; check with `ls -la <worktree>/native` before removing a worktree.
- Tell them to commit every few items: usage limits stop agents without warning, and a worktree
  with no commits is cleaned up and its work lost.
- Parallel GUI programs steal each other's focus, so screenshot comparisons are only conclusive
  after merging, on a quiet desktop.
- Merge on agent reports plus tests is not review: plan a consistency pass afterwards.

## Open work, in priority order

Smaller and provable first.

1. **Typed wrappers for core gaps** (FINDINGS §12), where cfltk has the function. Only cfltk's C
   API may be called, by the library, the examples and the tests alike: no shims, no C++ symbols, no
   OS APIs. Done: `Fl::option`, overlay drawing, box borders, the event dispatcher, custom box types
   (`App.setFrameTypeCb`), `setSystemScheme`, `setVisual`, `clearFocus`, `clearBelowMouse`,
   `Screen.scalingPerScreen`. What's left has no cfltk function (settable event data, animated GIF
   loading, `Fl_Scheme_Choice`) and stays a gap. The examples' remaining raw calls are in the
   `cfltk/` ports and `rs/sys_simple` (raw on purpose: they show the C API), the harness's timers, and the regression
   tests that exercise raw calls.
2. **The manual** (sources in `docs/manual`, generated into `docs/book` by `tools/gen-book.py`): keep it generated from code where possible; extend recipes. It is
   also served by GitHub Pages from `docs/` (README); after changing `tools/gen-book.py`'s links
   or `book.js`, run `node tools/check-pages.js <owner> <repo>`.
3. **Tutorials and recipes** (plan in [research/recipe-catalog.md](research/recipe-catalog.md)):
   standalone programs in `examples/learn` (one file, or one directory per tutorial step; only
   fltk-core; run with `examples/learn/run.sh`). Their checks are in upstream's `learn` package and
   find the widgets from outside (`harness.Find`), so the programs carry no test code. The manual
   copies whole files (`<!-- snippet: path -->`). Done: 36 recipes (24 added on 2026-12-20, by category: buttons and input, layout, menus, dialogs, lists, drawing, timers and threads, keys, look and feel; 8 on 2026-12-21: a splash screen, hover effects, an Open Recent submenu, a to-do list, a million-row table, text that fits its box, the Game of Life, a debounced search) plus 4 fp recipes (`examples/learn/.../fprecipes`: a debounced search with `debounce`, a stopwatch with `Mvu.withSubscriptions`, dice with `Mvu.sync`, a to-do list with `keyedChildren`; checked by `examples/fp/smoke.sh learn/fprecipes`), T1 tic-tac-toe, T2 calculator (6 steps), T3 7GUIs (tasks 6 and 7 new, 1 to 5 ported earlier), T4 address book (8 steps), T5 drawing program (8 steps), T6 model / update / view in fp (tic-tac-toe in 4 steps, the address book in 3; `fltk-effect` programs, checked by `examples/fp/smoke.sh learn/`). The checks drive the widgets through their API (`harness.Find.press`, `enter`, `pickMenuItem`): cfltk can't set event data, so key and mouse handling isn't checked. Next: more
   recipes from the catalog.
4. **Ideas for fltk-effect** in [research/fp-architectures.md](research/fp-architectures.md), section 5.
   All nine are done (2026-12-21): 1 (handle hook released), 2 (`Loop` and `Mvu` in the library), 3 (`View`, `syncValue`), 4 (`Mvu.sync`), 5 (`Drawing.PerBatch`), 6 (`keyedChildren`), 7 (`Mvu.withSubscriptions`), 8 (`Buffering`), 9 (`fltk-effect-testkit`). Each has a regression test in `examples/fp/src/main/scala/regress/`; 4, 6 and 7 are shown by the fp recipes. (The
   other research items are done or upstream's: cfltk's tree open/close icon leak, FINDINGS 3.15,
   can't be fixed here.)
5. **An intermittent failure to watch:** `go/timeout` once ended abnormally in a full core smoke
    run (2026-12-19); 86 reruns all passed. The likely cause, since fixed: the core harness counted
    the self-test's deadline from process start, so a slow start left it less time. If it recurs,
    smoke.sh now names the signal. It passed in the full runs of 2026-12-21 and 2026-12-22.
6. **More FLTK programs**: none left pending in [PENDING-EXAMPLES.md](PENDING-EXAMPLES.md); 4 are
   skipped for safety (processes, the clipboard), and the notes say what each port left out. Ported
   from FLUID files (2026-12-22), translated by hand: `test/fast_slow.fl`, `test/resize.fl`,
   `test/radio.fl`, `test/inactive.fl`, `examples/fluid-callback.fl`, `test/valuators.fl`, `test/tabs.fl`, `test/keyboard_ui.fl`, `test/mandelbrot_ui.fl`, `test/preferences.fl`, `test/tree.fl`, `test/checkers_pieces.fl` (the images of `test/checkers.cxx`), each with a header saying so.
7. **Missing cfltk functions** (FINDINGS §9) stay gaps until cfltk adds them: cfltk isn't ours, and
   nothing here may go around it. Linux: both builds (`FLTK_LINK=bundled|system`, README "Three ways
   to build") link and run in containers (`tools/linux/test.sh`); the full core smoke passes with
   the bundled build, and so do the fp smoke and stress (`SUITES="core fp stress"`). The system
   build runs only emulated here (Arch has no arm64 image), where 9 slow checks miss their
   deadlines; on an x86_64 machine it would run at full speed. Not run on Linux yet: fp-compare
   and the soaks.
