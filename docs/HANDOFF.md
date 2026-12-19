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
- **Evidence for all of it**: about 190 self-checking example programs ported from upstream
  projects, regression tests for every bug found here or reported elsewhere, fp versions of the
  examples that must behave and draw exactly like the core ones, a stress test and a 5-minute soak.

Nothing is published and no human has reviewed the code (see the README notice). The bar is: every
claim proved by a test or a source reference.

## Where things are

| What | Where |
|---|---|
| Raw bindings and their generator | `modules/fltk-sys`, `tools/bindgen` |
| Typed API | `modules/fltk-core/src/main/scala/fltk/` (`ops/ops.scala` is generated: the Scala name → cfltk function table) |
| Functional layer | `modules/fltk-effect/src/main/scala/fltk/effect/` |
| Core examples and tests | `examples/upstream/src/main/scala/<origin>/` with the harness in `harness/`; `regress/` (bugs, gotchas), `upstreambugs/` (proof that upstream bugs still exist) |
| fp versions | `examples/fp/src/main/scala/<origin>/`, same names as the core ones |
| Code both example binaries use | `examples/shared/src/main/scala/` (added to both by `build.sbt`'s `sharedExamples`) |
| Long-running tests | `examples/stress`, `examples/soak` |
| Every known bug and quirk | [FINDINGS.md](FINDINGS.md) |
| Catalog of examples, screenshots, memory/CPU | [EXAMPLES.md](EXAMPLES.md), `screenshots/`, `example-resources.tsv` |
| FLTK programs not yet ported | [PENDING-EXAMPLES.md](PENDING-EXAMPLES.md) |
| Core vs fp comparison | [FP-VS-CORE.md](FP-VS-CORE.md) |
| Licenses and provenance | [../NOTICE.md](../NOTICE.md), `examples/upstream/licenses/` |
| The manual (static HTML) | `book/index.html`, built from `manual/` by `tools/gen-book.py` |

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

The last full pass is in the message of commit `6edb57a`: 188/188 core, 149/149 fp, 135 identical
screenshots and 0 different, stress and soak passed. Since then, at `4ab93da` (the autorelease-pool
fix in `App.drain`): smoke 189/189 core and 150/150 fp, `fp --soak` 5 minutes PASS, the core soak
45 s PASS. After the helper cleanup (examples/shared, harness.Kit): smoke 189/189 and 150/150 again,
fp-compare 133 identical, 0 different, 27 skipped. (The "135 identical" recorded at `4e77329` was a
miscount: `rs/threads_windows`, skipped there, has two screenshots.) Not rerun since the
autorelease-pool fix: stress and the core soak's full 5 minutes.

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

1. **Done:** the native-memory leak of windows shown and deleted from tasks
   ([FINDINGS 1.11](FINDINGS.md)): `App.drain` runs each task in an autorelease pool, tested by
   `regress/window_show_delete_in_task`; both soaks check native memory in use.
2. **fltk-effect event streams.** The fp helpers are merged (`harness.Loop` is the one state loop,
   `Mvu` is built on it; `harness.Kit` and `harness.Assets` replace the copies in fltktest's
   `Support` and rs's `PortKit`; rs's `Inbox` became `Emitter`, which gained `send`). Open: observing
   events (`events`, `subscribeEvents`, `subscribeEventsWith`) installs the widget's handle hook for
   good, so the widget can never be claimed afterwards (`subscribeClaimedEvents` refuses). Removing
   the hook when the last observer leaves would lift that; it needs `Hub` to report it.
3. **Done:** focus-independent screenshots (both harnesses clear focus and hover before capturing),
   one owner per handle hook in fltk-effect, streams that end on release, and the fp soak test.
4. **Done:** duplication between core and fp examples: `examples/shared` (screenshots, PNG writing,
   `FlSchemeChoice`, `ResizeArrows`, `ResizeRule`, the terminal port's checks) is compiled into both.
5. **Typed wrappers for core gaps** (FINDINGS §12): settable event data, animated GIF loading,
   `box_dx`/`box_dy` (`Fl::option` and overlay drawing are done). Examples reach some of these through FLTK's
   mangled C++ names, which is not acceptable in the library.
6. **Strings with an embedded NUL** are cut silently. Rejecting them (as fltk-rs does) means one
   checked conversion used by all ~128 call sites.
7. **The manual** (`docs/book`): keep it generated from code where possible; extend recipes. It is
   also served by GitHub Pages from `docs/` (README); after changing `tools/gen-book.py`'s links
   or `book.js`, run `node tools/check-pages.js <owner> <repo>`.
8. **Tutorials and recipes** (plan in [research/recipe-catalog.md](research/recipe-catalog.md)):
   standalone programs in `examples/learn` (one file, or one directory per tutorial step; only
   fltk-core; run with `examples/learn/run.sh`). Their checks are in upstream's `learn` package and
   find the widgets from outside (`harness.Find`), so the programs carry no test code. The manual
   copies whole files (`<!-- snippet: path -->`). Done: 4 recipes, T1 tic-tac-toe. Next: T2
   calculator, T3 7GUIs, then the larger ones; more recipes from the catalog.
9. **Open items from the research notes**: 4.6 (drawing stacks unbalanced when a draw hook throws
   between a raw push and pop), 5.5's remaining case (a menu's own `setCallback`), cfltk's tree
   open/close icon leak (3.15). Ideas for fltk-effect in
   [research/fp-architectures.md](research/fp-architectures.md).
10. **An intermittent failure to look at:** `go/timeout` (a repeating 0.1 s timer) once ended
    abnormally in a full core smoke run (2026-12-19, after the research-round fixes); 86 reruns
    under the same conditions all passed. Cause unknown: watch for it in full runs.
11. **More FLTK programs** (49 pending, all large or FLUID-based), each after a safety read.
12. **Missing cfltk functions** (FINDINGS §9) need cfltk changes or a small C shim.
