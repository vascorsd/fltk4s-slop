> [!WARNING]
> **Fully AI-generated ("slopped"). No human has looked at or edited this code.**
>
> Everything here was produced by AI agents. They mechanically transformed and translated
> existing open-source work into Scala, and iterated on that output until it compiled and the tests
> passed. That work is FLTK, cfltk, fltk-rs and the other bindings whose examples were ported.
>
> **We claim no copyright on any of it.** Rights in the material it was derived from stay with its
> authors, under their licenses. Whatever is original here is dedicated to the public domain under
> [CC0-1.0](LICENSE). See [NOTICE.md](NOTICE.md) for every source, its license and the
> compatibility notes. It was made for learning and as a proof of concept. Expect bugs, and verify
> anything before you rely on it.

# scala-native-fltk

FLTK GUIs from Scala Native, in three layers that mirror Rust's `fltk-sys` / `fltk`, plus a cats-effect + fs2 layer on top.

```
examples/ports (194 ports) + upstream (their checks, 59 tests)   examples/demo  examples/stress  examples/plain  examples/soak
                     \                                      |               |              |
  modules/fltk-effect   cats-effect + fs2: IO, Resource, Streams          (package fltk.effect)
            |
  modules/fltk-core     typed, synchronous, GUI-thread-confined, like Rust's `fltk`  (package fltk)
            |
  modules/fltk-sys      raw C bindings, generated from the cfltk headers  (package fltk.sys)
            |
  native/lib/...        prebuilt cfltk + FLTK 1.4 static libraries (macOS, Linux)
```

Each layer depends only on the one below it, and sbt enforces this.

| Layer | Like | You get |
|---|---|---|
| `fltk-sys` | Rust `fltk-sys` | About 10.4k `@extern` functions, 1:1 with C. Unsafe: raw pointers, manual memory, any thread. Checked against Rust's `fltk-sys`: identical signatures. |
| `fltk-core` | Rust `fltk` | One class per FLTK widget (77) and image type (15), plus family traits like Rust's `XxxExt` (`GroupExt`, `WindowExt`, `MenuExt`, `BrowserExt`, `TableExt`, `DisplayExt`...). Also menus, text buffers, trees, dialogs, drawing, surfaces, preferences and channels. It checks the thread and use-after-delete, and it owns the event loop (`App`). |
| `fltk-effect` | | Every operation is an `IO`, widgets (any core widget) are `Resource`s, callbacks and events are fs2 `Stream`s, dialogs are cancelable, and the app runs as an `IOApp` (`FltkApp`). |
| `fltk-effect-testkit` (for tests) | | For tests of fltk-effect UIs: `Check`, offscreen `Pixels`, and `User` (typing, picking menu items, answering dialogs through the widgets' API); cats-effect's `TestControl` for timers. |

## Run

Built and tested on macOS (arm64). The build also targets Linux (x86_64, aarch64): see [Three ways to build](#three-ways-to-build-macos-linux-linux-with-a-system-cfltk).

```sh
native/fetch.sh   # once: prebuilt cfltk/FLTK libs for this machine + fltk-sys sources (pinned, sha256-checked)

sbt demo/run      # Elm-style app: streams -> Msg -> pure update -> view
sbt plain/run     # the same kind of app with callbacks + mutable state
SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run   # threading/GC torture test (~15s)

examples/learn/run.sh tictactoe.step7.TicTacToe   # a recipe or tutorial step: a standalone program

sbt "fp/run --list"                 # fp-style (IO/Resource/fs2) versions of the ported examples (all but cfltk/)
examples/fp/smoke.sh                # ...each checking itself, plus fltk-effect regression tests
examples/fp/fp-compare.sh           # fp and core versions must draw identical screenshots

sbt "upstream/run --list"           # the ported examples
sbt "upstream/run rs/editor"        # run one
examples/ports/run.sh rs.Editor     # ...or run its standalone program
examples/upstream/smoke.sh          # run all of them briefly, each checking itself (CI-style)
examples/upstream/smoke.sh 'rs/'    # ...or a subset (regex)
```

Versions: Scala 3.10.1, Scala Native 0.5.13, sbt 2.1.3, JDK 25, cats-effect 3.7.1, fs2 3.16.0, FLTK 1.4 via cfltk/fltk-sys 1.5.24.

## Three ways to build: macOS, Linux, Linux with a system cfltk

`FLTK_LINK` picks how cfltk and FLTK get into a program (`build.sbt`, `fltkLinking`):

| | `FLTK_LINK` | cfltk and FLTK | The program needs where it runs |
|---|---|---|---|
| macOS | `bundled` (default) | cfltk's prebuilt static libraries (`native/fetch.sh`), linked in | macOS only |
| Linux, self-contained | `bundled` (default) | the same, Linux build (x86_64 or aarch64, glibc) | the desktop's libraries: libc, X11, cairo, pango, fontconfig, glib |
| Linux, system cfltk | `system` | a shared `libcfltk` installed on the system (a distribution package built against the system's FLTK) | that package and its FLTK |

**macOS.** `native/fetch.sh`, then build as usual.

**Linux, self-contained.** `native/fetch.sh` downloads `lib_<arch>-unknown-linux-gnu` from the cfltk
1.5.24 release. cfltk, FLTK and the C++ runtime are linked into the binary. FLTK there is built for
X11, drawing with cairo and pango (no Wayland: on a Wayland desktop programs run through XWayland).
The system libraries stay shared, as for any Linux GUI program: X11, cairo and pango aren't made to
be linked statically. Building needs clang (for Scala Native) and their development packages:

```sh
# Debian, Ubuntu
sudo apt install clang g++ libx11-dev libxcursor-dev libxinerama-dev libxfixes-dev \
  libfontconfig-dev libpango1.0-dev libcairo2-dev
# Fedora
sudo dnf install clang libstdc++-devel libstdc++-static libX11-devel libXcursor-devel libXinerama-devel \
  libXfixes-devel fontconfig-devel pango-devel cairo-devel
```

The list comes from the symbols the libraries use (X11, Xcursor, Xinerama, Xfixes, fontconfig,
cairo, pango, pangocairo, gobject, dl, pthread).

**Linux, system cfltk.** `FLTK_LINK=system sbt ...` links `-lcfltk` and nothing else: the shared
library brings its FLTK. It is found with `pkg-config cfltk` (cfltk's CMake build installs
`cfltk.pc`), or in `CFLTK_LIB_DIR`. No `native/fetch.sh` needed. It must be cfltk 1.5.24, whose C
API `fltk-sys` is generated from. Built from cfltk's sources against the system FLTK (Arch Linux:
`extra/fltk`, FLTK 1.4.5):

```sh
# cfltk links FLTK's static CMake targets; a shared libcfltk needs the shared ones
sed -i -e 's/set(CFLTK_LIBS fltk::fltk)/set(CFLTK_LIBS fltk::fltk-shared)/' \
       -e 's/list(APPEND CFLTK_LIBS fltk::images)/list(APPEND CFLTK_LIBS fltk::images-shared)/' \
       cfltk-1.5.24/CMakeLists.txt
cmake -S cfltk-1.5.24 -B build -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX=/usr \
  -DCFLTK_BUILD_SHARED=ON -DUSE_SYSTEM_FLTK=ON \
  -DCFLTK_SYSTEM_JPEG=ON -DCFLTK_SYSTEM_PNG=ON -DCFLTK_SYSTEM_ZLIB=ON
cmake --build build && cmake --install build
```

(`CFLTK_SYSTEM_*`: the system FLTK uses the system's image libraries, not FLTK's bundled copies.)
Building a program then needs, on Arch: `pacman -S fltk clang which pkgconf jdk-openjdk` (Scala
Native looks clang up with `which`), and sbt.
A system FLTK may use Wayland as well as X11; nothing in this library depends on which.

**Testing on Linux.** `tools/linux/test.sh [bundled|system] [regex]` builds this repo in a
container (podman or docker) from a copy of the working tree, prints what the binary links to, and
runs examples under Xvfb: `bundled` on Ubuntu, `system` on Arch Linux with cfltk built as above.
`SUITES="core fp stress"` picks what runs (default `core`): the core smoke, the fp smoke, the stress test.

## A taste of fltk-core

It reads like fltk-rs:

```scala
import fltk.*

@main def hello(): Unit =
  val win   = Window(400, 300, "Hello")        // a new window is the current group...
  val frame = Frame(0, 0, 400, 200, "")
  val but   = Button(160, 210, 80, 40, "Click me!")
  win.end()                                     // ...until end(), as in FLTK/fltk-rs
  win.show()
  but.setCallback(_ => frame.label = "Hello World!")   // `_` is the Button, precisely typed
  App.run()
```

- **Enums** are opaque `Int`s with named constants, e.g. `Color.Red`, `Event.Push`, `Align.Left | Align.Inside` and `Shortcut.Ctrl | 's'`. FLTK may return values without a name (cfltk's event 28, custom events), and those pass through unchanged.
- **Hooks:** `w.handle((w, ev) => ...)`, `w.draw(w => Draw.rectf(...))` and `w.resizeCallback(...)`.
- **Diagnostics:** `Widget.liveCount` and `App.pendingTimeouts`.
- **Name clash:** `import fltk.*` shadows Scala's `sys`. Write `scala.sys.exit`.

## The examples (`examples/ports`, checked by `examples/upstream`)

Every example is a faithful port, a standalone program in `examples/ports/src/main/scala/<origin>/` that uses only `fltk-core`: copy one and adapt it. Its check, `examples/upstream/src/main/scala/<origin>/<Name>Check.scala`, runs the program and drives its UI from outside in `selfTest()` (clicks, typing, menu picks), checking the result. Some also have a `finalCheck()`, for asynchronous work. `smoke.sh` runs each example in its own process. The run fails if anything throws, including inside FLTK callbacks.

| Package | From | Count |
|---|---|---|
| `rs/` | fltk-rs: **all 49** `fltk/examples`, plus `fltk-sys/examples/sys_simple.rs` | 50 |
| `cfltk/` | cfltk's own C examples (hello, counter, deleter, handler, handler2, cthreads, img), ported at the `fltk.sys` level | 7 |
| `go/`, `sevenguis/` | go-fltk examples and its 7GUIs (counter, temperature, flight booker, timer, CRUD) | 14 |
| `fltkhs/`, `zfltk/`, `moonfltk/`, `c3cfltk/` | Haskell, Zig, Lua and C3 bindings' examples | 16 |
| `fltktest/` | FLTK's own `test/` programs (C++ or FLUID), ported directly | 81 |
| `fltkexamples/` | FLTK's own `examples/` programs (C++ or FLUID), ported directly | 26 |
| `regress/` | Regression tests for bugs other bindings hit, bugs found here, and the gotchas in FINDINGS §13 | 53 |
| `learn/` | Checks for the standalone recipes and tutorial steps in `examples/learn` (they drive each program from outside) | 68 |
| `upstreambugs/` | Upstream bugs from [docs/FINDINGS.md](docs/FINDINGS.md) shown to be still present, through the raw C API. Each fails once upstream fixes its bug | 9 |

Not ported: 7GUIs circle drawer and cells; examples from projects without a license file (FLTK.jl, fltk4lua); the larger FLTK `test/` and `examples/` programs, those needing OpenGL, most built with FLUID, and those already covered by another port ([status](docs/PENDING-EXAMPLES.md)). Each example's origin, license, screenshot, memory and CPU use: [docs/EXAMPLES.md](docs/EXAMPLES.md), generated by `docs/gen-examples.sh`. Screenshots are baselines: only new examples get one, unless `REGEN_SHOTS=1` is set.

## Long-running test (`examples/soak`)

`sbt soak/run` runs for 5 minutes (`SOAK_SECONDS` changes that). It builds and deletes about 190 windows a
second, each full of widgets that use every kind of registration the binding keeps, while worker threads post
GUI work and channel messages nonstop. It fails if any registry in `fltk.Diagnostics.counts` doesn't return to
its warm-up baseline, if resident memory or native memory in use (malloc) keeps growing after warm-up, if posted work goes missing, or if
anything throws.

## Regenerating the generated code

```sh
scala-cli run tools/bindgen -- native/fltk-sys-1.5.24/cfltk/include \
  modules/fltk-sys/src/main/scala/fltk/sys modules/fltk-core/src/main/scala/fltk
```

- **`fltk-sys`:** `clang -E` expands cfltk's macros into C prototypes, and each one becomes an `@extern` method. Functions that can block are marked `@blocking`: event loops, modal dialogs, menu popups, drag and drop, and `Fl_lock` (see below).
- **`fltk-core/ops`:** one object per cfltk type, implementing the family traits parsed from cfltk's `X_DECLARE` macros. Every call goes to the type's own symbol.
- **`widgets.scala`, `images.scala`:** one class per type, with the families mixed in. Hand-written `trait <Class>Methods` / `<Class>Statics` traits in core are mixed in automatically.
- **`enums.scala`:** every `cfl_enums.h` enum. Values are checked against FLTK 1.4's `Enumerations.H` and `fl_draw.H`, compiled with clang. The check found and fixed these upstream errors (the first two are also in Rust's crate):
  - Box types stop at FLTK 1.3. In 1.4, 56 is `_FL_OXY_UP_BOX` and `FL_FREE_BOXTYPE` is 68, not 56.
  - `Shortcut.Buttons` is `0x1f000000` in 1.4, not `0x7f000000`.
  - Line cap and join styles are hex in FLTK (`FL_CAP_ROUND = 0x200`), decimal in cfltk (200), so cfltk's ask for another style (FINDINGS 4.7).
  - Name fixes: the `EngraveBox` typo, and `GtkRoundUp/DownBox`.
- **No OpenGL:** the prebuilt libs have no GL, so `GlWindow`/`GlutWindow` (343 functions) are left out.

## GUI rules this code takes care of

1. **One GUI thread.** FLTK isn't thread-safe, and macOS only allows UI work on the main thread. Other threads use `App.execute` (or `App.awakeCallback`), `Channel`, or `gui.exec` in the effect layer. Calling from the wrong thread throws `NotOnGuiThreadException`.
2. **The GC must never wait for a thread that's blocked in C.** Scala Native stops every thread to collect garbage, and a thread waiting inside C can't stop. These functions are therefore `@blocking`:
   - Event loops and dialogs (`Fl_wait` and similar), menu popups, and calls that can start a nested loop: sending an event by hand (`*_handle_event`, `Fl_handle`) and loading a text file (FLTK may show an alert).
   - `Fl_lock`: a worker waiting for FLTK's lock while the GUI thread allocates would deadlock otherwise. Nearly every cfltk function takes that lock internally (1376 `LOCK` sites). From the raw layer, take `Fl_lock()` explicitly around FLTK calls on other threads.
3. **Lock once.** `App.init` calls `Fl::lock()` once. Never leave an extra, unbalanced `Fl_lock()` on the GUI thread: the lock is recursive and `Fl::wait` releases it only once, so worker threads would wait forever. Balanced lock/unlock pairs are fine.
4. **C never holds Scala objects.**
   - Widgets are looked up by their C++ pointer; every callback receives it.
   - Timers, menu items, browser lines, awake callbacks and symbols use integer ids. Unknown ids do nothing.
   - Registrations are freed from the C++ deletion path, so widgets deleted by their parent don't leak closures (`regress/widget_lifecycle`).
5. **Ownership as in Rust.** FLTK owns widgets.
   - A deletion callback (own widgets) or an `Fl_Widget_Tracker` (widgets FLTK made) marks handles dead, and using a dead handle throws.
   - `delete()` inside a callback is deferred (`Fl::delete_widget`).
   - Images are `AutoCloseable`, and `set_image` copies them.
   - A `TextBuffer` can't be closed while a display uses it.
6. **Widgets FLTK created itself** (scrollbars, dialog windows, `Input_Choice` parts) are wrapped as their real C++ class, found via `dynamic_cast`. Hooks are refused on them: cfltk's `handle`/`draw`/deletion hooks cast to its own subclass without checking.
7. **Exceptions never cross C frames.** Every trampoline catches them and reports to `App.onError`; the smoke test fails on them.
8. **Nested event loops** (modal dialogs, popups): queued GUI work keeps running inside them (`examples/stress` phase 3), and the effect layer snapshots event data when a callback starts.

## Documentation

**The manual: open [docs/book/index.html](docs/book/index.html) in a browser** (works from `file://`, no server or network).
It has a tutorial, concepts, gotchas, recipes, and an API reference generated from the sources that maps every
fltk-core method to its fltk-sys binding, cfltk C function and FLTK C++ call. Sources: `docs/manual/*.md`;
regenerate with `python3 -I tools/gen-book.py` (it checks every link).

Online, the same files through GitHub Pages: <https://vascorsd.github.io/fltk4s-slop/>. Pages publishes the
`docs/` folder of `main` (Settings → Pages → Deploy from a branch → `main`, `/docs`), so it updates on every
push. There, links to sources outside `docs/` open the file on github.com. `node tools/check-pages.js
vascorsd fltk4s-slop` checks every link as Pages serves it.

| File | What it holds |
|---|---|
| [docs/HANDOFF.md](docs/HANDOFF.md) | How to continue: purpose, process, how to verify, open work in priority order |
| [docs/EXAMPLES.md](docs/EXAMPLES.md) | Every example and regression test: origin, pinned upstream link, copyright, license, references, screenshot |
| [docs/FP-VS-CORE.md](docs/FP-VS-CORE.md) | 139 examples in core style and in fp style side by side, how they are compared, and the fixes and additions to `fltk-effect` |
| [docs/FINDINGS.md](docs/FINDINGS.md) | FLTK/cfltk/fltk-rs bugs and quirks with source links, effects and workarounds. Useful for any FLTK binding |
| [docs/JOURNAL.md](docs/JOURNAL.md) | Why and how this was built, the decisions and their reasons, how to verify it, open ends |
| [docs/upstream-reports.md](docs/upstream-reports.md) | Draft bug reports for cfltk, fltk-rs and FLTK (not filed) |
| [docs/research/](docs/research/README.md) | Research notes: FLTK's docs, the cfltk/fltk-rs ecosystem, 14 other bindings, GC and C++ memory, FP GUI architectures, the recipe catalog |
| [NOTICE.md](NOTICE.md) | Third-party material, licenses, compatibility analysis, attribution statements |

## FLTK / cfltk quirks found on the way

About 70 bugs and surprising behaviours (plus 25 in this repo's own code, §11) are written up in [docs/FINDINGS.md](docs/FINDINGS.md), with links to the exact
source lines, their effects, how this code deals with them, and which other bindings hit them. The ones that
matter most to any binding:
- cfltk takes FLTK's lock in nearly every call, so `Fl_lock` must not block the GC (`@blocking`). Keep locks balanced.
- Constructors and several setters keep the caller's string or array pointer.
- cfltk's hooks on widgets FLTK created itself corrupt memory.
- Enum conversions must be total: cfltk sends event 28.
- `remove_timeout(cb, NULL)` removes every timeout with that callback.
- A handful of cfltk functions do the wrong thing silently (`set_mode`, `Fl_Tree_close`, `pop_current`, …).

## History

Every experiment that worked is a commit, and tags mark the milestones:

| Tag | Experiment |
|---|---|
| `exp/01-first-window` | scala-cli, hand-written `@extern` bindings, one window with a button |
| `exp/02-cats-effect-prototype` | scala-cli, cats-effect wrapper: main-thread event loop as an `ExecutionContext`, GC stress test |
| `exp/03-layered-fp` | sbt modules: generated `fltk-sys`, `fltk-core`, `fltk-effect` (fs2 streams, Elm-style demo) |

To run an old one: `git switch --detach exp/01-first-window`, then `scala-cli run src` (scala-cli tags) or `sbt demo/run`.

Later work, after `exp/03`:
- `fltk-core` was redesigned over generated per-type ops.
- About 4 parallel AI agents filled in the API areas and ported the examples. Their branches were merged.
- Other FLTK bindings were surveyed for bugs worth guarding against: zfltk, PasFLTK, fltkhs, go-fltk, pyFltk, fltk4lua, MoonFLTK, FLTK.jl, Lightfast and others.
