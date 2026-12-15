> [!WARNING]
> **This is all fully AI-slopped. The code has not been looked at or edited at all by a human.
> No idea about copyright under these circumstances. Made for learning and as a proof of concept.**

# scala-native-fltk

FLTK GUIs from Scala Native, in three layers (mirroring Rust's `fltk-sys` / `fltk`), plus a cats-effect + fs2 layer on top.

```
examples/demo    examples/stress        examples/plain
      \             /                         |
  modules/fltk-effect   cats-effect + fs2: IO, Resource, Streams    (package fltk.effect)
            |
  modules/fltk-core     idiomatic, synchronous, GUI-thread-confined  (package fltk)
            |
  modules/fltk-sys      raw C bindings, generated from cfltk headers (package fltk.sys)
            |
  native/lib/...        prebuilt cfltk + FLTK static libraries (macOS arm64)
```

Each layer only depends on the one below, and sbt enforces it: `fltk-core` can't see cats-effect, `fltk-sys` can't see anything.

| Layer | Like | You get |
|---|---|---|
| `fltk-sys` | Rust `fltk-sys` | 10k `@extern` functions, 1:1 with C. Unsafe: raw pointers, manual memory, any thread. |
| `fltk-core` | Rust `fltk` | `Window`, `Button`, … with properties and callbacks. Checks thread and use-after-delete; owns the event loop (`App`). |
| `fltk-effect` | — | Every operation is an `IO`, widgets are `Resource`s, events are fs2 `Stream`s, runs as an `IOApp` (`FltkApp`). |

## Run

```sh
native/fetch.sh   # once: prebuilt cfltk/FLTK libs + fltk-sys sources (pinned, sha256-checked)
sbt demo/run      # Elm-style app: streams -> Msg -> pure update -> view
sbt plain/run     # the same kind of app with callbacks + mutable state
SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run   # threading/GC torture test (~15s)
```

Versions: Scala 3.10.1, Scala Native 0.5.13, sbt 2.1.3, JDK 25, cats-effect 3.7.1, fs2 3.16.0.

## Regenerating `fltk-sys`

```sh
scala-cli run tools/bindgen -- native/fltk-sys-1.5.24/cfltk/include modules/fltk-sys/src/main/scala/fltk/sys
```

`clang -E` expands cfltk's macros (`WIDGET_DECLARE(Fl_Box)`, …) into plain C prototypes, which become `@extern` methods, one object per header. Functions that run an event loop (`Fl_run`, `Fl_wait`, modal dialogs, …) are marked `@blocking` (see below).

## GUI rules this code takes care of

1. **One GUI thread.** FLTK isn't thread-safe, and macOS only allows UI work on the main thread. `FltkApp` turns the main thread into the GUI thread, which runs FLTK's event loop. Everything else gets there with `App.execute` / `gui.exec` (`IO.evalOn`). `fltk-core` throws `NotOnGuiThreadException` if you get this wrong.
2. **Callbacks must return fast.** They run on the GUI thread between events, and the UI is frozen while they run. The effect layer's callbacks only push the event into a cats-effect queue (`Queue.unsafeUnbounded`, `unsafeOffer`); your stream handles it on the normal cats-effect threads.
3. **The GC must not wait for a sleeping GUI thread.** Scala Native stops all threads to collect garbage, and a thread sleeping inside C can't stop. `Fl_wait` & co. are `@blocking`: without that, the app freezes as soon as the GUI is idle while other threads allocate (`examples/stress` phase 1 proves it).
4. **C never holds Scala objects.** FLTK's `void* user_data` is an integer id into a table of live widgets.
5. **Ownership.** A widget added to a window is deleted with it. Effect-layer children are `Resource`s created from their parent, so they're always released first. Deleting inside a callback is deferred via `Fl::delete_widget`.
6. **Nested event loops.** Modal dialogs run their own loop. Queued GUI work keeps running inside them (FLTK "check" callback), so the rest of the app doesn't freeze (`examples/stress` phase 3).

## History

Every experiment that worked is a commit; tags mark the milestones:

| Tag | Experiment |
|---|---|
| `exp/01-first-window` | scala-cli, hand-written `@extern` bindings, one window with a button |
| `exp/02-cats-effect-prototype` | scala-cli, cats-effect wrapper: main-thread event loop as an `ExecutionContext`, GC stress test |
| `exp/03-layered-fp` | sbt modules: generated `fltk-sys`, `fltk-core`, `fltk-effect` (fs2 streams, Elm-style demo) |

To run an old one: `git switch --detach exp/01-first-window`, then `scala-cli run src` (scala-cli tags) or `sbt demo/run`.

## FLTK quirks found on the way
- `Fl::wait()` returns immediately while no window is shown, so a loop around it spins at 100% CPU. `App` uses `Fl::wait(1e20)`.
- `Fl_Window` hides (doesn't override) `copy_label`. That's why every widget type uses its own C functions (`Fl_Window_set_label`, not the `Fl_Widget_` one), as fltk-rs does.
- Widget constructors don't copy the label string: `fltk-core` passes null and sets the label afterwards, which copies it.
