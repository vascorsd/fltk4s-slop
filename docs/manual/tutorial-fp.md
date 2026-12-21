# The fp layer: IO, Resource, Stream

`fltk-effect` (package `fltk.effect`) puts cats-effect 3 and fs2 3 on top of `fltk-core`:

- every GUI operation is an `IO`, safe to call from any fiber;
- widgets are `Resource`s, deleted when released, children before their parent;
- callbacks and events are fs2 `Stream`s;
- modal dialogs are cancelable `IO`s;
- the program is an `IOApp`.

It doesn't wrap all of core. It gives you the lifecycle, the threading and the event streams. For
everything else you run core code on the GUI thread with `exec`. This chapter builds up to the
[demo](../../examples/demo/src/main/scala/Demo.scala), a small app in the Elm architecture.

## The app: FltkApp and Gui

```scala
import cats.effect.{IO, Resource}
import fltk.effect.*

object Demo extends FltkApp.Simple:
  // ...
  def run(gui: Gui): IO[Unit] =
    gui.setScheme(Scheme.Gtk) >> layout(gui).use { ui =>
      // ...
    }
```

- [`FltkApp`](api:effect.FltkApp) is an `IOApp`. The **main thread becomes the GUI thread** and runs
  FLTK's event loop, as macOS requires. Your program runs on the normal cats-effect threads. When `run`
  finishes or is cancelled (Ctrl+C), the widgets are released, the loop stops and the process exits.
  `FltkApp.Simple` is the variant without arguments and exit code.
- [`Gui`](api:effect.Gui) is the capability to use the GUI. [`gui.exec(thunk)`](api:effect.Gui.exec)
  runs `thunk` on the GUI thread and returns its result. Everything else is built on it. It is also the
  escape hatch to the whole synchronous core API:
  `gui.exec { App.setScheme(Scheme.Oxy); App.getSystemColors() }`. The UI is frozen while a thunk
  runs, so keep thunks short.
- `import fltk.effect.*` brings in the effect widgets plus the core value types they use (`Color`,
  `Align`, `Event`, `Scheme`, ...). Core classes are reached as `fltk.Flex`, `fltk.Output`, and so on.

## Widgets are Resources

From the demo ([Demo.scala](../../examples/demo/src/main/scala/Demo.scala)):

```scala
def layout(gui: Gui): Resource[IO, Ui] =
  for
    win      <- gui.window(380, 240, "Scala Native + FLTK + cats-effect + fs2")
    status   <- win.frame(10, 10, 360, 25)
    name     <- win.input(110, 50, 240, 30, "Your name:")
    greeting <- win.frame(10, 90, 360, 60)
    greet    <- win.button(80, 175, 100, 40, "Greet")
    reset    <- win.button(200, 175, 100, 40, "Reset")
    _        <- Resource.eval(greeting.setLabelSize(18) >> status.setLabelSize(12))
  yield Ui(win, status, name, greeting, greet, reset)
```

- [`gui.window(w, h, title)`](api:effect.Gui.window) creates a top-level window. `gui.window(create)`
  takes any core window you build, e.g. `gui.window(fltk.Window(100, 100, 400, 300, "Hello"))`.
- A group creates its children: `win.frame(...)`, `win.button(...)`, `win.input(...)`, or
  `group.child(create)` for **any** core widget, as in `win.child(fltk.Flex(0, 0, 400, 300).column())`.
  These are extension methods, in
  [Widget.scala](../../modules/fltk-effect/src/main/scala/fltk/effect/Widget.scala).
- The result is a [`Widget[W]`](api:effect.Widget), an effect handle for a core widget `W`. `Window`,
  `Frame`, `Button` and `Input` are aliases for `Widget[fltk.Window]` and so on.
- Release order is the reverse of acquisition, so children are deleted before their parent.
- Its operations are `IO`s: `setLabel`, `setColor`, `setActive`, `show`, `hide`, `redraw`, ...
  For anything else, [`w.exec(f)`](api:effect.Widget.exec) runs `f(coreWidget)` on the GUI thread.
  [`w.core`](api:effect.Widget.core) is the core widget itself, to pass to other core calls inside an
  `exec`. From the fp `hello_flex`
  ([examples/fp/src/main/scala/rs/HelloFlex.scala](../../examples/fp/src/main/scala/rs/HelloFlex.scala)):

```scala
for
  win    <- gui.window(fltk.Window().withSize(400, 300))
  col    <- win.child(fltk.Flex(0, 0, 400, 300).column())
  _      <- Resource.eval(col.exec(_.setMargins(120, 80, 120, 80)))
  frame  <- col.child(fltk.Frame())
  but    <- col.child(fltk.Button().withLabel("Click me!"))
  _      <- Resource.eval(col.exec(_.fixed(but.core, 40)))
  _      <- Resource.eval(win.show)
```

## Callbacks and events are Streams

- [`w.callbacks(snapshot)`](api:effect.Widget.callbacks) is the widget's callback as a stream.
  `snapshot` runs **on the GUI thread when the callback starts**, and its result is emitted. Read the
  state you need there (`slider.callbacks(_.value)`), because by the time your stream sees the
  element, the widget may have changed.
- [`w.subscribeCallbacks(snapshot)`](api:effect.Widget.subscribeCallbacks) is the same, but already
  subscribed when the `Resource` is acquired, so no callback is missed between subscribing and pulling.
  Prefer it when a test, or a quick user, could click before your stream starts.
- [`w.events`](api:effect.Widget.events) gives every low-level event as an `EventInfo` (event type,
  coordinates, keys, ...), snapshotted when it arrives. `subscribeEvents` is the pre-subscribed form.
- Helpers by widget family: `button.clicks`, `input.changes` (the text after every edit),
  `window.closeRequests` and `window.closeRequested`, and `button.click` to click from code.

The fp `hello_button`
([examples/fp/src/main/scala/rs/HelloButton.scala](../../examples/fp/src/main/scala/rs/HelloButton.scala)):

```scala
def ui(gui: Gui): Resource[IO, Ui] =
  for
    win    <- gui.window(fltk.Window(100, 100, 400, 300, "Hello from rust"))
    frame  <- win.frame(0, 0, 400, 200)
    button <- win.button(160, 210, 80, 40, "Click me!")
    _      <- Resource.eval(win.show)
    clicks <- button.subscribeCallbacks(_ => "Hello World!")
    failed <- harness.Logic(clicks.through(frame.labels).compile.drain)
  yield Ui(win, frame, button, failed)
```

`frame.labels` is a sink that sets the label to each string flowing through.
`harness.Logic` is a small helper of the fp examples that runs the stream in the background.

> [!WARNING]
> While anything is subscribed, **the effect layer owns the widget's callback** (for `callbacks`) **and
> its `handle` hook** (for `events`). Don't set them on the core widget yourself. A window with a
> `closeRequests` listener is *not* closed for you: you decide what to do.
> [Rules of the fp layer](concepts-fp-rules.md) lists all the rules.

For event sources with no stream of their own (menu items, tree or table callbacks, draw hooks, FLTK
timeouts), [`Emitter`](api:effect.Emitter) turns a plain callback into a stream. To *take* certain
events (make `handle` return true), use `subscribeClaimedEvents`, in
[Claim.scala](../../modules/fltk-effect/src/main/scala/fltk/effect/Claim.scala).

## Putting it together: model, update, view

The demo puts everything that can happen into one message type, folds the messages into an immutable
model with a pure `update`, and draws each model with `view`:

```scala
val messages: Stream[IO, Msg] = Stream(
  ui.name.changes.map(Msg.NameEdited(_)),
  ui.greet.clicks.as(Msg.GreetClicked),
  ui.reset.clicks.as(Msg.ResetClicked),
  Stream.awakeEvery[IO](1.second).map(Msg.Tick(_)),
  ui.win.events.collect { case e if e.event == Event.Move => Msg.MouseMoved(e.x, e.y) }
).parJoinUnbounded

for
  model <- SignallingRef[IO].of(Model.initial)
  _     <- ui.win.show
  _     <- messages
             .evalMap(msg => model.update(update(_, msg)))
             .concurrently(model.discrete.evalMap(view(ui)))
             .interruptWhen(quitConfirmed.attempt)
             .compile
             .drain
yield ()
```

with

```scala
def update(m: Model, msg: Msg): Model = msg match
  case Msg.NameEdited(text) => m.copy(name = text)
  case Msg.GreetClicked     => m.copy(greetings = m.greetings + 1, lastGreeted = Some(m.name.trim))
  case Msg.ResetClicked     => m.copy(greetings = 0, lastGreeted = None)
  case Msg.Tick(t)          => m.copy(uptime = t)
  case Msg.MouseMoved(x, y) => m.copy(mouse = Some(x -> y))
```

`model.discrete` only yields the latest model. If updates arrive faster than they can be drawn, the
intermediate states are skipped.

The library has a slightly stricter version of this loop, `fltk.effect.Mvu`
([Mvu.scala](../../modules/fltk-effect/src/main/scala/fltk/effect/Mvu.scala)). `view` also gets the *previous* model, so it can update only
what changed, and never writes back text the user is typing. Each message is drawn before the next one
is handled. The 7GUIs counter
([examples/fp/src/main/scala/sevenguis/Counter.scala](../../examples/fp/src/main/scala/sevenguis/Counter.scala)):

```scala
clicks <- btn.subscribeCallbacks(_ => ())
mvu    <- Mvu(0, clicks)((n, _) => n + 1)((_, n) => text.setValue(n.toString))
```

[Model, update, view in fp](tutorial-mvu.md) builds two whole programs this way.

## Dialogs

[`gui.message`](api:effect.Gui.message), [`gui.alert`](api:effect.Gui.alert),
[`gui.choice`](api:effect.Gui.choice) and [`gui.prompt`](api:effect.Gui.prompt) are the
[core dialogs](tutorial-dialogs.md) as `IO`s. [`gui.modal(show)`](api:effect.Gui.modal) wraps any
blocking modal call (a colour chooser, a popup menu). All of them are **cancelable**: cancelling the
fiber hides the dialog. While a dialog is open, the rest of the app keeps running. The demo confirms
before quitting:

```scala
val quitConfirmed: IO[Unit] =
  ui.win.closeRequests
    .evalFilter(_ => gui.choice("Quit the demo?", "No", "Yes").map(_ == 1))
    .head
    .compile
    .drain
```

## Core objects that need closing

Text buffers, images, file choosers and surfaces must be freed on the GUI thread.
`gui.owned(create)` makes one a `Resource`
([Owned.scala](../../modules/fltk-effect/src/main/scala/fltk/effect/Owned.scala)). Acquire it **before**
the widgets that use it, so they are deleted first. A `TextBuffer` can't be closed while a display
still shows it.

## Where to go from here

- Every core example has an fp twin in [examples/fp](../../examples/fp/src/main/scala).
  [fp and core side by side](../FP-VS-CORE.md) compares them pair by pair and lists what had to be
  added to `fltk-effect` along the way.
- `examples/fp/fp-compare.sh` checks that each fp port draws exactly the same screenshot as its core
  twin.
- [Rules of the fp layer](concepts-fp-rules.md) covers hook ownership, `child()`, claimed events,
  `Emitter` and `owned` in detail.
