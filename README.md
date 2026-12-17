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
examples/upstream (87 ports + 27 regression tests)   examples/demo  examples/stress  examples/plain
                     \                                      |               |              |
  modules/fltk-effect   cats-effect + fs2: IO, Resource, Streams          (package fltk.effect)
            |
  modules/fltk-core     typed, synchronous, GUI-thread-confined, like Rust's `fltk`  (package fltk)
            |
  modules/fltk-sys      raw C bindings, generated from the cfltk headers  (package fltk.sys)
            |
  native/lib/...        prebuilt cfltk + FLTK 1.4 static libraries (macOS arm64)
```

Each layer depends only on the one below it, and sbt enforces this.

| Layer | Like | You get |
|---|---|---|
| `fltk-sys` | Rust `fltk-sys` | About 10.4k `@extern` functions, 1:1 with C. Unsafe: raw pointers, manual memory, any thread. Checked against Rust's `fltk-sys`: identical signatures. |
| `fltk-core` | Rust `fltk` | One class per FLTK widget (77) and image type (15), plus family traits like Rust's `XxxExt` (`GroupExt`, `WindowExt`, `MenuExt`, `BrowserExt`, `TableExt`, `DisplayExt`...). Also menus, text buffers, trees, dialogs, drawing, surfaces, preferences and channels. It checks the thread and use-after-delete, and it owns the event loop (`App`). |
| `fltk-effect` | | Every operation is an `IO`, widgets (any core widget) are `Resource`s, callbacks and events are fs2 `Stream`s, dialogs are cancelable, and the app runs as an `IOApp` (`FltkApp`). |

## Run

```sh
native/fetch.sh   # once: prebuilt cfltk/FLTK libs + fltk-sys sources (pinned, sha256-checked)

sbt demo/run      # Elm-style app: streams -> Msg -> pure update -> view
sbt plain/run     # the same kind of app with callbacks + mutable state
SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run   # threading/GC torture test (~15s)

sbt "fp/run --list"                 # fp-style (IO/Resource/fs2) versions of some of them
examples/fp/smoke.sh                # ...each checking itself, plus fltk-effect regression tests

sbt "upstream/run --list"           # the ported examples
sbt "upstream/run rs/editor"        # run one
examples/upstream/smoke.sh          # run all of them briefly, each checking itself (CI-style)
examples/upstream/smoke.sh 'rs/'    # ...or a subset (regex)
```

Versions: Scala 3.10.1, Scala Native 0.5.13, sbt 2.1.3, JDK 25, cats-effect 3.7.1, fs2 3.16.0, FLTK 1.4 via cfltk/fltk-sys 1.5.24.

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

## The examples (`examples/upstream`)

Every example is a faithful port with a `selfTest()` that drives the UI (clicks, typing, menu picks) and checks the result. Some also have a `finalCheck()`, for asynchronous work. `smoke.sh` runs each example in its own process. The run fails if anything throws, including inside FLTK callbacks.

| Package | From | Count |
|---|---|---|
| `rs/` | fltk-rs: **all 49** `fltk/examples`, plus `fltk-sys/examples/sys_simple.rs` | 50 |
| `cfltk/` | cfltk's own C examples (hello, counter, deleter, handler, handler2, cthreads, img), ported at the `fltk.sys` level | 7 |
| `go/`, `sevenguis/` | go-fltk examples and its 7GUIs (counter, temperature, flight booker, timer, CRUD) | 14 |
| `fltkhs/`, `zfltk/`, `moonfltk/`, `c3cfltk/` | Haskell, Zig, Lua and C3 bindings' examples | 16 |
| `regress/` | Regression tests for bugs other bindings hit (see below) | 27 |

Not ported: 7GUIs circle drawer and cells; examples from projects without a license file (FLTK.jl, fltk4lua); FLTK's own C++ `test/` programs, which some ports above already derive from. Licenses: `examples/upstream/licenses/`.

## Regenerating the generated code

```sh
scala-cli run tools/bindgen -- native/fltk-sys-1.5.24/cfltk/include \
  modules/fltk-sys/src/main/scala/fltk/sys modules/fltk-core/src/main/scala/fltk
```

- **`fltk-sys`:** `clang -E` expands cfltk's macros into C prototypes, and each one becomes an `@extern` method. Functions that can block are marked `@blocking`: event loops, modal dialogs, menu popups, drag and drop, and `Fl_lock` (see below).
- **`fltk-core/ops`:** one object per cfltk type, implementing the family traits parsed from cfltk's `X_DECLARE` macros. Every call goes to the type's own symbol.
- **`widgets.scala`, `images.scala`:** one class per type, with the families mixed in. Hand-written `trait <Class>Methods` / `<Class>Statics` traits in core are mixed in automatically.
- **`enums.scala`:** every `cfl_enums.h` enum. Values are checked against FLTK 1.4's `Enumerations.H`, compiled with clang. The check found and fixed these upstream errors, which are also in Rust's crate:
  - Box types stop at FLTK 1.3. In 1.4, 56 is `_FL_OXY_UP_BOX` and `FL_FREE_BOXTYPE` is 68, not 56.
  - `Shortcut.Buttons` is `0x1f000000` in 1.4, not `0x7f000000`.
  - Name fixes: the `EngraveBox` typo, and `GtkRoundUp/DownBox`.
- **No OpenGL:** the prebuilt libs have no GL, so `GlWindow`/`GlutWindow` (343 functions) are left out.

## GUI rules this code takes care of

1. **One GUI thread.** FLTK isn't thread-safe, and macOS only allows UI work on the main thread. Other threads use `App.execute`, `App.awake`, `Channel`, or `gui.exec` in the effect layer. Calling from the wrong thread throws `NotOnGuiThreadException`.
2. **The GC must never wait for a thread that's blocked in C.** Scala Native stops every thread to collect garbage, and a thread waiting inside C can't stop. These functions are therefore `@blocking`:
   - Event loops and dialogs (`Fl_wait` and similar).
   - `Fl_lock`: a worker waiting for FLTK's lock while the GUI thread allocates would deadlock otherwise. Nearly every cfltk function takes that lock internally (1376 `LOCK` sites). From the raw layer, take `Fl_lock()` explicitly around FLTK calls on other threads.
3. **Lock once.** `App.init` calls `Fl::lock()` once. Never call `Fl_lock()` again on the GUI thread: the lock is recursive and `Fl::wait` releases it only once, so worker threads would wait forever.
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

| File | What it holds |
|---|---|
| [docs/EXAMPLES.md](docs/EXAMPLES.md) | Every example and regression test: origin, pinned upstream link, copyright, license, references, screenshot |
| [docs/FP-VS-CORE.md](docs/FP-VS-CORE.md) | Seven examples in core style and in fp style side by side, and the fixes to `fltk-effect` |
| [docs/FINDINGS.md](docs/FINDINGS.md) | FLTK/cfltk/fltk-rs bugs and quirks with source links, effects and workarounds. Useful for any FLTK binding |
| [docs/JOURNAL.md](docs/JOURNAL.md) | Why and how this was built, the decisions and their reasons, how to verify it, open ends |
| [docs/upstream-reports.md](docs/upstream-reports.md) | Draft bug reports for cfltk, fltk-rs and FLTK (not filed) |
| [docs/research/other-bindings.md](docs/research/other-bindings.md) | Survey of 15 other FLTK bindings: their bugs, workarounds and testing ideas |
| [NOTICE.md](NOTICE.md) | Third-party material, licenses, compatibility analysis, attribution statements |

## FLTK / cfltk quirks found on the way

The summary is below. The full list, with links to source lines, is in [docs/FINDINGS.md](docs/FINDINGS.md).

All were verified against the FLTK 1.4 / cfltk 1.5.24 sources; most have a regression example.

**Strings and pointers**
- Widget constructors and `Fl_Menu_Item_set_label` keep the caller's string, and FLTK frees menu labels on remove. We pass copies.
- Browser `column_widths` and FileBrowser `filter` keep the caller's pointer. fltk-rs leaks there.
- Text functions return `malloc`'d strings that must be freed (`Fl_Text_Buffer_text`, `selection_text`, `line_text`, the terminal `text` functions). Rust leaks the SimpleTerminal one.
- `Fl_choice*` calls `strlen` on button labels: NULL crashes, `""` hides the button.

**Crashes and undefined behaviour in cfltk**
- `Fl_draw5` (text in a box) always dereferences its image argument: passing NULL crashes.
- Browser `hide`/`show(line)` crash on line 0 or `size+1`.
- Tree icon setters crash on NULL and leak the previous copy. `Fl_Tree_Item_label` returns `new[]` memory and crashes on a null label.
- `Fl_JPEG_Image_from` takes no length and reads past the buffer, so we load from a temp file.
- Adding items to an array from `Fl_Menu_Item_new` overflows it. We don't expose that.
- Window `set_icon` casts any image to `Fl_RGB_Image*`, so we convert first. The `icon()` getter returns platform data, not an image.

**Calls that silently do the wrong thing**
- cfltk's `Fl_Menu_X_set_mode` calls the getter, so it does nothing.
- `Fl_Tree_close` always runs the callback.
- `Fl_capture_window_part` returns the wrong pointer and leaks.
- `fl_read_image` leaves alpha at 0 on macOS image surfaces.
- Tiled and XBM images report `fail()` because their depth is 0, so Rust's `XbmImage::load` always fails.

**Leaks**
- `set_highlight_data` allocates a new style table on every call and never frees it.
- Re-adding an existing menu path replaces the callback data in place, so the old callback leaks unless swept.
- Rust's `remove_modify_callback` can never remove anything.

**Event-loop and thread behaviour**
- cfltk sends a synthetic event 28 to top-level windows on resize, which is why enums must be lossless.
- `fl_show_colormap` keeps looping after its window is hidden.
- `Fl::remove_timeout(cb, NULL)` removes every timeout with that callback, so each of our timers has its own id.

**Smaller things**
- `Fl::wait()` returns immediately while no window is shown, so a loop around it spins. `App` uses `Fl::wait(1e20)`.
- `Fl_Window` hides `copy_label` instead of overriding it, so every widget type uses its own C functions, as fltk-rs does.
- `Preferences`: `fromPath` writes `dir/app.prefs` with no vendor folder, and there's no flush. Only closing the root writes the file.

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
