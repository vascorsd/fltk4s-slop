# Callbacks and events

FLTK gives a widget two ways to react to the user:

- its **callback**: one function per widget, run on the widget's main action. That is a click for a
  button, an edit for an input, a pick for a menu, or a close request for a window.
- its **`handle`**: every low-level event the widget gets, such as mouse presses, drags, keys,
  focus and enter/leave.

Most programs need only callbacks. `handle` is for custom widgets and special input.

## Callbacks

[`setCallback`](api:Widget.setCallback) takes a function of the widget itself, typed as its exact
class, so `_` in `button.setCallback(_ => ...)` is a `Button` and `i` below is a `FloatInput`. From
fltk-rs's `temp_converter`
([rs/TempConverter.scala](../../examples/upstream/src/main/scala/rs/TempConverter.scala)):

```scala
inp1.value = 0.0.toString
inp2.value = 32.0.toString
inp1.when = CallbackTrigger.Changed
inp2.when = CallbackTrigger.Changed

def parse(s: String) = if s.isEmpty then 0.0 else s.toDoubleOption.getOrElse(0.0)
inp1.setCallback(i => inp2.value = f"${cToF(parse(i.value))}%.4f")
inp2.setCallback(i => inp1.value = f"${fToC(parse(i.value))}%.4f")
```

Some things to know:

- **A widget has one callback.** Setting a new one replaces the old one. fltk-rs and FLTK work the
  same way.
- **Callbacks run on the GUI thread, between events.** The UI is frozen while one runs, so keep it
  short, and send long work to another thread (see [Timers and threads](tutorial-timers-threads.md)).
  Since everything runs on one thread, a plain `var` shared by callbacks is safe. The
  [plain](../../examples/plain/src/main/scala/Plain.scala) example relies on that.
- **When the callback runs** depends on [`when`](api:Widget.when), a [`CallbackTrigger`](api:CallbackTrigger).
  By default an input calls back only when it loses focus after a change; Enter calls back only with
  `CallbackTrigger.EnterKey` (otherwise Enter goes on to a `ReturnButton`, if there is one). With
  `CallbackTrigger.Changed` it calls back on every keystroke, as above. `EnterKey`, `Release`
  and `NotChanged` are the other common values. They are FLTK's `FL_WHEN_*` constants.
- **[`doCallback()`](api:Widget.doCallback)** runs the callback as if the user had acted. Every
  example's `selfTest` uses it to click buttons.
- **Exceptions** thrown in a callback never cross into C. Every trampoline catches them and reports
  them to `App.onError`. The smoke tests fail when that happens.

### What triggered it?

Inside a callback, [`App.event`](api:App.event) is the event FLTK is handling. A window's callback runs
on the close button and on Escape. To react only to the close button, check for `Event.Close`
([rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala)):

```scala
w.setCallback(_ => if App.event == Event.Close then quitCb())
```

## Messages instead of closures

fltk-rs also has a message-passing style. A widget *emits* a value on a channel, and a loop in
`main` receives it. From [rs/Counter2.scala](../../examples/upstream/src/main/scala/rs/Counter2.scala):

```scala
enum Message:
  case Increment, Decrement

val (s, r) = App.channel[Message]()
butInc.emit(s, Message.Increment)
butDec.emit(s, Message.Decrement)

while App.waitEvent() do
  val label = frame.label.toInt
  r.recv().foreach {
    case Message.Increment => frame.label = (label + 1).toString
    case Message.Decrement => frame.label = (label - 1).toString
  }
```

- `emit` (an extension method on every widget) sets the callback to `s.send(msg)`.
- [`App.channel`](api:App.channel) returns a thread-safe `(Sender, Receiver)` pair. Senders can be
  used from any thread.
- [`App.waitEvent()`](api:App.waitEvent) is one turn of the event loop (Rust's `app.wait()`). It
  returns false once no window is shown, after `App.quit()`, or after macOS Quit (Cmd-Q). `wait` would clash with `Object.wait`, hence the name.
- `r.recv()` returns an `Option` and doesn't block.

This style keeps all the logic in one place, and it is how worker threads talk to the GUI.
[Timers and threads](tutorial-timers-threads.md) picks it up again.

## Low-level events: `handle`

[`handle`](api:Widget.handle) installs a function `(widget, event) => Boolean`. It sees every event the
widget receives. Return `true` if you used the event. From fltk-rs's `pong`
([rs/Pong.scala](../../examples/upstream/src/main/scala/rs/Pong.scala)):

```scala
wind.handle { (_, ev) =>
  ev match
    case Event.Focus => true // to get KeyDown events
    case Event.KeyDown =>
      App.eventKey match
        case Key.Left | `KeyA`  => paddlePos -= 30; true
        case Key.Right | `KeyD` => paddlePos += 30; true
        case _                  => false
    case Event.Move =>
      paddlePos = App.eventX - 80 // mouse x relative to the paddle's centre
      true
    case _ => false
}
```

`KeyA` and `KeyD` are `Key.fromChar('a')` and `Key.fromChar('d')`. The return value matters.
**FLTK only sends some events to widgets that accepted an earlier one**:

| To receive | First return `true` for |
|---|---|
| `Event.Drag`, `Event.Released` | `Event.Push` |
| `Event.KeyDown` (keyboard focus) | `Event.Focus` |
| `Event.Move` inside the widget | `Event.Enter` |

The event details are on `App`, valid while the event is handled: [`eventX`](api:App.eventX),
[`eventY`](api:App.eventY), [`eventButton`](api:App.eventButton) (1 = left, 2 = middle, 3 = right),
[`eventKey`](api:App.eventKey), [`eventText`](api:App.eventText), [`eventClicks`](api:App.eventClicks),
[`eventShift`](api:App.eventShift), [`eventCtrl`](api:App.eventCtrl), [`eventCommand`](api:App.eventCommand),
[`belowMouse`](api:App.belowMouse). [`Event`](api:Event) has every event type, with FLTK's
numbers. An event without a name (cfltk sends event 28 after a resize, see
[Findings §1.6](../FINDINGS.md#16-synthetic-event-28-on-window-resize-cfltk-quirk)) passes through
as a plain `Event` value. Always end a `match` with `case _ => false`.

### Before or after the widget's own handling?

By default the widget's own C++ `handle()` runs first, then your hook. cfltk (the C layer, not FLTK)
ORs the two results together. With [`superHandleFirst(false)`](api:Widget.superHandleFirst), your hook runs first, and the
widget's own handling runs only if the hook returns `false`. This is how a C++ subclass that overrides
`handle()` behaves. FLTK's `draggable-group` example needs this, because its group must see right-button
drags before `Fl_Group` passes them to the children
([fltkexamples/DraggableGroup.scala](../../examples/upstream/src/main/scala/fltkexamples/DraggableGroup.scala)):

```scala
g.superHandleFirst(false) // the hook first; Fl_Group::handle only if it returns false
g.handle((_, e) => handle(e, App.eventX, App.eventY, App.eventButton, App.belowMouse))
```

[`clearHandle()`](api:Widget.clearHandle) removes the hook. [`handleEvent(e)`](api:Widget.handleEvent)
sends an event to the widget as if FLTK had dispatched it. Tests use it.

> [!NOTE]
> `handle`, `draw` and `resizeCallback` only work on widgets you created from Scala. Widgets FLTK
> created itself, like a scroll's scrollbars or the parts of an `InputChoice`, refuse them with
> `UnsupportedOperationException`. cfltk would cast them to a class they aren't. See
> [Findings §8.2](../FINDINGS.md#82-cfltk-hooks-on-fltk-created-widgets-corrupt-memory-cfltk-design).

## Other hooks

- [`resizeCallback((w, x, y, width, height) => ...)`](api:Widget.resizeCallback) runs after the widget
  moves or is resized.
- [`onDelete(() => ...)`](api:Widget.onDelete) runs when the C++ widget is deleted, whether you deleted
  it, its parent did, or FLTK did.
- [`draw`](api:Widget.draw) adds custom drawing. See [Drawing and custom widgets](tutorial-drawing.md).

## In the fp layer

In `fltk-effect` callbacks and events are fs2 streams:
[`callbacks`](api:effect.Widget.callbacks) and [`events`](api:effect.Widget.events) on an effect
`Widget`, plus helpers such as `clicks`, `changes` and `closeRequests`. The effect layer owns the
widget's callback and `handle` hook while you subscribe, so don't set them yourself on the same
widget. See [The fp layer](tutorial-fp.md).
