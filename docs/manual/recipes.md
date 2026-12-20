# Recipes

Short answers to "how do I...?", each taken from a working example. The complete small programs
below are whole files you can copy. The other snippets are excerpts: follow the link for the whole
program, which also has a `selfTest` showing what the code is expected to do. In excerpts, a name
assigned without `val` (`button = Button(...)`) is a field of the example object, so its `selfTest`
can reach it; in your own code write `val button = Button(...)`. Every example is described in the [examples catalog](../EXAMPLES.md), and most have an fp
version in `examples/fp` ([fp and core side by side](../FP-VS-CORE.md)).

Snippets use `import fltk.*` unless they say otherwise.

## Complete small programs

Each of these is a whole, standalone program in `examples/learn/src/main/scala/recipes/`: one file
that uses only fltk-core, with no test code or helpers from this repository, so you can copy it into
your own project. Run one with `examples/learn/run.sh recipes.ClickCounter`. The code below is copied
from those files by `tools/gen-book.py`, which refuses to build the manual if the two differ. A check
in `examples/upstream/src/main/scala/learn/recipes/` drives each program from outside (it finds the
widgets, presses the buttons and checks the result): `examples/upstream/smoke.sh learn/recipes`.

### A button that does something

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ClickCounter.scala -->
```scala
package recipes

import fltk.*

/** A window with a button that counts its clicks. */
object ClickCounter:
  def main(args: Array[String]): Unit =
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

![The click counter after three clicks](../screenshots/learn_recipes_click_counter.png)

The window is created first, so it becomes the *current group* and the frame and the button go
inside it, until `window.end()`. `setCallback` gives the button a function to run on each click; the
function changes the frame's label, and FLTK redraws it. `var clicks` is ordinary Scala state that the
function closes over.

### A window that opens maximized

<!-- snippet: ../../examples/learn/src/main/scala/recipes/MaximizedWindow.scala -->
```scala
package recipes

import fltk.*

/** A window that opens maximized, with a button to restore or maximize it again.
  * FLTK's maximize() does nothing unless the window is shown, top-level,
  * resizable and not fullscreen.
  */
object MaximizedWindow:
  def main(args: Array[String]): Unit =
    val window = Window(400, 300, "Maximized")
    val toggle = Button(130, 130, 140, 40, "Restore")
    window.end()
    window.resizable(toggle) // maximize() needs a resizable window; the button grows with it

    toggle.setCallback { _ =>
      if window.maximizeActive then
        window.unMaximize()
        toggle.label = "Maximize"
      else
        window.maximize()
        toggle.label = "Restore"
    }

    window.show() // maximize() does nothing before show()
    window.maximize()
    App.run()
```

![The maximized window](../screenshots/learn_recipes_maximized_window.png)

FLTK's `maximize()` quietly does nothing unless the window is already shown, is top-level, is
resizable and isn't fullscreen (`Fl_Window::maximize` in `src/Fl_Window.cxx`). So make it resizable
(here: the button is the part that grows) and call `maximize()` after `show()`.
`maximizeActive` tells you the current state; `unMaximize()` restores the earlier size. For the whole
screen without decorations, use `fullscreen(true)` instead.

### A calculator

<!-- snippet: ../../examples/learn/src/main/scala/recipes/Calculator.scala -->
```scala
package recipes

import java.math.MathContext

import fltk.*

/** What a pocket calculator remembers: the number shown, the number before the
  * operator, the operator, whether the next digit starts a new number
  * (`fresh`), and whether a number was entered since the operator (`typed`).
  * Plain data: the widgets only show it.
  */
final case class Calc(display: String = "0", left: Option[BigDecimal] = None, op: Option[Char] = None,
                      fresh: Boolean = true, typed: Boolean = false):
  def press(key: Char): Calc = key match
    case d if d.isDigit =>
      val shown = if fresh || display == "0" then d.toString else if display == "-0" then s"-$d" else display + d
      copy(display = shown, fresh = false, typed = true)
    case '.' => if fresh then copy(display = "0.", fresh = false, typed = true)
                else if display.contains('.') then this else copy(display = display + ".")
    case 'c' => Calc()
    case '±' => // before a number is typed: start a negative one; otherwise negate what's shown
      if (op.isDefined && !typed) || (fresh && display == "0") then copy(display = "-0", fresh = false, typed = true)
      else copy(display = if display.startsWith("-") then display.tail else s"-$display")
    case '%' => copy(display = Calc.show(value / 100), fresh = true, typed = true)
    case '=' => left.zip(op).fold(this) { (l, o) => Calc(Calc.compute(l, o, value)) }
    case o   => // + - × ÷: finish the pending operation first, as pocket calculators do
      if display == "Error" then Calc().press(o)
      else
        val shown = left.zip(op).filter(_ => typed).fold(display)((l, p) => Calc.compute(l, p, value))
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

/** A four-function calculator: a Grid of buttons over a display, each button
  * with a keyboard shortcut, and the arithmetic in a separate, plain model
  * (Calc) that can be tested without a window.
  */
object Calculator:
  def main(args: Array[String]): Unit =
    val layout = List(
      "c±%÷",
      "789×",
      "456-",
      "123+",
      "0.=",
    )
    val window = Window(260, 330, "Calculator")
    val grid   = Grid(0, 0, 260, 330)
    grid.setLayout(rows = 6, cols = 4, margin = 10, gap = 6)

    val display = Frame()
    display.box = BoxType.DownBox
    display.color = Color.White
    display.labelSize = 28
    display.align = Align.Right | Align.Inside
    grid.setWidget(display, 0 to 0, 0 to 3) // row 0, columns 0 to 3

    var state = Calc()
    for (row, r) <- layout.zipWithIndex; (key, c) <- row.zipWithIndex do
      val button = Button()
      button.label = key match { case 'c' => "C"; case '-' => "−"; case other => other.toString }
      button.labelSize = 18
      button.shortcut = key match // the key that presses it
        case '×' => Shortcut('*')
        case '÷' => Shortcut('/')
        case '=' => Shortcut('=')
        case '±' => Shortcut.None
        case k   => Shortcut(k)
      button.setCallback { _ =>
        state = state.press(key)
        display.label = state.display
      }
      if key == '0' then grid.setWidget(button, r + 1 to r + 1, 0 to 1) // "0" is two columns wide
      else grid.setWidget(button, r + 1, if r == 4 then c + 1 else c)
    grid.end()
    display.label = state.display

    window.end()
    window.resizable(grid)
    window.show()
    App.run()
```

![The calculator](../screenshots/learn_recipes_calculator.png)

- The arithmetic (`Calc`) is plain data and a function, so it can be tested without any window.
- `grid.setLayout(rows, cols, margin, gap)` fixes the grid's shape; `setWidget(w, row, col)` places a
  child in a cell, and `setWidget(w, rows, cols)` over several.
- `button.shortcut = Shortcut('7')` makes the key press the button wherever the focus is.
- `window.resizable(grid)` lets the window grow; the grid shares the new space between its cells.

### A form with Save, Reset, Defaults and Back

<!-- snippet: ../../examples/learn/src/main/scala/recipes/SettingsForm.scala -->
```scala
package recipes

import fltk.*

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

/** A settings form with the four usual buttons: Save (checks the fields
  * first), Reset (back to the last saved values), Defaults, and Back (asks
  * before throwing away unsaved changes). Save and Reset are only active
  * while there are unsaved changes.
  */
object SettingsForm:
  def main(args: Array[String]): Unit =
    val window = Window(440, 300, "Profile")
    val column = Flex(0, 0, 440, 300).column()
    column.setMargin(12)
    column.setPad(8)

    // One labelled row: a caption on the left, the field filling the rest.
    def field[W <: Widget](caption: String)(make: => W): W =
      val row   = Flex.row()
      val label = Frame()
      label.label = caption
      label.align = Align.Right | Align.Inside
      row.fixed(label, 80)
      val w = make
      row.end()
      column.fixed(row, 30)
      w

    val name    = field("Name")(Input())
    val email   = field("Email")(Input())
    val age     = field("Age")(Spinner())
    val country = field("Country")(Choice())
    val news    = field("")(CheckButton())
    news.label = "Send me the newsletter"
    age.setRange(0, 130)
    age.step = 1
    country.addChoice(Profile.countries.mkString("|"))

    val status = Frame() // takes the free space between the fields and the buttons
    status.align = Align.Left | Align.Inside

    val buttons = Flex.row()
    val back     = Button(); back.label = "Back"
    Frame()                 // a spacer: pushes the other three to the right
    val defaults = Button(); defaults.label = "Defaults"
    val reset    = Button(); reset.label = "Reset"
    val save     = ReturnButton(); save.label = "Save" // Enter presses it
    for b <- List(back, defaults, reset, save) do buttons.fixed(b, 80)
    buttons.end()
    column.fixed(buttons, 30)
    column.end()
    window.end()
    window.resizable(column)

    // Widgets <-> data
    def current = Profile(name.value, email.value, age.value.toInt, country.choice.getOrElse(""), news.isChecked)
    def show(p: Profile): Unit =
      name.value = p.name
      email.value = p.email
      age.value = p.age
      country.value = Profile.countries.indexOf(p.country)
      news.setChecked(p.newsletter)

    var saved = Profile.defaults
    def refresh(): Unit = // Save and Reset only make sense with unsaved changes
      val changed = current != saved
      for b <- List(save, reset) do if changed then b.activate() else b.deactivate()
    def tell(text: String, color: Color): Unit =
      status.label = text
      status.labelColor = color

    for w <- List(name, email) do w.when = CallbackTrigger.Changed // on every keystroke
    for w <- List(name, email, age, country, news) do w.setCallback(_ => { tell("", Color.Foreground); refresh() })

    save.setCallback { _ =>
      current.problems match
        case Nil =>
          saved = current
          tell("Saved.", Color.DarkGreen)
        case problems => tell(problems.mkString(" "), Color.DarkRed)
      refresh()
    }
    reset.setCallback { _ => show(saved); tell("Back to the saved values.", Color.Foreground); refresh() }
    defaults.setCallback { _ => show(Profile.defaults); tell("Defaults (not saved yet).", Color.Foreground); refresh() }

    def leave(): Unit =
      val discard = current == saved || Dialog.choice("Discard your changes?", "Keep editing", "Discard") == 1
      if discard then window.hide()
    back.setCallback(_ => leave())
    window.setCallback(_ => leave()) // the window's close button and Esc, too

    show(saved)
    refresh()
    window.show()
    App.run()
```

![The settings form after Reset](../screenshots/learn_recipes_settings_form.png)

- **Layout.** A column of fixed-height rows (`column.fixed(row, 30)`); the status `Frame` is the
  only child without a fixed size, so it takes the free space. In the button row, an empty `Frame`
  does the same and pushes the last three buttons to the right.
- **Widgets and data.** `current` reads the widgets into a `Profile`, `show` writes one into them.
  Comparing `current` with `saved` is all the "unsaved changes" logic there is.
- **When callbacks run.** An `Input`'s callback runs when it loses focus after a change (Enter goes
  to the `ReturnButton`, which is how Enter saves);
  `when = CallbackTrigger.Changed` makes it run on every keystroke, so Save turns active at once.
- **The four buttons.** Save checks first and saves only valid data. Reset shows the saved values,
  Defaults shows the defaults without saving them. Back, the window's close button and Esc all go
  through `leave()`, which asks before discarding changes. `ReturnButton` is a button that Enter
  presses.

## Windows and layout

### A window with a button that changes a label

```scala
val wind = Window(100, 100, 400, 300, "Hello from rust")
val frame = Frame(0, 0, 400, 200, "")
val button = Button(160, 210, 80, 40, "Click me!")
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
val grid = Grid(5, 5, 470, 190)
grid.setLayout(6, 6, 2, 2) // 6 rows, 6 columns, margin 2, gap 2
// ...
val i1 = Input(0, 0, 150, 30, "Username:")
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
  else if Dialog.choice2("Are you sure you want to exit without saving?", "&Yes", "&No").contains(0) then App.quit()
```

Use `choice2`, not `choice`, when button 0 does something you can't undo: Esc or closing the
question counts as button 0 with `choice` (here "Yes", quitting without saving), while `choice2`
gives `None`.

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
the button clicked; Esc or closing the dialog counts as button 0), `choice2` (`None` when the dialog
is closed), `input` and `password` (return `Option[String]`).

```scala
if Dialog.choice2("Are you sure you want to clear the buffer?", "&Yes", "&No").contains(0) then
```

`choice2` here because button 0 is the destructive answer: with `choice`, Esc would clear the buffer.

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
val ed = TextEditor()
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
val buf = TextBuffer()
val sbuf = TextBuffer()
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
val hold = HoldBrowser(10, 10, win.w - 20, 80, "Hold")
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
val framebuf = PixelBuffer(Width * Height * 4)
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
val prefs = Preferences.fromPath(dir, "myfltk.org", "tempapp")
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
