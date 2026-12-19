# A first window

This chapter builds a window with a few widgets and runs it. It uses `fltk-core`, the package `fltk`.

## The smallest program

FLTK's own `test/hello.cxx`, ported
([fltktest/Hello.scala](../../examples/upstream/src/main/scala/fltktest/Hello.scala)):

```scala
import fltk.*

val window = Window(340, 180, "hello")
val box = Frame(20, 40, 300, 100, "Hello, World!")
box.box = BoxType.UpBox
box.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
box.labelSize = 36
box.labelType = LabelType.Shadow
window.end()
window.show()
App.run()
```

Run it with `sbt "upstream/run fltktest/hello"`.

![fltktest/hello](../screenshots/fltktest_hello.png)

The program does five things:

1. **`Window(340, 180, "hello")`** creates a top-level window, 340×180, and lets the OS place it.
   `Window` is an alias for [`DoubleWindow`](api:DoubleWindow) (double-buffered), as in fltk-rs.
2. **`Frame(...)`** creates FLTK's `Fl_Box`: a widget that only draws a box and a label. fltk-rs calls
   it `Frame` too. Every widget is created with `(x, y, w, h, label)`. Inside a window, coordinates are
   relative to the window's top-left corner.
3. **`box.box = ...`**, **`labelFont`**, **`labelSize`**, **`labelType`** are Scala properties. Each
   getter has a setter `xxx_=`. They match FLTK's `box()`, `labelfont()`, `labelsize()`,
   `labeltype()`. See [`Widget`](api:Widget) for the full list.
4. **`window.end()`** closes the window as a container. A new window or group is the *current group*,
   and every widget created while it is current is added to it, until `end()`. FLTK C++ and fltk-rs
   work the same way.
5. **`window.show()`** then **`App.run()`**: show the window and run the event loop.
   [`App.run`](api:App.run) returns when the last window is closed or hidden, after `App.quit()`, or
   after macOS Quit (Cmd-Q).

There is no explicit initialisation. The first fltk call, here the `Window` constructor, runs
[`App.init`](api:App.init). It initialises FLTK, and the calling thread becomes the *GUI thread*.
From then on every fltk-core call checks that it runs on that thread. On macOS it must be the main
thread. [Threads and the event loop](concepts-threading.md) explains the rule.

## Widgets live in groups

FLTK owns the widgets. A window owns its children, and deleting it (or closing the program) deletes
them. The Scala values `window` and `box` are *handles* to C++ objects. You don't need to keep them
for the widgets to stay alive. If you do keep one and the C++ widget is deleted, using the handle
throws a `WidgetDeletedException` instead of crashing. See [Ownership and deletion](concepts-ownership.md).

If you forget `end()`, the next widget you create still goes into that window. To build a window's
contents in one block, use [`within`](api:GroupExt.within). It makes the group current, runs the block,
then calls `end()`.

## Builder style

fltk-rs has a builder style: `Frame::default().with_size(...).with_label(...)`. The same exists here.
`X()` with no arguments creates a zero-sized widget, and the `withXxx` methods set it up and return it.
This is the start of fltk-rs's `counter` example
([rs/Counter.scala](../../examples/upstream/src/main/scala/rs/Counter.scala)):

```scala
App.setScheme(Scheme.Gtk)
App.background(0x62, 0x00, 0xee)
App.setVisibleFocus(false)
var count = 0

val wind = Window().withSize(160, 200).withLabel("Counter")
val flex = Flex.defaultFill().column()
flex.setMargins(30, 40, 30, 40)
flex.setPad(10)
val butInc = Button().withLabel("+")
val frame = Frame().withLabel(count.toString)
val butDec = Button().withLabel("-")
flex.end()
wind.end()
wind.show()
```

The builder helpers are on every widget: [`withSize`](api:Widget.withSize), [`withLabel`](api:Widget.withLabel),
[`withPos`](api:Widget.withPos), [`withAlign`](api:Widget.withAlign), [`withType`](api:Widget.withType),
[`centerOf`](api:Widget.centerOf), [`belowOf`](api:Widget.belowOf), [`rightOf`](api:Widget.rightOf),
[`sizeOfParent`](api:Widget.sizeOfParent). `X.defaultFill()` creates a widget that fills the current
group, like Rust's `default_fill()`. A [`Flex`](api:Flex) lays out its children in a row or a column.
The [layouts chapter](tutorial-layouts.md) covers it.

## Looks: colours, boxes, schemes

The rest of the counter example sets its looks:

```scala
wind.color = Color.White
butInc.color = Color.fromHex(0x304ffe)
butInc.selectionColor = Color.Green
butInc.labelSize = 20
butInc.box = BoxType.FlatBox
butInc.labelColor = Color.White
```

- [`Color`](api:Color) is an opaque `Int`. Its constants are FLTK's colour indices (`Color.Red`,
  `Color.White`, ...). `Color.fromHex(0xRRGGBB)` and `Color.rgb(r, g, b)` make 24-bit colours.
- [`BoxType`](api:BoxType) is the frame or background style: FLTK's `Fl_Boxtype` (`UpBox`, `FlatBox`, ...).
  FLTK calls the property `box()`, and fltk-rs calls it `frame()`.
- A [`Scheme`](api:Scheme) sets the overall look: `Base`, `Gtk`, `Gleam`, `Plastic`, `Oxy`. Set it
  with [`App.setScheme`](api:App.setScheme) before showing windows.
- [`App.background`](api:App.background) changes the default background colour of every widget.

![rs/counter](../screenshots/rs_counter.png)

## Making a window resizable

By default the user can't resize a window. To allow it, give the window a *resizable* child:
[`resizable(w)`](api:GroupExt.resizable). When the window grows, that child grows with it, and the
others move or stay as FLTK's resize rules say. From go-fltk's grid example
([go/Grid.scala](../../examples/upstream/src/main/scala/go/Grid.scala)):

```scala
val win = Window(320, 180, "")
grid = fltk.Grid(0, 0, win.w, win.h)
// ... buttons placed in the grid ...
grid.end()
win.end()
win.resizable(grid)
win.show()
App.run()
```

`win.resizable(win)` makes everything in the window scale with it. FLTK's resize rules have their
own ported tests in [fltktest](../../examples/upstream/src/main/scala/fltktest): `resize_example1` to
`resize_example5c` and `resize_rule`.

## Closing the window

When the user clicks the close button, FLTK runs the window's *callback*. The default callback hides
the window, and `App.run()` returns once no window is shown. To ask first, or to quit the whole
program, set your own callback. FLTK also runs a window's callback when Escape is pressed, so check
which event triggered it. From [rs/Spreadsheet.scala](../../examples/upstream/src/main/scala/rs/Spreadsheet.scala):

```scala
wind.setCallback { _ =>
  if App.event == Event.Close then App.quit() // Close only when the close button is clicked
}
```

[`App.event`](api:App.event) is the event being handled now. [`App.quit`](api:App.quit) makes
`App.run()` return even if windows are still shown. [Callbacks and events](tutorial-callbacks.md)
covers callbacks in general.

## A complete program

The [plain](../../examples/plain/src/main/scala/Plain.scala) example is a standalone program with a
`main`. It has an input, a label, two buttons and a confirm dialog:

```scala
import fltk.*

object Plain:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)

    val win   = Window(340, 200, "Plain FLTK: callbacks + mutable state")
    val name  = Input(110, 20, 200, 30, "Your name:")
    val label = Frame(10, 60, 320, 60, "Nobody greeted yet")
    val greet = Button(60, 140, 100, 40, "Greet")
    val quit  = Button(180, 140, 100, 40, "Quit")
    win.end()
    label.labelSize = 18

    var greetings = 0

    greet.setCallback { _ =>
      greetings += 1
      val who = if name.value.isBlank then "stranger" else name.value.trim
      label.label = s"Hello, $who! (#$greetings)"
    }

    quit.setCallback { _ =>
      if Dialog.choice("Really quit?", "No", "Yes") == 1 then win.hide()
    }

    win.show()
    App.run() // returns when the last window is closed/hidden
```

The listing above leaves out a few lines of the source. Run it with `sbt plain/run`. An [`Input`](api:Input) shows its label on its left by default, which is
why it starts at x = 110. The [next chapter](tutorial-callbacks.md) explains the callbacks.
