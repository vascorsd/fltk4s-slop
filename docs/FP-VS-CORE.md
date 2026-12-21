# The same examples in core style and in fp style

`examples/upstream` has core-style ports: synchronous `fltk` code with callbacks and mutable state,
driven by `App.run()`. `examples/fp` has fp-style versions of 139 of them, every port except the 7
`cfltk/` ones, which are written against the raw C API on purpose. They use cats-effect `IO`,
`Resource` and fs2 `Stream`s over `fltk-effect`. Each pair has the same UI, the same behaviour and
the same self-checks, so the two styles can be compared directly.

`examples/fp/fp-compare.sh` checks that they look the same. It runs the fp versions and then the core
versions in the same session, saves FLTK's rendering of every window, and compares each pair byte
for byte. Examples whose picture depends on time (clocks, animations, random seeds) are listed with
the reason in `examples/fp/compare-skip.txt`. Comparing against `docs/screenshots/` instead would
give false differences, because whether a text cursor or focus box is drawn depends on which window
is active, and that changes between sessions and when other programs take focus.

```sh
sbt "fp/run --list"              # the fp versions (same names as in upstream --list)
sbt "fp/run sevenguis/timer"     # run one
examples/fp/smoke.sh             # all of them, each checking itself, plus the effect-layer regressions
examples/fp/fp-compare.sh         # fp and core versions side by side: screenshots must be identical
```

Like the rest of the repo, this was written by AI agents and no human has reviewed it.

## How the fp examples are built

- **One `Resource` per UI.** `ui(gui): Resource[IO, Ui]` creates the window and its widgets as nested
  resources (`win.child(...)`, `gui.window(...)`). It subscribes to the callbacks it needs, then
  starts the logic in the background. Releasing the resource stops the logic and deletes the
  windows. The smoke test checks that `Widget.liveCount` is back to 0 afterwards.
- **Model / update / view** where it fits (counters, flight booker, timer, CRUD). It is a small loop
  in the library, `fltk.effect.Mvu`
  ([`Mvu.scala`](../modules/fltk-effect/src/main/scala/fltk/effect/Mvu.scala)): messages, then a pure
  `update`, then `view(previous, next)`. The harness's `Mvu` adds only the smoke run's error record. Each message is drawn before the next one is handled.
  Temperature and HelloButton are plain stream pipelines.
- **Snapshots.** `widget.callbacks(f)` / `subscribeCallbacks(f)` run `f` on the GUI thread when the
  callback starts, so `f` reads widget state at the same moment a core callback would
  (`slider.callbacks(_.value)`, or the CRUD "Update" button reading the selection and both fields).
- **Self-tests** drive the UI the same way the core ones do: set a value, `doCallback()`, check the
  result. The difference is that the result arrives asynchronously, so every step waits for it
  (`mvu.after(action)` waits until that action's message is on screen, and `Check.eventually`
  retries). Core self-tests are synchronous: when `doCallback()` returns, everything is done.

## The pairs

Line counts are whole files, with the provenance header in brackets (5 lines in core files, 7 in
fp files, which add a line naming their core twin).

### 7GUIs Counter: `sevenguis/counter`

[core](../examples/ports/src/main/scala/sevenguis/Counter.scala) 40 (35) ·
[fp](../examples/fp/src/main/scala/sevenguis/Counter.scala) 52 (45)

The fp version is `Mvu(0, clicks)(_ + 1)(show)`. Most of its extra lines are layout as resources and
the asynchronous test. With logic this small, the core version is easier to read. No behaviour
differences.

### 7GUIs Temperature Converter: `sevenguis/temperature`

[core](../examples/ports/src/main/scala/sevenguis/Temperature.scala) 65 (60) ·
[fp](../examples/fp/src/main/scala/sevenguis/Temperature.scala) 95 (88)

- **fp:** two streams, `cEdits → convert → fInput.setValue` and the reverse. As in core, a value set
  from code doesn't fire the other field's callback, so there's no feedback loop.
- **Harder in fp:** the negative check ("invalid input leaves the other field alone") needs to know
  that the edit was handled. Nothing visible changes, so the fp version counts handled edits in a
  `SignallingRef` that exists only for the test.
- **Behaviour difference:** the conversion is written to the other field asynchronously. If the user
  edits field A and then, within the same few milliseconds, starts typing in field B, the
  conversion from A can overwrite B. The synchronous core version can't do this. It doesn't happen
  at human speed, but it is a real race that core doesn't have.

### 7GUIs Flight Booker: `sevenguis/flight_booker`

[core](../examples/ports/src/main/scala/sevenguis/FlightBooker.scala) 107 (102) ·
[fp](../examples/fp/src/main/scala/sevenguis/FlightBooker.scala) 143 (136)

- **Easier in fp:** validation is a pure function of the model (`bookable`), so it can be tested
  without a GUI. The view recomputes the colours and active states from the model.
- **The dialog:** core shows it inside the button callback, a nested event loop inside a callback.
  Its test books from a timer and checks the dialog in `finalCheck`, at the deadline, because the
  callback doesn't return until the dialog closes. In fp the dialog runs in a fiber with
  `gui.message`. The test checks that it is up, and releasing the UI cancels the fiber, which
  closes the dialog. This was only possible after making dialogs cancelable (below).
- **Booking:** like core, clicking "Book" reads the three widgets in its snapshot.
- **Behaviour difference:** the Book button's active state follows the model, one async hop behind
  the typing. Right after an invalid edit there is a moment (well under a frame) when "Book" is
  still active. In core it is deactivated in the same callback, and so it is with `Mvu.sync`
  (below).

### 7GUIs Timer: `sevenguis/timer`

[core](../examples/ports/src/main/scala/sevenguis/Timer.scala) 94 (89) ·
[fp](../examples/fp/src/main/scala/sevenguis/Timer.scala) 115 (108)

- **Core** has a daemon ticker thread, `@volatile` fields, a stop flag and `App.awakeCallback` hops.
  It is correct, but there are three kinds of shared state to reason about.
- **fp:** ticks are `Stream.fixedRate(100.millis)`, cats-effect's own timer. There is no thread of
  our own and no shared mutable state. The model holds start time, duration, elapsed time and the
  tick count.
  - "Reset" takes `System.nanoTime()` in its callback snapshot, so the time comes from when the
    callback ran.
  - The fp version is clearly easier to get right.
- **Test:** core checks the bar in `finalCheck` at the smoke deadline. The fp test simply sleeps
  0.7 s and checks.
- Same behaviour, including the core quirk that Reset zeroes the bar but leaves the label until the
  next tick.

### 7GUIs CRUD: `go/crud`

[core](../examples/ports/src/main/scala/go/Crud.scala) 201 (196) ·
[fp](../examples/fp/src/main/scala/go/Crud.scala) 200 (193)

- **Layout is harder in fp.** The nested Flex rows and columns are a for-comprehension of child
  resources, with explicit `fixed(...)` calls. Core's `begin`/`end` nesting reads more like the
  widget tree.
- **Logic is easier in fp.** The "database" is part of the immutable model, and every operation is
  a pure `update` case.
- **Two subtleties that core handles by accident:**
  1. Core's `reflushList` rebuilds the browser, which clears the selection and so deactivates the
     buttons. The model reproduces this with `listVersion` and `selected = None`. Without them,
     "Update" with an unchanged name would leave the old line selected while the buttons are
     disabled.
  2. The view must not write the name/surname fields on every model change, or it would write back
     what the user is typing. It fills them only when the selection changes (`view(previous,
     next)`). This is the general pitfall of an Elm-style view over stateful widgets.
- **Inherited quirk, in both versions:** go-fltk's `deleteUser` deletes the *last* user when the id
  isn't found.

### fltk-rs counter: `rs/counter`

[core](../examples/ports/src/main/scala/rs/Counter.scala) 60 (55) ·
[fp](../examples/fp/src/main/scala/rs/Counter.scala) 78 (71)

- Global theming and per-widget styling are one `gui.exec` block each, which is core code inside
  `exec`.
- Rust's `Flex::default_fill()` sizes a widget to the *current group*. Children added with `child`
  have no current group, so the fp version gives the Flex the window's size explicitly. The
  implicit-parent helpers (`defaultFill`, `sizeOfParent` before adding) don't carry over to
  explicit parenting.

### fltk-rs hello_button: `rs/hello_button`

[core](../examples/ports/src/main/scala/rs/HelloButton.scala) 29 (24) ·
[fp](../examples/fp/src/main/scala/rs/HelloButton.scala) 39 (32)

`button.subscribeCallbacks(_ => "Hello World!").through(frame.labels)`. Identical behaviour.

### Overall

- **fp wins** where the logic has state that changes over time or depends on concurrency: the
  timer, CRUD's data, and dialogs that must be cancelled. Those are the places where core code
  needs threads, volatile fields and ordering arguments.
- **Core wins** for layout and for tiny apps: there is less code, and its self-tests are
  synchronous.
- **The real cost of fp** is that the view is asynchronous. A widget can show a state one hop old,
  and a write from the program can race with the user (temperature, flight booker). Core can't
  have these races because everything happens in one callback.

## Changes to fltk-effect

The layer was written early, when core had little more than buttons and inputs. This audit checked it
against the current core and the rules in [FINDINGS.md](FINDINGS.md). It is still a thin shell:
every operation is `gui.exec` (an `evalOn` to the GUI thread) around core calls. The audit itself
didn't change core.

Bugs fixed. Each has a regression test in
[`examples/fp/src/main/scala/regress/`](../examples/fp/src/main/scala/regress/),
run by `examples/fp/smoke.sh`. The first three tests were also run against the old behaviour,
restored temporarily, and they failed as expected: wrong events, a hang, a hang.

| Problem in the old layer | Fix | Test |
|---|---|---|
| `events` reported FLTK's global `Fl::event()`, not the event being handled. That is wrong for `handle(e)` sent directly: the old code reported `6` (Focus, the last event dispatched) for both Enter and Leave. The hook also ran *after* the widget's own handling, which can run a nested loop (a menu popup) that changes the event state. | Use the hook's event argument, and observe before the widget's own handling (`superHandleFirst(false)` plus returning false, so the result is FLTK's as before). | `regress/effect_event_snapshot` |
| `App.quit()`, for example from core-style code or a smoke driver, ended FLTK's loop for good. Every later `gui.exec`, including deleting windows on release, waited forever, and the app never exited. | The loop restarts after a quit and reports it (`gui.quitRequested`). `FltkApp` then cancels the program, its resources are released, and it exits with success. If the loop *dies* (throws), `gui.exec` fails fast and the app fails instead of hanging. | `regress/effect_app_quit` |
| Modal dialogs weren't cancelable. `timeout`, `interruptWhen`, Ctrl+C and shutdown all waited for the user to answer. | `gui.modal(...)`, used by `message`/`alert`/`choice`/`prompt`: cancelling hides the dialog, or skips it if it hasn't shown yet. | `regress/effect_dialog_cancel` |
| Streams subscribed asynchronously, when they started running, so callbacks fired before that were lost. `examples/stress` shows it: 1885 programmatic clicks, 1875 seen by its `clicks` stream. | `subscribeCallbacks` / `subscribeEvents` return `Resource[IO, Stream]`. Once acquired, nothing is lost. The stream versions remain for convenience. | `regress/effect_no_lost_events` |
| An exception in event-data code went to `App.onError` (printed), not to the stream's consumer. | Each subscriber's snapshot function runs in a `try`, and its error fails only that subscriber's stream. | `regress/effect_no_lost_events` |
| `export fltk.Align` (and the other opaque enums) made `Align.Inside \| Align.Left` an `Int`, so it couldn't be passed back to `setAlign`. | Type and value aliases instead of `export`. | compile-time (the ports use it) |
| Only `Button`, `Input`, `Frame` and `Window` could be used. Sliders, browsers, choices, flexes, progress bars and so on had no effect handle. | `Widget[W]` for any core widget: `group.child(create)`, `gui.window(create)`, `gui.wrap(w)`, and `callbacks(snapshot)` for any widget's callback. `Button`/`Input`/`Frame`/`Window` are aliases, and `clicks`, `changes`, `value` and `closeRequests` are extensions for their families. The demo and the stress test compile unchanged. | all ports |
| The handle hook and the callback were installed on every widget at creation, so every event of every effect widget went through Scala. A user's own `exec(_.setCallback(...))` silently fought with the layer's. | Hooks are installed lazily, on the first subscription. `gui.wrap` gives one handle per core widget, so only one owner installs them. Ownership is documented: don't set the callback or the handle hook yourself on a widget whose `callbacks` or `events` you use. | `regress/effect_no_lost_events` (wrap) |
| `events` and claimed events (`subscribeClaimedEvents`) replaced each other's `handle` hook silently, and a claimed-events hook inherited the "our hook first" order `events` leaves behind. A subscription's stream didn't end when its resource was released, so a consumer still pulling waited forever. | One owner per hook: the second subscription fails with IllegalStateException; claimed events set FLTK-first order explicitly; every subscription's stream ends on release. | `regress/effect_handle_hook_owner` (failed before the fix) |
| `group.child(create)` created the widget parentless, then added it. FLTK marks a window created without a parent hidden (`Fl_Window`: `if (!parent()) clear_visible()`), so a subwindow made with `child` wasn't shown with its parent, and the keyboard focus went to the subwindow instead of the widget in it. Found by the fp `fltktest/doublebuffer`, whose screenshot differed from core's (no focus box on the slider). | `child` creates the widget with its group as the current group, as core code does. | `regress/effect_child_window` (failed before the fix: the subwindow wasn't visible) |
| `input.syncValue(text)`, written by a view on every message, put the model's text back over keystrokes whose messages were still queued: the view of any other message (a timer's, a background save's) ran in between. Found by the fp address book of tutorial T6, whose saver sends messages of its own. | `input.syncValue(prev, next)(select)` writes only when the message changed that text, and only if the input shows something else (the one-argument form stays, documented as unsafe in a view). | `regress/effect_view`, `learn/fpaddressbook/step3` (failed with the old form) |

Kept as they were, and checked:
- Streams end when the widget is deleted, by its resource, by its parent or by FLTK
  (`regress/effect_stream_ends_on_delete`, using `Group.clear()`).
- Subscribing to a deleted widget gives an empty stream, and using it raises `WidgetDeletedException`.
- Widgets are released children before parents.
- GUI work queued from fibers keeps running inside nested loops (`examples/stress` phase 3, and the
  flight booker test, which reads the GUI while the dialog's loop runs).

Added later (2026-12-21):
- **`Mvu` and `Loop`.** They started in the examples' harness, kept out of the library as "not
  GUI-specific". But every fp program with state needed them, so each user would have copied them.
  `onError` observes a failure nothing awaits (`regress/effect_mvu`).
- **`View`, `Writes`, `syncValue`**: a view writes only what changed, in one `gui.exec`
  (`regress/effect_view`).
- **`Drawing.PerBatch`** for `Mvu`: the messages already waiting are updated together and drawn once,
  for bursts (`regress/effect_mvu`).
- **`fltk-effect-testkit`**, a module with the checks' helpers: `Check`, `Pixels`, `User`, and
  cats-effect's `TestControl` (`regress/effect_testkit`).
- **`Buffering`** for `subscribeCallbacks` and `subscribeEventsWith`: `Latest` or `DropOldest(n)`
  instead of an unbounded queue, for high-rate events (`regress/effect_buffering`).
- **`keyedChildren`**: a group's children follow a `Signal` of keys; kept keys keep their widget
  (`regress/effect_keyed_children`).
- **`Mvu.withSubscriptions`**: streams of messages that run while the model asks for them, by key
  (`regress/effect_subscriptions`).
- **`Mvu.sync`**: update and view on the GUI thread, inside the callback, with effects as `Cmd`s on
  fibers. It removes the one-hop delays noted for the temperature converter and the flight booker
  above (`regress/effect_sync_mvu`); those ports still use the async `Mvu`.
- **`gui.choice2`**: `fl_choice` that gives None when the dialog is closed, so Esc is never taken for
  an answer. Used, and its dialogs answered, by the checks of [tutorial T6](manual/tutorial-mvu.md).

Considered but not added:
- **Timers as streams.** cats-effect's timers plus one `gui.exec` per tick are enough (see the
  Timer port), and they keep the layer thin. FLTK timers would only matter for work that must run
  on the GUI thread at exact times.

Known limits:
- Cancelling a dialog hides the *top* modal window. If another modal window was opened over it,
  that one is hidden instead.
- `events` needs a widget created from Scala, because core refuses hooks on widgets FLTK created.
  The deletion of an FLTK-created widget is only noticed when it is next used (`Fl_Widget_Tracker`),
  so its streams end late.
- A `gui.exec` thunk isn't interruptible once it runs. Keep it short, and use `gui.modal` for
  blocking calls.

## More fltk-rs pairs (animations … hello_svg)

The fp versions of `rs/animations`, `calculator`, `calculator2`, `charts`, `closable_tab`,
`closable_tabs2`, `composite_widgets`, `counter2`–`counter4`, `custom_choice`, `custom_dial`,
`custom_popup`, `defaults`, `editor`, `editor2`, `fb`, `flex`, `format_text`, `frames`, `gradients`,
`hello_flex` and `hello_svg` are in [`examples/fp/src/main/scala/rs`](../examples/fp/src/main/scala/rs).
Each makes the core version's checks (selfTest and finalCheck), and `examples/fp/fp-compare.sh`
finds their screenshots identical to the core baselines, except the ones listed in
`examples/fp/compare-skip.txt` (animated, or hover colours that follow the real pointer).

What carried over, and what didn't:
- **Message loops** (`App.channel` + `waitEvent`: counter2, calculator, closable_tabs2, editor2)
  become merged streams of the widgets' messages; the loop body becomes a pure `update` (Mvu) or,
  when it shows dialogs or does file I/O (the editors), one `foreach` that handles one message at
  a time, like the loop.
- **Things FLTK needs answered synchronously stay core code** inside `gui.exec`: draw hooks
  (counter3, custom_dial, gradients), `handle` hooks whose return value matters (composite_widgets'
  push-to-callback, the editors' drag-and-drop), and format_text's buffer modify callback, which must
  update the style buffer in the same moment as the text (its styling logic is a pure function).
- **Nested loops** (custom_popup, custom_choice: a popup window with a `waitFor` loop) run with
  `gui.modal`, from a stream, instead of inside a callback or a handler.
- **Timers** (animations, fb) are `Stream.fixedRate`; fb's world is an immutable value scanned
  forward.
- **Draw hooks set after `show()`** may never run if nothing redraws the widget: core code sets them
  before its loop starts, i.e. before the first draw. The fp counter3 shows the window after theming.

New in fltk-effect for these:
- `menu.subscribeItems(entries)` ([Menus.scala](../modules/fltk-effect/src/main/scala/fltk/effect/Menus.scala)):
  menu items as a stream of their values; each item keeps its own callback.
- `widget.subscribeEventsWith(snapshot)`: like `subscribeEvents`, with a snapshot function that runs
  when the event arrives, for event state `EventInfo` hasn't got (custom_popup reads
  `App.eventXRoot`).
- **Fix:** on macOS FLTK takes a `SysMenuBar` out of its parent group (its items go to the system
  menu bar). `child(...)` added it back, so in a Flex it took 30 px of the window that core code
  leaves to the editor. `child` no longer adds it there (`regress/effect_sys_menu_bar`).

## The other pairs: rs/ (image_example … wizard), fltktest/, fltkexamples/, go/, fltkhs/, zfltk/, moonfltk/, c3cfltk/

These were written by three more agents, one per group, in the same way: same names, every core
check ported, screenshots compared with a fresh core run.

Patterns, beyond the ones above:
- **Static layouts** (the 10 FLTK resize demos, coordinates, tile, flex_login, the table and tree
  demos) are built with core code inside `gui.exec`. They have no program logic to make fp.
- **State machines with effects** (dialogs, file I/O) use an effectful step `(S, Msg) => IO[S]`
  (`fltk.effect.Loop`; `Mvu` is the same loop with a pure update and a view). Messages that arrive while a dialog step
  is open wait until it closes. In core, other callbacks still run inside the dialog's nested loop.
- **Handle hooks that must answer FLTK at once** (draggable_group, custom_switch, shapedwindow, the
  numpad remapper) stay thin core shells that emit into streams. draggable_group's decision logic is
  a pure function.
- **Workers** (threads_windows, thread_awake, the wizard windows) are fibers in a `Supervisor`.
- **terminal** reuses the core version's widget-test functions as GUI-thread code (about 600 lines).
  Only the program around them is fp.

New in fltk-effect for these (new files; no existing file had to change for them):
- [`Claim.scala`](../modules/fltk-effect/src/main/scala/fltk/effect/Claim.scala):
  `subscribeHandledEvents(snapshot)(claim)` and `subscribeClaimedEvents(claim)`. `events` only
  observes (its hook returns false), but FLTK sends Drag, Release and key events only to a widget that
  claimed the Push or Focus before. paint, pong, spreadsheet, tree and terminal need it. It owns the
  widget's handle hook while in use, so it can't overlap with `events` on the same widget; `events`
  releases the hook when its last subscription is released (`regress/effect_claimed_events`,
  `regress/effect_handle_hook_owner`).
- [`Emitter.scala`](../modules/fltk-effect/src/main/scala/fltk/effect/Emitter.scala): turns plain
  core callbacks (menu items, tree, table and text-buffer callbacks, draw and handle hooks) into a
  stream. `emit` doesn't block, works from any thread, keeps order and loses nothing; the stream ends
  on release (`regress/effect_emitter`).
- [`Owned.scala`](../modules/fltk-effect/src/main/scala/fltk/effect/Owned.scala): `gui.owned(create)`
  makes a GUI-thread `AutoCloseable` (text buffer, image, file chooser) a resource, created and closed
  on the GUI thread. Acquire it before the widgets that use it, so they are deleted first (FINDINGS 8.7).
- The `child` fix in the table above (`regress/effect_child_window`).

Small differences from core, each written in the file's doc comment:
- **coordinates:** the core handle hook returns true for the events it handles. The fp event hook
  only observes, so FLTK's own result stands. The status line behaves the same.
- **input_choice:** a check button's `changed()` flag is cleared a moment later, in the stream handler.
- **shapedwindow_taskbar:** the dock window still takes focus while quitting, and the stream ignores it.
- **table_spreadsheet:** a typed key replaces the input's selection instead of being passed on as
  FLTK's event, which is what core's own test does.
- **Reactions run one async step after the callback**, as in every fp port.

Found by comparing the pairs:
- Core `rs/editor` and `rs/editor2`: Java's `Files.exists(Paths.get(""))` is true (the current
  directory), Rust's `PathBuf::new().exists()` is false. Save with no file open tried to write over
  the current directory. Fixed in core.
- The `child` and SysMenuBar bugs in fltk-effect, above.
