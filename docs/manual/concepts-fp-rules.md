# Rules of the fp layer

`fltk-effect` puts cats-effect and fs2 on top of `fltk-core`: every operation is an `IO`, widgets are
`Resource`s, and callbacks and events are fs2 `Stream`s. It is a thin layer. Every operation is a core
call run on the GUI thread, so everything in the other concept chapters still applies. This chapter
lists the rules the layer adds. The [fp tutorial](tutorial-fp.md) shows it in use, and
[fp and core side by side](../FP-VS-CORE.md) compares 139 examples written both ways.

## The app and the GUI thread

Extend [`FltkApp`](api:effect.FltkApp) (or `FltkApp.Simple`) instead of `IOApp`. The main thread
becomes the GUI thread and runs FLTK's event loop, which macOS requires. Your program runs on
cats-effect's usual threads and gets a [`Gui`](api:effect.Gui) capability.

- [`gui.exec(thunk)`](api:effect.Gui.exec) runs `thunk` on the GUI thread and returns its result. It
  is `IO(thunk).evalOn(App.executionContext)`, the one primitive the whole layer is built on, and the
  escape hatch to all of `fltk-core`. Keep the thunk short: the UI is frozen while it runs, and it
  can't be cancelled once it has started.
- [`widget.exec(f)`](api:effect.Widget.exec) is the same with the core widget passed in:
  `button.exec(_.labelFont = Font.Courier)`.
- [`widget.core`](api:effect.Widget.core) is the core widget. Every core call checks its thread, so
  use it only inside an `exec`.
- When `run` finishes or is cancelled (Ctrl+C), its resources are released, the loop stops and the
  process exits. [`App.quit()`](api:App.quit), from anywhere, and macOS Quit (Cmd-Q, once every window
  accepted closing) cancel `run` the same way, and the app exits with success. If the event loop itself fails, `gui.exec` fails with `GuiStoppedException`
  instead of hanging ([`regress/effect_app_quit`](../FP-VS-CORE.md#changes-to-fltk-effect)).

## Widgets are resources

A widget is a `Resource` acquired from its parent, so it is always released (deleted) before its
parent:

- [`gui.window(w, h, title)`](api:effect.Gui.window), or `gui.window(create)` for any window type.
- `group.child(create)` for any core widget inside a group, and the shortcuts `frame`, `button` and
  `input`.
- [`gui.wrap(w)`](api:effect.Gui.wrap) for a widget built with core code inside `exec`. It isn't a
  resource: the widget's owner (its parent group) deletes it.

From the fp [Counter.scala](../../examples/fp/src/main/scala/sevenguis/Counter.scala):

```scala
for
  _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
  win    <- gui.window(Width * 2 + Padding * 2, Height + Padding * 2, "Counter")
  // go-fltk's Flex starts as FLTK's (column, gap 0); ours as Rust's, so set both.
  row    <- win.child { val r = fltk.Flex(Padding, Padding, Width * 2, Height).row(); r.setPad(Padding); r }
  text   <- row.child(fltk.Output(0, 0, 0, 0))
  btn    <- row.child(fltk.Button(0, 0, 0, 0, "Count"))
  _      <- Resource.eval(win.show)
  clicks <- btn.subscribeCallbacks(_ => ())
  mvu    <- Mvu(0, clicks)((n, _) => n + 1)((_, n) => text.setValue(n.toString))
yield Ui(win, text, btn, mvu)
```

`child` creates the widget with its group as FLTK's current group, as core code does. That matters for
subwindows, which FLTK hides if they are created without a parent
([`regress/effect_child_window`](../FP-VS-CORE.md#changes-to-fltk-effect)). A `Flex` parent is laid
out again after each child. On macOS a `SysMenuBar` is left out of its group, because FLTK puts its
items in the system menu bar.

There is one effect handle per core widget. `gui.wrap` returns the existing one if there is one.

### Children that follow a list: `keyedChildren`

A list of things on screen (rows, cards, tabs) can follow a `Signal` of keys:
`group.keyedChildren(keys)(key => group.child(...))` keeps one child per key, in the keys' order.
A new key's child is acquired, a gone key's is released, and a kept key keeps its widget, only moved.
So the focus, a selection or what the user typed stays with its item, which rebuilding the children
would lose. A `Flex` is laid out once per change
([`regress/effect_keyed_children`](../FP-VS-CORE.md#changes-to-fltk-effect)).

## Hook ownership

FLTK gives each widget one callback and one `handle` hook. The layer takes them over:

- The **callback** belongs to the layer once anything subscribes to
  [`callbacks`](api:effect.Widget.callbacks) (or `clicks`, `changes`, `closeRequests`, which are
  built on it).
- The **`handle` hook** belongs to the layer while [`events`](api:effect.Widget.events) has a
  subscriber (it is removed when the last one is released), or while a
  [`subscribeClaimedEvents`](api:effect.Widget.subscribeClaimedEvents) resource is in use. The two
  can follow each other on a widget, but not overlap.

Don't set those yourself with `exec(_.setCallback(...))` or `exec(_.handle(...))` on a widget whose
streams you use: the two would replace each other silently. Hooks are installed lazily, on the first
subscription, so widgets nobody listens to cost nothing. `draw` and `resizeCallback` hooks are not
used by the layer: set them with `exec` as in core code.

With no subscriber, a window's callback does what FLTK's default does and hides it. While something
listens to [`closeRequests`](api:effect.Widget.closeRequests), the window is *not* closed for you:
decide what to do, for example confirm and then end the program.

## Streams and snapshots

A callback stream emits once per callback. `callbacks(snapshot)` runs `snapshot` on the GUI thread
*when the callback starts*, and the stream emits its result. Read the state you need there:
`slider.callbacks(_.value)`. By the time your stream processes the element, the widget may have
changed, and a nested event loop (a dialog, a popup menu) may have changed FLTK's event data.
`events` does the same with [`EventInfo`](api:EventInfo), a copy of FLTK's event state taken before
the widget's own handling runs.

Each subscriber has its own queue, so a slow consumer doesn't slow the UI or the other
subscribers. By default the queue is unbounded: nothing is lost, and memory grows while the consumer
is behind. For events where only the current state matters (mouse moves, drags, a slider's value),
`subscribeEventsWith(snapshot, Buffering.Latest)` and `subscribeCallbacks(snapshot, Buffering.Latest)`
keep only the newest, and `Buffering.DropOldest(n)` the newest `n`
([`regress/effect_buffering`](../FP-VS-CORE.md#changes-to-fltk-effect): 100 000 moves to a consumer
that doesn't pull leave one). A separate subscription for clicks still gets every click. A snapshot
that throws fails only that subscriber's stream. Every stream ends when its
widget is deleted, by its resource, its parent or FLTK
([`regress/effect_stream_ends_on_delete`](../FP-VS-CORE.md#changes-to-fltk-effect)).

**Subscribe before acting.** A plain `Stream` subscribes when it starts running, so callbacks fired
before that are lost. The `subscribe...` variants
([`subscribeCallbacks`](api:effect.Widget.subscribeCallbacks),
[`subscribeEvents`](api:effect.Widget.subscribeEvents),
[`subscribeEventsWith`](api:effect.Widget.subscribeEventsWith)) return a `Resource` that is already
subscribed once acquired, so nothing is lost between subscribing and pulling. Use them whenever your
program, or a test, triggers callbacks right after building the UI
([`regress/effect_no_lost_events`](../FP-VS-CORE.md#changes-to-fltk-effect)).

## Claimed events

`events` only *observes*: its hook returns false, so the widget's own handling decides what happens.
But FLTK sends some events only to a widget that said "mine" to an earlier one: Drag and Release
after Push, keys after Focus ([Callbacks and events](tutorial-callbacks.md)). Code that paints with
the mouse or reacts to keys has to claim them:

```scala
events <- canvas.subscribeClaimedEvents(e => e.event == Event.Push || e.event == Event.Drag)
```

([fp Paint.scala](../../examples/fp/src/main/scala/rs/Paint.scala)). The predicate runs on the GUI
thread inside the hook, so it must be a quick, pure test of the event. The reaction belongs in the
stream. `subscribeHandledEvents(snapshot)(claim)` is the general form. While the resource is in use it
owns the widget's `handle` hook, so it can't be combined with `events` on the same widget. The hook is
removed on release ([`regress/effect_claimed_events`](../../examples/fp/src/main/scala/regress/EffectClaim.scala)).

## Event sources without a stream: `Emitter`

Menu items, tree, table and text buffer callbacks, `draw` and `handle` hooks and FLTK timeouts have
no stream of their own. [`Emitter`](api:effect.Emitter) turns any plain callback into one: the core
callback calls `emit` (taking any snapshot it needs right there), and the program consumes `stream`.
`emit` never blocks, can be called from any thread, and loses nothing emitted after the resource was
acquired. The stream ends when the resource is released. From the fp
[Choice.scala](../../examples/fp/src/main/scala/go/Choice.scala):

```scala
picks  <- Emitter[Msg]
view = (prev: Option[Model], m: Model) =>
         IO(m.printed.drop(prev.fold(0)(_.printed.size)).foreach(println)) >>
           choice.exec { c =>
             m.edits.drop(prev.fold(0)(_.edits.size)).foreach {
               case Edit.Add(l, msg)         => c.add(l)(_ => picks.emit(msg))
               case Edit.InsertFirst(l, msg) => c.insert(0, l)(_ => picks.emit(msg))
```

For menus, [`subscribeItems`](api:effect.Widget.subscribeItems) does this for you: it adds
[`MenuEntry`](api:effect.MenuEntry) items, each with its own callback, and emits their values.

## Objects that must be closed: `owned`

Images, `TextBuffer`s, file choosers and offscreen buffers aren't widgets: they must be closed, on
the GUI thread. [`gui.owned(create)`](api:effect.Gui.owned) makes one a `Resource` that is created and
closed there. Acquire it *before* the widgets that use it, so they are released first: a `TextBuffer`
can't be closed while a display shows it. From the fp
[TextEditor.scala](../../examples/fp/src/main/scala/go/TextEditor.scala):

```scala
buffer <- gui.owned(fltk.TextBuffer())
msgs   <- Emitter[Msg]
win    <- gui.window(WidgetWidth, WidgetHeight, "")
```

## Dialogs and other blocking calls

A modal dialog runs a nested event loop on the GUI thread. Other fibers, and the GUI work they queue,
keep running meanwhile. `gui.message`, `gui.alert`, `gui.choice`, `gui.choice2` and `gui.prompt` go through
[`gui.modal(show)`](api:effect.Gui.modal), which makes them cancelable: cancelling the fiber
(`timeout`, `interruptWhen`, Ctrl+C) hides the top modal window, or skips the dialog if it hasn't
shown yet ([`regress/effect_dialog_cancel`](../FP-VS-CORE.md#changes-to-fltk-effect)). Run any other
blocking core call (a color chooser, a popup menu) through `gui.modal` as well, not through a plain
`exec`.

Limit: cancelling hides the *top* modal window. If another modal window was opened over yours, that
one is hidden instead.

## Timers

The layer has no timer streams. cats-effect's own timers (`Stream.awakeEvery`, `IO.sleep`) plus one
`gui.exec` per tick are enough. If something must run on the GUI thread at exact times, use a core
`App.addTimeout` and an `Emitter`.

## Model / update / view

`fltk.effect.Mvu` is a small loop for model / update / view: messages, a pure `update`, then
`view(previous, next)`, with each message drawn before the next is handled. `fltk.effect.Loop` is
the same with an effectful step, `(S, Msg) => IO[S]`, for state machines whose reactions are
dialogs or files. For bursts of messages (a drag, a timer that fell behind, a stream of results),
`Mvu(..., drawing = Drawing.PerBatch)` updates every message already waiting, then draws once.
Streams that should run only in some states (a timer while a stopwatch runs, mouse moves while
dragging) can be a function of the model: `Mvu.withSubscriptions(...)(update)(view)(subscriptions)`,
where `subscriptions(model)` maps keys to streams of messages. After each view, new keys' streams
start and gone keys' streams are cancelled
([`regress/effect_subscriptions`](../FP-VS-CORE.md#changes-to-fltk-effect)).

`Mvu` and `Loop` run on a fiber: a callback sends a message, and the window shows its result one hop
later. That's well under a frame, but it's a window in which the user can act on the old state (a
button still active right after an invalid edit), and in which a value written to one field can land
after the user started typing in another. `Mvu.sync(gui, init)(update)(view)` closes it. `update`
and the view run on the GUI thread, inside the callback that calls `mvu.dispatch(msg)`, so the window
is up to date when the callback returns. The view is core code. `update` returns the next model and
a `Cmd`, effects that run as fibers afterwards (`Cmd.perform(io)` sends `io`'s result as the next
message). A message sent while another is handled, by a callback the view triggered, waits its turn
([`regress/effect_sync_mvu`](../FP-VS-CORE.md#changes-to-fltk-effect)). Wire the widgets in core
code: `button.setCallback(_ => mvu.dispatch(Msg.Save))`.

A view can use `fltk.effect.View`: `View.field(prev, next)(_.part)(write)` writes only when that part
of the model changed, `input.syncValue(prev, next)(_.text)` sets an input's text only when that
part changed and the input shows something else, and `View(gui)(writes*)` applies them all in one
`gui.exec`. An input needs both conditions. Setting its text always clears its undo history, even
for the same text. And a view that wrote the model's text on every message would, on another
message's view (a timer's, a background task's), put the old text back over keystrokes whose own
messages are still queued. [Tutorial T6](tutorial-mvu.md) meets both.
[Demo.scala](../../examples/demo/src/main/scala/Demo.scala) does the same with an fs2
`SignallingRef`.

## Testing: `fltk-effect-testkit`

The module [`fltk-effect-testkit`](../../modules/fltk-effect-testkit/src/main/scala/fltk/effect/testkit)
(package `fltk.effect.testkit`) has what the fp examples' checks use:

- `Check(cond, msg)` and `Check.eventually(check, within)`, assertions as `IO`s. `eventually`
  retries a failed check every 10 ms, for things another fiber or the GUI thread does in its own
  time.
- `Pixels.of(widget)`: what a widget draws, read back from an offscreen image, `.at(x, y)`.
- `User`: what a person does, through the widgets' API. cfltk can't make the event data FLTK's
  handlers read, so a test can't send real keys and clicks. `User.typeAtEnd` and `replace` edit
  an input as typing would (an edit FLTK can undo, which calls the callback of a `when = Changed`
  input). `pick` does what choosing a menu item does, `select` a click on a browser's line, and
  `answer(gui, label)` presses a button of the next modal dialog.
- cats-effect's `TestControl` (`cats.effect.testkit`), for logic with timers: an `Mvu` or `Loop`
  whose view doesn't touch the GUI runs in virtual time, so "the computer plays after half a
  second" is checked without waiting
  ([FpTicTacToe.scala](../../examples/fp/src/main/scala/learn/FpTicTacToe.scala)).

A test is a program like any other: an `FltkApp` that builds the UI, runs the steps, and exits
with an error if a check fails. The fp examples are tested this way, by `examples/fp/smoke.sh`
([FpExample.scala](../../examples/fp/src/main/scala/harness/FpExample.scala) is the runner).
`regress/effect_testkit` tests the kit.

## Summary

1. Everything runs through `gui.exec`. Keep thunks short, and use `gui.modal` for blocking calls.
2. Acquire widgets as resources from their parents, and closeable objects with `gui.owned` before the
   widgets that use them.
3. The layer owns the callback and the `handle` hook of widgets whose streams you use.
4. Take snapshots in the callback, not later.
5. Use the `subscribe...` variants when callbacks can fire before your stream runs.
6. Claim events that FLTK only sends to widgets that claim them.
7. Use `Emitter` for any callback without a stream of its own.
