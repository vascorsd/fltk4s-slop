# Working on scala-native-fltk

FLTK 1.4.5 GUIs from Scala Native through cfltk 1.5.24's C API, modelled on Rust's fltk-rs 1.5.24.
Layers: `modules/fltk-sys` (generated raw bindings) → `modules/fltk-core` (typed, synchronous,
GUI-thread-confined) → `modules/fltk-effect` (cats-effect + fs2). Built and tested on macOS arm64;
the code must stay portable to Linux. `FLTK_LINK` picks the build: `bundled` (default; cfltk's
prebuilt static libraries from `native/fetch.sh`, macOS or Linux) or `system` (a shared system
`libcfltk`); README, "Three ways to build". `tools/linux/test.sh [bundled|system]` checks Linux in a container.

Read [docs/HANDOFF.md](docs/HANDOFF.md) before changing anything: the purpose, the process, how to
verify and the open work, in priority order. [docs/FINDINGS.md](docs/FINDINGS.md) lists every bug
and quirk known, [docs/JOURNAL.md](docs/JOURNAL.md) how it got here.

## Rules

- **Correctness first.** Every behaviour claim needs a test or a source reference. Don't invent API
  names: grep. Fix bugs found along the way, add a regression test, record them in FINDINGS.
- **Only cfltk's C API, and portable.** Scala → cfltk → FLTK, in the library, the examples and the
  tests: no C/C++ shims, no FLTK C++ symbols or globals bound by name, no OS APIs (Objective-C,
  macOS-only calls). The library must work on macOS and Linux. cfltk isn't ours: what it doesn't
  expose is a gap (FINDINGS §9, §12), not something to work around. Platform integration, if ever
  wanted, goes in an isolated piece users opt into. The one exception, test-only:
  `examples/shared/src/main/scala/harness/NativeMemory.scala` (macOS malloc statistics for the
  leak tests, linked only on macOS; elsewhere those checks skip).
- **Never write absolute machine paths** (`/Users/…`, `/home/…`, `/private/…`, `/var/folders`) into
  files. Check before committing: `git grep -n -I -E "/Users/|/home/|/private/|/var/folders" -- . ":!CLAUDE.md" ":!docs/HANDOFF.md"`
- **Provenance.** Every ported file starts with the upstream file, its URL at the pinned commit, its
  copyright line and license (copy the header of a neighbouring port). What's written here is CC0.
- **Safety.** Examples run unconstrained on a real desktop. Before porting a program, read it whole;
  skip anything that runs processes, uses the network or clipboard, reads argv, or writes files
  outside a temp dir. When in doubt, don't port it.
- **Commits**: when asked, with a message explaining why; end with the `Co-Authored-By` line
  requested in the session. Never push. Don't commit secrets.
- Out of scope unless the user says otherwise: Windows, CI, publishing, filing upstream
  reports. The code must still stay portable (above).

## Commands

```sh
native/fetch.sh                          # once: prebuilt cfltk/FLTK libs + sources (gitignored)
sbt --batch "clean; compile"             # sbt 2: commands separated by ';'
sbt --batch "reload; compile"            # after editing build.sbt (a running sbt server keeps the old one)
examples/upstream/smoke.sh [regex]       # core examples, each self-checking (SKIP_LINK=1 reuses the binary)
examples/fp/smoke.sh [regex]             # fp examples + fltk-effect regression tests
examples/learn/run.sh recipes.Calculator # one standalone recipe/tutorial program (checks: examples/upstream/smoke.sh learn/)
examples/ports/run.sh rs.Editor         # one ported program, standalone (its check: examples/upstream/smoke.sh rs/editor)
examples/fp/fp-compare.sh [regex]        # fp vs core: screenshots must be byte-identical
SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run
sbt soak/run                             # 5 minutes (SOAK_SECONDS to change)
target/out/native0.5/scala-3.10.1/fp/fp --soak   # fp soak, 5 minutes (SOAK_SECONDS)
docs/gen-examples.sh [regex]             # docs/EXAMPLES.md + new screenshots + memory/CPU
python3 -I docs/gen-pending.py           # docs/PENDING-EXAMPLES.md
python3 -I tools/gen-book.py             # the manual; checks links, and that copied code matches its source
python3 -I tools/gen-book.py --sync-snippets   # after editing a program the manual copies
```

GUI tests need a quiet desktop: no one using the mouse or keyboard, screen awake, no other GUI
programs from parallel agents. Focus and hover change what gets drawn.
