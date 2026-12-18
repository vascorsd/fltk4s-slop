# Recipes

Short answers to "how do I...?", each taken from a working example. The snippets are excerpts:
follow the link for the whole program, which also has a `selfTest` showing what the code is expected
to do. Every example is described in the [examples catalog](../EXAMPLES.md), and most have an fp
version in `examples/fp` ([fp and core side by side](../FP-VS-CORE.md)).

Snippets use `import fltk.*` unless they say otherwise.

## Complete small programs

Each of these is a whole program in `examples/upstream/src/main/scala/recipes/`. The code below is
copied from it by `tools/gen-book.py`, which refuses to build the manual if the two differ, so what
you read compiles and passes the program's self-test (`examples/upstream/smoke.sh recipes`).

### A button that does something

<!-- snippet: ../../examples/upstream/src/main/scala/recipes/ClickCounter.scala#ui -->
```scala
val window = Window(300, 140, "A button")
val status = Frame(20, 20, 260, 40, "Not clicked yet")
val button = Button(100, 80, 100, 34, "Click me")
window.end()

var clicks = 0
button.setCallback { _ =>
  clicks += 1
  status.label = s"Clicked $clicks time${if clicks == 1 then "" else "s"}"
}

window.show()
App.run()
```

FLTK's `maximize()` quietly does nothing unless the window is already shown, is top-level, is
resizable and isn't fullscreen (`Fl_Window::maximize` in `src/Fl_Window.cxx`). So make it resizable
(here: the button is the part that grows) and call `maximize()` after `show()`.
`maximizeActive` tells you the current state; `unMaximize()` restores the earlier size. For the whole
screen without decorations, use `fullscreen(true)` instead.

From [recipes/MaximizedWindow.scala](../../examples/upstream/src/main/scala/recipes/MaximizedWindow.scala).

### A calculator

The arithmetic is plain data and a function, so it can be tested without any window:

<!-- snippet: ../../examples/upstream/src/main/scala/recipes/Calculator.scala#model -->
```scala
/** What a pocket calculator remembers: the number shown, the number before the
  * operator, the operator, and whether the next digit starts a new number.
  * Plain data: the widgets only show it.
  */
final case class Calc(display: String = "0", left: Option[BigDecimal] = None, op: Option[Char] = None,
                      fresh: Boolean = true):
  def press(key: Char): Calc = key match
    case d if d.isDigit => copy(display = if fresh || display == "0" then d.toString else display + d, fresh = false)
    case '.'            => if fresh then copy(display = "0.", fresh = false)
                           else if display.contains('.') then this else copy(display = display + ".")
    case 'c'            => Calc()
    case '±'            => copy(display = Calc.show(-value))
    case '%'            => copy(display = Calc.show(value / 100))
    case '='            => left.zip(op).fold(this) { (l, o) => Calc(Calc.compute(l, o, value)) }
    case o              => // + - × ÷: finish the pending operation first, as pocket calculators do
      val shown = left.zip(op).filterNot(_ => fresh).fold(display)((l, p) => Calc.compute(l, p, value))
      Calc(shown, Calc.parse(shown), Some(o))

  private def value: BigDecimal = Calc.parse(display).getOrElse(BigDecimal(0))

object Calc:
  def parse(s: String): Option[BigDecimal] = s.toDoubleOption.map(_ => BigDecimal(s))
  def show(v: BigDecimal): String =
    val s = v.round(MathContext.DECIMAL64).bigDecimal.stripTrailingZeros.toPlainString
    if s == "-0" then "0" else s
  def compute(l: BigDecimal, op: Char, r: BigDecimal): String = op match
    case '+' => show(l + r)
    case '-' => show(l - r)
    case '×' => show(l * r)
    case '÷' => if r == 0 then "Error" else show(l / r)
    case _   => show(r)
```

- `grid.setLayout(rows, cols, margin, gap)` fixes the grid's shape; `setWidget(w, row, col)` places a
  child in a cell, and `setWidget(w, rows, cols)` over several.
- `button.shortcut = Shortcut('7')` makes the key press the button wherever the focus is.
- `window.resizable(grid)` lets the window grow; the grid shares the new space between its cells.

From [recipes/Calculator.scala](../../examples/upstream/src/main/scala/recipes/Calculator.scala).

### A form with Save, Reset, Defaults and Back

The data the form edits, with its checks:

<!-- snippet: ../../examples/upstream/src/main/scala/recipes/SettingsForm.scala#model -->
```scala
/** What the form edits. Plain data: easy to compare, copy and check. */
final case class Profile(name: String, email: String, age: Int, country: String, newsletter: Boolean):
  def problems: List[String] =
    List(
      Option.when(name.trim.isEmpty)("A name is needed."),
      Option.when(!email.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""))("The email doesn't look right."),
    ).flatten

object Profile:
  val countries = List("Portugal", "Spain", "France", "Germany", "Other")
  val defaults  = Profile("", "", 30, "Portugal", newsletter = false)
```

- **Layout.** A column of fixed-height rows (`column.fixed(row, 30)`); the status `Frame` is the
  only child without a fixed size, so it takes the free space. In the button row, an empty `Frame`
  does the same and pushes the last three buttons to the right.
- **Widgets and data.** `current` reads the widgets into a `Profile`, `show` writes one into them.
  Comparing `current` with `saved` is all the "unsaved changes" logic there is.
- **When callbacks run.** An `Input`'s callback runs when it loses focus or Enter is pressed;
  `when = CallbackTrigger.Changed` makes it run on every keystroke, so Save turns active at once.
- **The four buttons.** Save checks first and saves only valid data. Reset shows the saved values,
  Defaults shows the defaults without saving them. Back, the window's close button and Esc all go
  through `leave()`, which asks before discarding changes. `ReturnButton` is a button that Enter
  presses.

From [recipes/SettingsForm.scala](../../examples/upstream/src/main/scala/recipes/SettingsForm.scala).

## Windows and layout

### A window with a button that changes a label

```scala
val wind = Window(100, 100, 400, 300, "Hello from rust")
frame = Frame(0, 0, 400, 200, "")
button = Button(160, 210, 80, 40, "Click me!")
wind.end()
wind.show()
button.setCallback(_ => frame.label = "Hello World!")
App.run()
```

From [rs/HelloButton.scala](../../examples/upstream/src/main/scala/rs/HelloButton.scala).
See [A first window](tutorial-first-window.md).

### Size and place widgets relative to each other

The builder methods (`withSize`, `withLabel`, `centerOfParent`, `sizeOf`, `belowOf`, `rightOf`) work
on widgets created with `X()`:

```scala
val wind = Window().withSize(400, 300)
val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
```

From [rs/MenuButton.scala](../../examples/upstream/src/main/scala/rs/MenuButton.scala).

### A column that fills the window, with a fixed-size row

```scala
val win = Window().withSize(640, 480)
val col = fltk.Flex.defaultFill().column()
mainPanel(col)
col.end()
win.resizable(col)
```

and inside `mainPanel`, a 200 px high row between two flexible spacers:

```scala
Frame()
mp = fltk.Flex().row()
middlePanel(mp)
mp.end()
Frame()
parent.fixed(mp, 200)
```

From [rs/Flex.scala](../../examples/upstream/src/main/scala/rs/Flex.scala). `Flex(...)` is a row with a
5 px gap, as in fltk-rs. FLTK's `Fl_Flex` is a column with no gap
([Gotchas](gotchas.md#flex-defaults-differ-between-fltk-and-fltk-rs)).

### A grid

```scala
grid = Grid(5, 5, 470, 190)
grid.setLayout(6, 6, 2, 2) // 6 rows, 6 columns, margin 2, gap 2
// ...
i1 = Input(0, 0, 150, 30, "Username:")
grid.setWidget(i1, 2 until 3, 3 until 5, GridAlign.Horizontal)
grid.setRowGap(2, 10) // gap below username
```

From [fltktest/GridLogin.scala](../../examples/upstream/src/main/scala/fltktest/GridLogin.scala).
See [Layouts](tutorial-layouts.md).

### Tabs

```scala
tab = fltk.Tabs.defaultFill()
grp1 = fltk.Flex.defaultFill().withLabel("Tab1\t\t").row()
// ... the first tab's widgets
grp1.end()
grp2 = fltk.Flex.defaultFill().withLabel("Tab2\t\t").row()
grp2.end()
tab.end()
tab.autoLayout()
```

From [rs/Tabs.scala](../../examples/upstream/src/main/scala/rs/Tabs.scala). Each child group of a
`Tabs` is one tab, and its label is the tab's title.

## Events

### Ask before closing a window

The window's callback runs on the close button, Esc and, on macOS, Cmd-Q. Setting one replaces
FLTK's default "hide", so you decide:

```scala
w.setCallback(_ => if App.event == Event.Close then quitCb())
```

with

```scala
private def quitCb(): Unit =
  if State.saved then App.quit()
  else if Dialog.choice("Are you sure you want to exit without saving?", "&Yes", "&No") == 0 then App.quit()
```

From [rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala).
Test: [`regress/window_callback_close`](../EXAMPLES.md#regress-window-callback-close).

### Handle keys in a window

Return true on `Focus` to get key events, and true for the keys you used:

```scala
wind.handle { (_, ev) =>
  ev match
    case Event.Focus => true // to get KeyDown events
    case Event.KeyDown =>
      App.eventKey match
        case Key.Left | `KeyA`  => paddlePos -= 30; true
        case Key.Right | `KeyD` => paddlePos += 30; true
        case _                  => false
```

From [rs/Pong.scala](../../examples/upstream/src/main/scala/rs/Pong.scala) (`KeyA` and `KeyD` are
constants defined there). See [Callbacks and events](tutorial-callbacks.md).

### Draw with the mouse

Take Push and Drag (return true) and draw into an image surface:

```scala
widget.handle { (f, ev) =>
  ev match
    case Event.Push => dot(App.eventX - f.x, App.eventY - f.y); true
    case Event.Drag => lineTo(App.eventX - f.x, App.eventY - f.y); true
    case _          => false
}
```

From [rs/Paint.scala](../../examples/upstream/src/main/scala/rs/Paint.scala). The fp version claims
the events with `subscribeClaimedEvents`
([fp rs/Paint.scala](../../examples/fp/src/main/scala/rs/Paint.scala)).

### Find a widget by id

```scala
Frame().withLabel("0").withId("my_frame")
// elsewhere:
val frame = App.widgetFromId[Frame]("my_frame").get
```

From [rs/WidgetId.scala](../../examples/upstream/src/main/scala/rs/WidgetId.scala). The lookup checks
the type: asking for a `Button` with a frame's id gives `None`.

## Menus

### A menu bar with shortcuts

```scala
m.add("&File/&New...\t", Shortcut.Ctrl + Key.fromChar('n'))(menuCb)
m.add("&File/&Open...\t", Shortcut.Ctrl + Key.fromChar('o'))(menuCb)
m.add("&File/Save &as...\t", Shortcut.Ctrl + Key.fromChar('w'), MenuFlag.MenuDivider)(menuCb)
val idx = m.add("&File/&Quit\t", Shortcut.Ctrl + Key.fromChar('q'))(menuCb)
m.at(idx).get.labelColor = Color.Red
```

From [rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala), where `m` is a
`SysMenuBar` (on macOS, the system menu bar). `/` separates submenus and `&` marks the shortcut
letter. See [Menus](tutorial-menus.md).

The example keeps fltk-rs's `Ctrl`. For the platform's convention (Cmd on macOS, Ctrl elsewhere),
use [`Shortcut.Command`](api:ShortcutExtras.Command), FLTK's `FL_COMMAND`:
`Shortcut.Command + Key.fromChar('s')` is Cmd-S on a Mac
([`regress/shortcut_command`](../EXAMPLES.md) checks it against FLTK's own value).

### A right-click popup menu

```scala
menu = fltk.MenuButton()
  .sizeOf(frame)
  .centerOf(frame)
  .withType(MenuButtonType.Popup3.code)
menu.addChoice("1st menu item\t|2nd menu item\t|3rd menu item\t")
menu.setCallback { m => picked += m.choice; println(m.choice) }
```

From [rs/MenuButton.scala](../../examples/upstream/src/main/scala/rs/MenuButton.scala). A `Popup3`
menu button is invisible and opens on a right click over its area.

## Dialogs

### Message, question, input

[`Dialog`](api:Dialog) has the FLTK message boxes: `message`, `alert`, `choice` (returns the index of
the button clicked), `input` and `password` (return `Option[String]`).

```scala
if Dialog.choice("Are you sure you want to clear the buffer?", "&Yes", "&No") == 0 then
```

From [rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala). See
[Dialogs](tutorial-dialogs.md).

### Pick a file

```scala
val nfc = NativeFileChooser(mode)
try
  if mode == FileDialogType.BrowseSaveFile then nfc.setOption(FileDialogOptions.SaveAsConfirm)
  else if mode == FileDialogType.BrowseFile then
    nfc.setOption(FileDialogOptions.NoOptions)
    nfc.filter = "*.{txt,rs,toml}"
  try
    nfc.show() match
      case NativeFileChooser.Result.Picked =>
        nfc.filename.filter(_.nonEmpty) match
          case None       => Dialog.alert("Please specify a file!"); None
          case Some(name) => Some(Paths.get(name))
      case NativeFileChooser.Result.Cancelled => None
  catch case e: IllegalStateException => Console.err.println(e.getMessage); None
finally nfc.close()
```

From [rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala). The chooser must be
closed.

## Text

### A text editor

```scala
val buf = TextBuffer()
buf.tabDistance = 4
// ...
ed = TextEditor()
ed.setBuffer(buf)
ed.linenumberWidth = 40
ed.textFont = Font.Courier
ed.when = CallbackTrigger.Changed
ed.setCallback(_ => State.saved = false)
```

From [rs/Editor.scala](../../examples/upstream/src/main/scala/rs/Editor.scala). The buffer outlives
the editor: close it only after the editor is gone or detached
([Gotchas](gotchas.md#a-buffer-must-outlive-its-displays)). See [A text editor](tutorial-text-editor.md).

### Colored text

A style buffer holds one letter per byte of text: `'A'` selects the first style entry, `'B'` the
second.

```scala
val entries = List(
  StyleTableEntry(color = Color.Red, font = Font.Helvetica, size = 14),
  StyleTableEntry(color = Color.Blue, font = Font.Helvetica, size = 14)
)
buf = TextBuffer()
sbuf = TextBuffer()
// ...
disp.setBuffer(buf)
disp.setHighlightData(sbuf, entries)
// ...
buf.append("Hello\n")
sbuf.append("A" * "Hello\n".length)
```

From [go/StyledText.scala](../../examples/upstream/src/main/scala/go/StyledText.scala). Set the
styles once per display: cfltk leaks a style table per call
([Findings 6.1](../FINDINGS.md#61-set_highlight_data-leaks-a-style-table-per-call-cfltk-bug)).

### Show user text as a label

`@` and `&` have a meaning in labels. Escape text you don't control:

```scala
expect(Labels.escape("a@b&c") == "a@@b&&c", Labels.escape("a@b&c"))
```

From [regress/ManualGotchas.scala](../../examples/upstream/src/main/scala/regress/ManualGotchas.scala).

## Lists, tables and trees

### A list to pick from

```scala
hold = HoldBrowser(10, 10, win.w - 20, 80, "Hold")
hold.setCallback(holdBrowserCallback) // callback for hold browser
// Add some items
Seq("One", "Two", "Three", "Four").foreach(hold.add)
// Preselect first item "One"
hold.select(1)
```

and in the callback, `brow.value` is the picked line and `brow.text(line)` its text. Lines start at 1.
From [fltkexamples/BrowserSimple.scala](../../examples/upstream/src/main/scala/fltkexamples/BrowserSimple.scala).

### A table drawn cell by cell

```scala
table.rows = 30
table.rowHeader = true
table.cols = 26
table.colHeader = true
table.setColWidthAll(80)
table.end()
// ...
table.drawCell { (t, ctx, row, col, x, y, w, h) =>
  ctx match
    case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
    case TableContext.ColHeader => drawHeader(s"${(col + 65).toChar}", x, y, w, h) // Column titles
    case TableContext.RowHeader => drawHeader(s"${row + 1}", x, y, w, h)          // Row titles
    case TableContext.Cell      => drawData(s"${row + col}", x, y, w, h, t.isSelected(row, col)) // Data in cells
    case _                      => ()
}
```

From [rs/Table.scala](../../examples/upstream/src/main/scala/rs/Table.scala) (one line that counts
draws is left out).

### A tree

```scala
tree2 = fltk.Tree(205, 10, 190, 240, "")
tree2.selectMode = TreeSelect.Multi
tree2.add("First")
tree2.add("First/1st")
tree2.add("First/2nd/3rd")
tree2.add("Second")
```

and later `tree2.selectedItems` and `tree2.itemPathname(item)`. From
[rs/Tree.scala](../../examples/upstream/src/main/scala/rs/Tree.scala). Item handles die with their
item ([Gotchas](gotchas.md#tree-items-die-with-their-tree-position)).

## Drawing and images

### A widget that draws itself

```scala
val d = CustomWidget(x, y, w, h)
d.draw({ d =>
  Draw.setDrawColor(Color.White); Draw.rectf(d.x, d.y, d.w, d.h)
  Draw.setDrawColor(Color.Black)
  val (x1, y1) = (d.x, d.y)
  val (x2, y2) = (d.x + d.w - 1, d.y + d.h - 1)
  Draw.line(x1, y1, x2, y2)
  Draw.line(x1, y2, x2, y1)
}, superDraw = false)
```

From [fltkexamples/HowtoDrawAnX.scala](../../examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala).
See [Drawing and custom widgets](tutorial-drawing.md) and [Drawing and surfaces](concepts-drawing.md).

### Show an image file

```scala
val image = SharedImage.load(harness.Assets("calc.jpg"))
frame.image = Some(image) // a copy: the frame owns it
image.close()
frame.image.get.scale(200, 200, proportional = true, canExpand = true)
```

From [rs/ImageExample.scala](../../examples/upstream/src/main/scala/rs/ImageExample.scala). Set
first, then scale the widget's copy ([Images and pixel buffers](concepts-images.md)).

### An SVG as an image or a window icon

```scala
Using.resource(SvgImage.load(harness.Assets("RustLogo.svg"))) { image1 =>
  image1.scale(200, 200, proportional = true, canExpand = true)
  frame.image = Some(image1) // the frame keeps a copy
}
// ...
Using.resource(SvgImage.fromData(Image2))(icon => wind.setIcon(icon)) // converted to RGB, FLTK keeps a copy
```

From [rs/HelloSvg.scala](../../examples/upstream/src/main/scala/rs/HelloSvg.scala).

### Pixels you compute every frame

```scala
framebuf = PixelBuffer(Width * Height * 4)
Draw.drawRgba(frame, framebuf) // shows the live buffer
frame.onDelete(() => framebuf.close())
App.repeat(0.016) { _ =>
  world.update()
  world.draw(framebuf)
  win.redraw()
}
```

From [rs/Fb.scala](../../examples/upstream/src/main/scala/rs/Fb.scala) (a frame counter is left out).

### Render a widget to an image

```scala
Using.resource(ImageSurface(w, h)) { surf =>
  surf.draw(drawx)
  Using.resource(surf.image()) { img =>
    val px = img.toRgbData
```

From [fltkexamples/HowtoDrawAnX.scala](../../examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala),
which checks the pixels of its own widget this way. The widget doesn't have to be shown.

## Time and threads

### Run something later, or repeatedly

```scala
App.addTimeout(0.01)(_ => fired += 1)
App.repeat(0.01)(t => { repeats += 1; if repeats == 5 then t.cancel() })
```

From [regress/WidgetLifecycle.scala](../../examples/upstream/src/main/scala/regress/WidgetLifecycle.scala).
Both run on the GUI thread and return a `Timeout` you can cancel. See
[Timers and threads](tutorial-timers-threads.md).

### Update the GUI from a worker thread

```scala
App.awakeCallback {
  box.label = s"Hello!\n$n"
  // ...
}
```

`App.awakeCallback` (and `App.execute`) run the block on the GUI thread; any thread may call them.
From [zfltk/ThreadAwake.scala](../../examples/upstream/src/main/scala/zfltk/ThreadAwake.scala).

### Messages from workers through a channel

```scala
val (s, r) = App.channel[Message]()
def work(result: Message, text: String): Unit =
  s.send(Message.Deactivate)
  Thread { () =>
    Thread.sleep(delayMs)
    s.send(result)
    s.send(Message.Msg(text))
    s.send(Message.Activate)
  }.start()
butInc.setCallback(_ => work(Message.Increment, "Incremented"))
// ...
while App.waitEvent() do
  r.recv().foreach { msg =>
```

From [rs/ThreadsWindows.scala](../../examples/upstream/src/main/scala/rs/ThreadsWindows.scala). See
[Threads and the event loop](concepts-threading.md).

## Settings

### Save preferences

```scala
prefs = Preferences.fromPath(dir, "myfltk.org", "tempapp")
val opts = prefs.newGroup("Options")
opts.setInt("winsize", 400)
val size = opts.getInt("winsize", 300)
opts.setString("wintitle", "Hello")
val title = opts.getString("wintitle", "My Window")
```

From [rs/Prefs.scala](../../examples/upstream/src/main/scala/rs/Prefs.scala). The file is written when
the root is closed ([Findings 10](../FINDINGS.md#10-preferences)).

## The fp layer

These use `import fltk.effect.*` inside a `FltkApp`. See [The fp layer](tutorial-fp.md) and
[Rules of the fp layer](concepts-fp-rules.md).

### Button clicks as a stream

```scala
win    <- gui.window(fltk.Window(100, 100, 400, 300, "Hello from rust"))
frame  <- win.frame(0, 0, 400, 200)
button <- win.button(160, 210, 80, 40, "Click me!")
_      <- Resource.eval(win.show)
clicks <- button.subscribeCallbacks(_ => "Hello World!")
```

and then `clicks.through(frame.labels)` sets the label on every click. From the fp
[rs/HelloButton.scala](../../examples/fp/src/main/scala/rs/HelloButton.scala).

### Confirm before quitting, without blocking the app

```scala
val quitConfirmed: IO[Unit] =
  ui.win.closeRequests
    .evalFilter(_ => gui.choice("Quit the demo?", "No", "Yes").map(_ == 1))
    .head
    .compile
    .drain
```

From [Demo.scala](../../examples/demo/src/main/scala/Demo.scala). The dialog is modal, but timers and
other streams keep running while it's open, and cancelling the fiber closes it.

### A text buffer that is closed for you

```scala
buffer <- gui.owned(fltk.TextBuffer())
msgs   <- Emitter[Msg]
win    <- gui.window(WidgetWidth, WidgetHeight, "")
```

From the fp [go/TextEditor.scala](../../examples/fp/src/main/scala/go/TextEditor.scala). Acquired before
the window, so the window, and the editor in it, are released first.
