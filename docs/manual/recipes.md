# Recipes

Short answers to "how do I...?". Most are complete programs: whole files in
`examples/learn/src/main/scala/recipes/` that use only fltk-core, with no test code or helpers from
this repository, so you can copy one into your own project and adapt it. Run one with
`examples/learn/run.sh recipes.ClickCounter`. The code shown is copied from those files by
`tools/gen-book.py`, which refuses to build the manual if the two differ. A check in
`examples/upstream/src/main/scala/learn/recipes/` drives each program from outside (it finds the
widgets, sends clicks and keys, and checks the result), and its last state is the screenshot:
`examples/upstream/smoke.sh learn/recipes`.

The other answers are excerpts from the ported examples: follow the link for the whole program, which
also has a `selfTest` showing what the code is expected to do. In excerpts, a name assigned without
`val` (`button = Button(...)`) is a field of the example object, so its `selfTest` can reach it; in
your own code write `val button = Button(...)`. Every example is described in the
[examples catalog](../EXAMPLES.md), and most have an fp version in `examples/fp`
([fp and core side by side](../FP-VS-CORE.md)).

Snippets use `import fltk.*` unless they say otherwise.

## Find a recipe

- **Complete small programs:** [A button that does something](#a-button-that-does-something) · [A window that opens maximized](#a-window-that-opens-maximized) · [A calculator](#a-calculator) · [A form with Save, Reset, Defaults and Back](#a-form-with-save-reset-defaults-and-back)
- **Windows and layout:** [A window with a button that changes a label](#a-window-with-a-button-that-changes-a-label) · [Size and place widgets relative to each other](#size-and-place-widgets-relative-to-each-other) · [A column that fills the window, with a fixed-size row](#a-column-that-fills-the-window-with-a-fixed-size-row) · [A grid](#a-grid) · [Tabs](#tabs) · [A toolbar and a status bar around the main area](#a-toolbar-and-a-status-bar-around-the-main-area) · [Two panes with a border you can drag](#two-panes-with-a-border-you-can-drag) · [An area that scrolls](#an-area-that-scrolls) · [Pages with Back and Next](#pages-with-back-and-next) · [A splash screen while the program starts](#a-splash-screen-while-the-program-starts)
- **Buttons and input:** [Enter presses OK, Esc presses Cancel](#enter-presses-ok-esc-presses-cancel) · [Check boxes and radio buttons](#check-boxes-and-radio-buttons) · [A button enabled only while the form is valid](#a-button-enabled-only-while-the-form-is-valid) · [React on every keystroke, or only on Enter](#react-on-every-keystroke-or-only-on-enter) · [Fields that only take numbers](#fields-that-only-take-numbers) · [A unit converter (feet to metres)](#a-unit-converter-feet-to-metres) · [Grey hint text in an empty field](#grey-hint-text-in-an-empty-field) · [Keyboard shortcuts on buttons](#keyboard-shortcuts-on-buttons)
- **Events:** [Ask before closing a window](#ask-before-closing-a-window) · [Handle keys in a window](#handle-keys-in-a-window) · [Move something with the arrow keys](#move-something-with-the-arrow-keys) · [Draw with the mouse](#draw-with-the-mouse) · [Find a widget by id](#find-a-widget-by-id) · [Hover effects: a widget that changes under the mouse](#hover-effects-a-widget-that-changes-under-the-mouse)
- **Menus:** [A menu bar with shortcuts, a check item and radio items](#a-menu-bar-with-shortcuts-a-check-item-and-radio-items) · [A menu that opens on a right click](#a-menu-that-opens-on-a-right-click) · [An Open Recent submenu](#an-open-recent-submenu)
- **Dialogs:** [Message, question, input](#message-question-input) · [A dialog of your own, with OK and Cancel](#a-dialog-of-your-own-with-ok-and-cancel) · [Pick a file](#pick-a-file)
- **Text:** [A text editor](#a-text-editor) · [Colored text](#colored-text) · [Show user text as a label](#show-user-text-as-a-label)
- **Lists, tables and trees:** [A list to pick from](#a-list-to-pick-from) · [A to-do list with check boxes](#a-to-do-list-with-check-boxes) · [A list with columns: click for details, double-click to open](#a-list-with-columns-click-for-details-double-click-to-open) · [A table drawn cell by cell](#a-table-drawn-cell-by-cell) · [A table that sorts when a header is clicked](#a-table-that-sorts-when-a-header-is-clicked) · [A table with a million rows](#a-table-with-a-million-rows) · [A tree](#a-tree) · [A tree of folders](#a-tree-of-folders)
- **Drawing and images:** [A widget that draws itself](#a-widget-that-draws-itself) · [A widget that draws a chart](#a-widget-that-draws-a-chart) · [Text that always fits its box](#text-that-always-fits-its-box) · [A grid of cells you can click: the Game of Life](#a-grid-of-cells-you-can-click-the-game-of-life) · [Show an image file](#show-an-image-file) · [An SVG as an image or a window icon](#an-svg-as-an-image-or-a-window-icon) · [Pixels you compute every frame](#pixels-you-compute-every-frame) · [Render a widget to an image](#render-a-widget-to-an-image)
- **Time and threads:** [Run something later, or repeatedly](#run-something-later-or-repeatedly) · [A stopwatch: something that updates on a timer](#a-stopwatch-something-that-updates-on-a-timer) · [Update the GUI from a worker thread](#update-the-gui-from-a-worker-thread) · [Search as you type, once the typing pauses](#search-as-you-type-once-the-typing-pauses) · [A long task with a progress bar and Cancel](#a-long-task-with-a-progress-bar-and-cancel) · [Messages from workers through a channel](#messages-from-workers-through-a-channel)
- **Look and feel:** [A modern look, or a dark theme](#a-modern-look-or-a-dark-theme)
- **Settings:** [Save preferences](#save-preferences)
- **The fp layer:** [Search as you type, once the typing pauses (fp)](#search-as-you-type-once-the-typing-pauses-fp) · [A stopwatch: a timer that runs only while it's needed](#a-stopwatch-a-timer-that-runs-only-while-its-needed) · [Dice: handle a click inside its callback, and run an effect](#dice-handle-a-click-inside-its-callback-and-run-an-effect) · [A list whose rows follow the model (fp)](#a-list-whose-rows-follow-the-model-fp) · [Button clicks as a stream](#button-clicks-as-a-stream) · [Confirm before quitting, without blocking the app](#confirm-before-quitting-without-blocking-the-app) · [A text buffer that is closed for you](#a-text-buffer-that-is-closed-for-you)

## Complete small programs

Four programs to start from: the smallest one that reacts to a click, and three that combine several
of the recipes below.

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

From [rs/HelloButton.scala](../../examples/ports/src/main/scala/rs/HelloButton.scala).
See [A first window](tutorial-first-window.md).

### Size and place widgets relative to each other

The builder methods (`withSize`, `withLabel`, `centerOfParent`, `sizeOf`, `belowOf`, `rightOf`) work
on widgets created with `X()`:

```scala
val wind = Window().withSize(400, 300)
val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
```

From [rs/MenuButton.scala](../../examples/ports/src/main/scala/rs/MenuButton.scala).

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

From [rs/Flex.scala](../../examples/ports/src/main/scala/rs/Flex.scala). `Flex(...)` is a row with a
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

From [fltktest/GridLogin.scala](../../examples/ports/src/main/scala/fltktest/GridLogin.scala).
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

From [rs/Tabs.scala](../../examples/ports/src/main/scala/rs/Tabs.scala). Each child group of a
`Tabs` is one tab, and its label is the tab's title.

### A toolbar and a status bar around the main area

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ToolbarAndStatusBar.scala -->
```scala
package recipes

import fltk.*

/** A toolbar at the top, a status bar at the bottom and the main area taking
  * all the space between: a Flex column where the toolbar and the status bar
  * have fixed heights. When the window is resized, only the main area grows.
  */
object ToolbarAndStatusBar:
  def main(args: Array[String]): Unit =
    val window = Window(480, 320, "Toolbar and status bar")
    val column = Flex(0, 0, 480, 320).column()
    column.setPad(0)

    val toolbar = Flex.row()
    toolbar.box = BoxType.ThinUpBox
    toolbar.setMargin(4)
    def tool(label: String, tip: String): Button =
      val b = Button()
      b.label = label
      b.tooltip = tip
      toolbar.fixed(b, 32)
      b
    val clear   = tool("@filenew", "Clear the text")
    val smaller = tool("A-", "Smaller text")
    val bigger  = tool("A+", "Bigger text")
    Frame() // a spacer: takes the rest of the row, so the buttons stay on the left
    toolbar.end()
    column.fixed(toolbar, 40)

    val editor = MultilineInput()
    editor.value = "Type here."
    editor.textSize = 14

    val status = Frame()
    status.box = BoxType.ThinDownBox
    status.align = Align.Left | Align.Inside
    column.fixed(status, 24)
    column.end()
    window.end()
    window.resizable(column)

    def update(): Unit =
      val words = editor.value.split("\\s+").count(_.nonEmpty)
      status.label = s"$words words, ${editor.value.length} characters, text size ${editor.textSize}"
    def resizeText(by: Int): Unit =
      editor.textSize = (editor.textSize + by).max(8).min(40)
      editor.redraw()
      update()

    editor.when = CallbackTrigger.Changed // on every keystroke
    editor.setCallback(_ => update())
    clear.setCallback { _ => editor.value = ""; update() }
    smaller.setCallback(_ => resizeText(-2))
    bigger.setCallback(_ => resizeText(2))

    update()
    window.show()
    App.run()
```

![An editor with a toolbar above it and a word count below](../screenshots/learn_recipes_toolbar_and_status_bar.png)

The window holds one `Flex` column. The toolbar and the status bar get fixed heights with `fixed`;
the editor has none, so it takes whatever is left, at any window size. The toolbar is itself a
`Flex` row: the buttons have fixed widths and an empty `Frame` after them takes the rest of the row,
which keeps the buttons on the left. A label starting with `@` draws one of FLTK's symbols
(`@filenew` here).

`Flex(...)` is a row with a 5 px gap, as in fltk-rs (FLTK's own `Fl_Flex` is a column with no gap):
`.column()` turns it into a column and `setPad(0)` removes the gap. Changing `textSize` doesn't
redraw the editor, so `resizeText` calls `redraw()` itself.

### Two panes with a border you can drag

<!-- snippet: ../../examples/learn/src/main/scala/recipes/SplitPanes.scala -->
```scala
package recipes

import fltk.*

/** Two panes side by side with a border you can drag to share the space
  * between them (a Tile). Neither pane can be dragged narrower than 120 px,
  * and when the window is resized only the right pane changes width.
  */
object SplitPanes:
  def main(args: Array[String]): Unit =
    val window = Window(520, 300, "Split panes")
    // A Tile's children must cover it exactly: no gaps, no overlaps.
    val tile  = Tile(0, 0, 520, 300)
    val left  = HoldBrowser(0, 0, 180, 300)
    val right = Frame(180, 0, 340, 300, "Drag the border on the left of this pane")
    right.box = BoxType.DownBox
    right.color = Color.Background2
    right.align = Align.Inside | Align.Wrap
    tile.end()
    window.end()

    // Minimum sizes, so a pane can't be dragged away to nothing
    // (maximum width and height: no limit)
    for pane <- List(left, right) do tile.sizeRangeByChild(pane, 120, 50)
    tile.resizable(right)   // takes the change when the window is resized
    window.resizable(tile)
    window.sizeRange(300, 150)

    for folder <- List("Inbox", "Drafts", "Sent", "Archive", "Trash") do left.add(folder)
    left.setCallback { b =>
      b.selectedText.foreach(f => right.label = s"$f: no messages")
    }

    window.show()
    App.run()
```

![A folder list on the left, its contents on the right](../screenshots/learn_recipes_split_panes.png)

A `Tile` lets the user drag the borders between its children. The children must cover the whole tile,
with no gap and no overlap, or dragging goes wrong. `sizeRangeByChild` gives a pane a minimum size,
so it can't be dragged away to nothing; FLTK ignores the maximum for now. With a size range set,
`tile.resizable(right)` makes the right pane take the change when the window is resized, and the
left one keeps its width.

`moveIntersection(oldX, 0, newX, 0)` moves a border from code, as a drag would; a 0 means "not in
that direction".

### An area that scrolls

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ScrollingArea.scala -->
```scala
package recipes

import fltk.*

/** A list of options longer than the window, in a Scroll: the scrollbar
  * appears because the content reaches past the bottom of the Scroll. A button
  * below it scrolls back to the top.
  */
object ScrollingArea:
  def main(args: Array[String]): Unit =
    val window = Window(320, 300, "Scrolling")
    val scroll = Scroll(0, 0, 320, 250)
    scroll.scrollType = ScrollType.Vertical // a vertical scrollbar, only when needed

    // One group for all the content, starting at the Scroll's top-left corner:
    // the Scroll measures its children, and this keeps the margins in the group.
    val content = Group(0, 0, 300, 30 * 30 + 10)
    for i <- 1 to 30 do
      CheckButton(20, 10 + (i - 1) * 30, 260, 25, s"Option $i")
    content.end()
    scroll.end()

    val top = Button(110, 260, 100, 30, "Back to top")
    window.end()
    window.resizable(scroll)

    top.setCallback(_ => scroll.scrollTo(0, 0)) // (0, 0): the content's top-left corner

    window.show()
    App.run()
```

![Options 11 to 18 in view, with a scrollbar](../screenshots/learn_recipes_scrolling_area.png)

A `Scroll` shows a scrollbar when its children reach past its edges, and moves them when the user
scrolls. `ScrollType.Vertical` asks for a vertical scrollbar only, and only when it is needed.
`scrollTo(x, y)` scrolls from code; `xposition` and `yposition` say where it is.

Put the content in one `Group` that starts at the Scroll's top-left corner. The Scroll works out its
position from the top-left-most child each time it draws, so children placed straight in it with a
margin lose that margin after `scrollTo(0, 0)`: the first one ends up against the edge.

### Pages with Back and Next

<!-- snippet: ../../examples/learn/src/main/scala/recipes/WizardPages.scala -->
```scala
package recipes

import fltk.*

/** Pages shown one at a time with Back and Next buttons (a Wizard). Back is
  * greyed out on the first page; on the last one Next becomes Finish.
  */
object WizardPages:
  def main(args: Array[String]): Unit =
    val window = Window(420, 260, "Setup")
    val wizard = Wizard(10, 10, 400, 190)

    // Each page is a group the size of the wizard: the wizard shows one at a time.
    def page[A](title: String)(content: => A): A =
      val group   = Group(10, 10, 400, 190)
      val heading = Frame(30, 25, 360, 30, title)
      heading.labelSize = 18
      heading.align = Align.Left | Align.Inside
      val made = content
      group.end()
      made
    page("Welcome")(Frame(30, 70, 360, 60, "This sets up your profile.\nPress Next to start."))
    val name    = page("Your name")(Input(130, 80, 230, 30, "Name"))
    val summary = page("Done")(Frame(30, 70, 360, 60))
    wizard.end()

    val back = Button(10, 215, 90, 30, "Back")
    val step = Frame(110, 215, 200, 30)
    val next = ReturnButton(320, 215, 90, 30, "Next")
    window.end()

    val last = wizard.childCount - 1
    def update(): Unit =
      val i = wizard.index.getOrElse(0)
      step.label = s"Step ${i + 1} of ${last + 1}"
      if i == 0 then back.deactivate() else back.activate()
      next.label = if i == last then "Finish" else "Next"
      if i == last then
        val who = if name.value.trim.isEmpty then "stranger" else name.value.trim
        summary.label = s"All set. Hello, $who!"

    back.setCallback { _ => wizard.prev(); update() }
    next.setCallback { _ =>
      if wizard.index.contains(last) then window.hide() // Finish
      else { wizard.next(); update() }
    }

    update()
    window.show()
    App.run()
```

![The last page of the wizard](../screenshots/learn_recipes_wizard_pages.png)

A `Wizard` shows one child at a time; each page is a `Group` the size of the wizard. `next()` and
`prev()` move between pages and do nothing past the first or the last one, and `index` says which
page is shown. The buttons are outside the wizard, so they stay put while the pages change.

`update()` keeps everything that depends on the page in one place: the step counter, Back greyed out
on the first page, and Next turning into Finish on the last.

### A splash screen while the program starts

<!-- snippet: ../../examples/learn/src/main/scala/recipes/SplashScreen.scala -->
```scala
package recipes

import fltk.*

/** A splash screen: a borderless window in the middle of the screen while
  * the program starts, then the main window.
  */
object SplashScreen:
  def main(args: Array[String]): Unit =
    val main = Window(400, 260, "My program")
    Frame(0, 0, 400, 260, "The program's window")
    main.end()

    val splash = Window(360, 180, "")
    splash.border = false // before show(): no title bar, no close button
    splash.color = Color.rgb(40, 60, 90)
    val title = Frame(0, 40, 360, 60, "My program")
    title.labelSize = 32
    title.labelColor = Color.White
    val note = Frame(0, 100, 360, 30, "Starting...")
    note.labelColor = Color.rgb(200, 210, 230)
    splash.end()
    splash.centerScreen()
    splash.show()

    // The real start-up work would run here, or on a thread (see "Update
    // the GUI from a worker thread"). Then the main window replaces the
    // splash.
    App.addTimeout(1.5) { _ =>
      main.show()
      splash.hide()
    }
    App.run()
```

![The splash screen: the program's name on a dark blue rectangle](../screenshots/learn_recipes_splash_screen.png)

`border = false`, set before the window is shown, takes away the title bar and the close button: the
window is a plain rectangle, which `centerScreen()` puts in the middle of the screen. The timer stands
in for the start-up work; when that is done, the main window is shown and the splash hidden. Work
that takes long belongs on a thread, so the splash keeps drawing: start it after `splash.show()` and
switch the windows from `App.awake` (see
[Update the GUI from a worker thread](#update-the-gui-from-a-worker-thread)).

## Buttons and input

### Enter presses OK, Esc presses Cancel

<!-- snippet: ../../examples/learn/src/main/scala/recipes/DefaultCancelButtons.scala -->
```scala
package recipes

import fltk.*

/** A form where Enter presses OK and Esc presses Cancel. OK is a
  * ReturnButton, which takes the Enter key; Cancel gets Esc as its shortcut,
  * so Esc no longer closes the window.
  */
object DefaultCancelButtons:
  def main(args: Array[String]): Unit =
    val window = Window(340, 150, "Rename")
    val name   = Input(90, 20, 230, 30, "New name")
    val status = Frame(20, 60, 300, 30, "Type a name, then Enter or Esc.")
    val cancel = Button(120, 100, 95, 34, "Cancel")
    val ok     = ReturnButton(225, 100, 95, 34, "OK")
    window.end()

    cancel.shortcut = Shortcut.key(Key.Escape)
    ok.setCallback(_ => status.label = s"Renamed to ${Labels.escape(name.value)}.")
    cancel.setCallback { _ =>
      name.value = ""
      status.label = "Cancelled."
    }

    window.show()
    App.run()
```

![The rename form after Enter](../screenshots/learn_recipes_default_cancel_buttons.png)

A `ReturnButton` is a button that Enter presses; it draws the return arrow so the user can see that.
Enter reaches it even while the cursor is in a text field, because an `Input` doesn't use Enter
unless its `when` includes `CallbackTrigger.EnterKey`. FLTK then offers the key to every widget as a
shortcut, and the `ReturnButton` takes it.

Esc works the same way, through `shortcut = Shortcut.key(Key.Escape)`. Without that, nobody takes
Esc, and FLTK's fallback runs the window's callback, which closes the window. An inactive button
takes no shortcuts, so a greyed-out OK ignores Enter.

### Check boxes and radio buttons

<!-- snippet: ../../examples/learn/src/main/scala/recipes/PizzaOrder.scala -->
```scala
package recipes

import fltk.*

/** Radio buttons (pick one size) and check boxes (any number of toppings),
  * with a line that sums up the order whenever one of them changes.
  */
object PizzaOrder:
  def main(args: Array[String]): Unit =
    val window = Window(360, 230, "Pizza")

    // Radio buttons turn each other off within their parent group, so each
    // set of radio buttons gets a group of its own.
    val sizeGroup = Group(20, 35, 150, 115, "Size")
    sizeGroup.box = BoxType.EngravedFrame
    val sizes = List("Small", "Medium", "Large").zipWithIndex.map { (s, i) =>
      RadioRoundButton(30, 40 + 35 * i, 130, 30, s)
    }
    sizeGroup.end()

    val toppingGroup = Group(190, 35, 150, 115, "Toppings")
    toppingGroup.box = BoxType.EngravedFrame
    val toppings = List("Cheese", "Mushrooms", "Olives").zipWithIndex.map { (t, i) =>
      CheckButton(200, 40 + 35 * i, 130, 30, t)
    }
    toppingGroup.end()

    val summary = Frame(20, 165, 320, 40)
    window.end()

    def update(): Unit =
      val size   = sizes.find(_.value).fold("")(_.label)
      val chosen = toppings.filter(_.value).map(_.label.toLowerCase) match
        case Nil       => "no toppings"
        case List(one) => one
        case more      => s"${more.init.mkString(", ")} and ${more.last}"
      summary.label = s"$size pizza with $chosen"

    for b <- sizes ++ toppings do b.setCallback(_ => update())
    sizes(1).value = true // Medium to start with
    update()

    window.show()
    App.run()
```

![A large pizza with cheese and olives](../screenshots/learn_recipes_pizza_order.png)

`value` is a button's on/off state, for check boxes and radio buttons alike. When the user picks a
radio button, FLTK turns off the other radio buttons in the same parent group, so each set of radio
buttons needs a `Group` of its own. Check boxes are never turned off that way; here they have a group
only for the frame and the title.

Setting `value = true` from code doesn't turn the others off: only a click or the space bar does.
From code, set the others to `false` yourself. At the start all are off, so setting Medium is enough.
The callbacks run on every click, so the summary is always up to date.

### A button enabled only while the form is valid

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ValidatedForm.scala -->
```scala
package recipes

import fltk.*

/** A form whose button is active only while every field is valid. The
  * fields are checked on every keystroke; a field with a wrong value turns
  * red and a line under the form says what is wrong.
  */
object ValidatedForm:
  def main(args: Array[String]): Unit =
    val window = Window(380, 200, "Sign up")
    val name   = Input(80, 20, 280, 30, "Name")
    val email  = Input(80, 60, 280, 30, "Email")
    val age    = IntInput(80, 100, 70, 30, "Age") // digits only
    val hint   = Frame(20, 150, 220, 34)
    val signUp = ReturnButton(250, 150, 110, 34, "Sign up")
    window.end()
    hint.align = Align.Left | Align.Inside | Align.Wrap

    // Each field, its rule, and what to say when the rule is broken.
    case class Rule(field: InputExt, ok: String => Boolean, problem: String):
      def broken: Boolean = !ok(field.value)
    val rules = List(
      Rule(name, _.trim.nonEmpty, "Please type a name."),
      Rule(email, _.matches("""[^@\s]+@[^@\s]+\.[^@\s]+"""), "That email doesn't look right."),
      Rule(age, _.toIntOption.exists(a => a >= 13 && a <= 120), "The age must be 13 to 120."),
    )
    val wrongColor = Color.rgb(255, 210, 210)

    def validate(): Unit =
      for r <- rules do
        // An empty field isn't shown as wrong: the user hasn't got to it yet.
        r.field.color = if r.broken && r.field.value.nonEmpty then wrongColor else Color.Background2
        r.field.redraw()
      hint.label = rules.find(r => r.broken && r.field.value.nonEmpty).fold("")(_.problem)
      hint.labelColor = Color.DarkRed
      signUp.active = !rules.exists(_.broken) // an inactive button ignores clicks and Enter

    for r <- rules do
      r.field.when = CallbackTrigger.Changed // on every keystroke
      r.field.setCallback(_ => validate())
    signUp.setCallback { _ =>
      hint.label = s"Welcome, ${Labels.escape(name.value.trim)}!"
      hint.labelColor = Color.DarkGreen
    }

    validate()
    window.show()
    App.run()
```

![The sign-up form with a wrong email](../screenshots/learn_recipes_validated_form.png)

Each field calls `validate()` on every keystroke (`when = CallbackTrigger.Changed`). It colours the
wrong fields, writes the first problem under the form, and sets `signUp.active`. An inactive button
is drawn greyed out and ignores clicks and Enter, so there is no need to check again in its callback.

A field is shown red only once something is typed in it: an empty form isn't an error yet, even if
the button stays inactive. `color` is the field's background; call `redraw()` after changing it.
The age field is an `IntInput`, which refuses anything but digits. The messages avoid `@`: in a label,
FLTK draws the text after the last `@` as a symbol (see [Gotchas](gotchas.md#--and--in-labels)).

### React on every keystroke, or only on Enter

<!-- snippet: ../../examples/learn/src/main/scala/recipes/EveryKeyOrEnter.scala -->
```scala
package recipes

import fltk.*

/** When a text field calls back: on every keystroke, only on Enter, or (the
  * default) when the field loses the focus after a change. Each field counts
  * its calls and shows the text it last saw.
  */
object EveryKeyOrEnter:
  def main(args: Array[String]): Unit =
    val window = Window(400, 230, "When inputs call back")
    def field(y: Int, caption: String, trigger: CallbackTrigger): Unit =
      val input = Input(130, y, 250, 30, caption)
      val seen  = Frame(130, y + 32, 250, 24, "no calls yet")
      seen.align = Align.Left | Align.Inside
      input.when = trigger
      var calls = 0
      input.setCallback { in =>
        calls += 1
        seen.label = s"$calls call${if calls == 1 then "" else "s"}: ${Labels.escape(in.value)}"
      }

    field(20, "Every key", CallbackTrigger.Changed)
    field(90, "Only Enter", CallbackTrigger.EnterKey)       // and only if the text changed
    field(160, "Default", CallbackTrigger.Release)          // on leaving the field, if changed
    window.end()

    window.show()
    App.run()
```

![Three fields and their callback counts](../screenshots/learn_recipes_every_key_or_enter.png)

An input's `when` says when its callback runs:

- `CallbackTrigger.Changed`: after every change, typed, deleted or pasted.
- `CallbackTrigger.EnterKey`: on Enter, but only if the text changed since the last call. Use
  `EnterKeyAlways` to be called on every Enter. Enter also selects the text, so typing replaces it.
- `CallbackTrigger.Release`, the default: when the field loses the focus after a change. That is
  why a plain `Input` seems to do nothing while you type.

With `EnterKey` the input uses the Enter key itself, so a `ReturnButton` in the same window doesn't
get it while that field has the focus. Setting `value` from code never runs the callback.

### Fields that only take numbers

<!-- snippet: ../../examples/learn/src/main/scala/recipes/NumberFields.scala -->
```scala
package recipes

import fltk.*

/** Fields for numbers: a spinner with up/down arrows, text fields that take
  * only whole numbers (IntInput) or decimals (FloatInput), and a slider that
  * shows its value. A summary line follows every change.
  */
object NumberFields:
  def main(args: Array[String]): Unit =
    val window  = Window(380, 240, "Print")
    val copies  = Spinner(120, 20, 70, 30, "Copies")
    val from    = IntInput(120, 60, 60, 30, "Pages")
    val to      = IntInput(210, 60, 60, 30, "to")
    val margin  = FloatInput(120, 100, 70, 30, "Margin (cm)")
    val scale   = HorValueSlider(120, 140, 240, 30, "Scale (%)")
    val summary = Frame(20, 185, 340, 40)
    window.end()

    copies.setRange(1, 99)
    copies.step = 1
    copies.value = 1
    from.value = "1"
    to.value = "10"
    margin.value = "2.5"
    scale.align = Align.Left // sliders put their label below by default
    scale.setRange(25, 200)
    scale.step = 5            // values are multiples of 5
    scale.value = 100

    def update(): Unit =
      summary.label = (from.value.toIntOption, to.value.toIntOption, margin.value.toDoubleOption) match
        case (Some(first), Some(last), Some(cm)) if 1 <= first && first <= last && cm >= 0 =>
          val sheets = (last - first + 1) * copies.value.toInt
          s"$sheets sheets at ${scale.value.toInt}%, with ${margin.value} cm margins"
        case _ => "Check the pages and the margin."

    for f <- List[InputExt](from, to, margin) do f.when = CallbackTrigger.Changed // on every keystroke
    for w <- List[Widget](copies, from, to, margin, scale) do w.setCallback(_ => update())
    update()

    window.show()
    App.run()
```

![Print options: copies, pages, margin and scale](../screenshots/learn_recipes_number_fields.png)

`IntInput` and `FloatInput` refuse keys that can't be part of a number, but their `value` is still a
`String`, and it can be half typed ("-", "1e"). Parse it with `toIntOption` or `toDoubleOption` and
decide what to show when that fails.

A `Spinner` adds up and down arrows to a number field; set its range and `step`. A `HorValueSlider`
shows its value next to the knob; `step = 5` makes it move in steps of 5. Sliders put their label
below by default, hence `align = Align.Left`. Spinners and sliders hold a `Double`: use `.toInt` for
whole numbers.

### A unit converter (feet to metres)

<!-- snippet: ../../examples/learn/src/main/scala/recipes/FeetToMetres.scala -->
```scala
package recipes

import fltk.*

/** A feet and metres converter that works both ways: typing in either field
  * updates the other at once. Setting a field's value from code doesn't run
  * its callback, so the two fields don't keep updating each other.
  */
object FeetToMetres:
  def main(args: Array[String]): Unit =
    val metresPerFoot = 0.3048
    val window = Window(300, 120, "Feet and metres")
    val feet   = FloatInput(90, 20, 130, 30, "Feet")
    val metres = FloatInput(90, 65, 130, 30, "Metres")
    window.end()

    def show(v: Double): String = // at most 3 decimals, no trailing zeros
      BigDecimal(v).setScale(3, BigDecimal.RoundingMode.HALF_UP).bigDecimal.stripTrailingZeros.toPlainString

    def convert(from: FloatInput, to: FloatInput, factor: Double): Unit =
      from.value.toDoubleOption.filter(_.isFinite) match
        case Some(v)                   => to.value = show(v * factor)
        case None if from.value == ""  => to.value = ""
        case None                      => () // half typed, like "-" or "1e": leave the other alone

    for f <- List(feet, metres) do f.when = CallbackTrigger.Changed // on every keystroke
    feet.setCallback(_ => convert(feet, metres, metresPerFoot))
    metres.setCallback(_ => convert(metres, feet, 1 / metresPerFoot))

    window.show()
    App.run()
```

![Six feet in metres](../screenshots/learn_recipes_feet_to_metres.png)

Both fields convert on every keystroke, each into the other. That works because setting an input's
`value` from code doesn't run its callback: the field you type in updates the other one, and it stops
there. If it did run the callback, the two fields would keep rewriting each other.

While a number is half typed ("-", "1e"), the other field is left as it is; when the field is
emptied, the other one is emptied too. `BigDecimal` rounds to three decimals without the float noise
(`6 * 0.3048` is `1.8288000000000002` as a `Double`).

### Grey hint text in an empty field

<!-- snippet: ../../examples/learn/src/main/scala/recipes/PlaceholderText.scala -->
```scala
package recipes

import fltk.*

/** Grey hint text ("placeholder") in empty text fields. FLTK has none, so a
  * draw hook paints the hint after the field draws itself, while it's empty.
  */
object PlaceholderText:
  def main(args: Array[String]): Unit =
    val window = Window(340, 120, "Placeholders")
    val search = Input(20, 20, 300, 30)
    val email  = Input(20, 65, 300, 30)
    window.end()
    placeholder(search, "Search")
    placeholder(email, "name@example.org")

    window.show()
    App.run()

  /** Draws `hint` in grey where `field`'s text would be, while it's empty. */
  def placeholder(field: Input, hint: String): Unit =
    field.draw { f =>
      if f.value.isEmpty then
        val b = f.box // the text goes inside the box's border, 1 pixel in
        Draw.clipped(f.x + b.dx, f.y + b.dy, f.w - b.dw, f.h - b.dh) {
          Draw.setFont(f.textFont, f.textSize)
          Draw.setDrawColor(Color.Dark2)
          val top = f.y + b.dy + (f.h - b.dh - Draw.height) / 2 // one line, centred
          Draw.drawText(hint, f.x + b.dx + 1, top + Draw.height - Draw.descent)
        }
    }
```

![A field with text and one with its hint](../screenshots/learn_recipes_placeholder_text.png)

FLTK has no placeholder text, but a draw hook can add it: `draw` runs after the input has drawn
itself, and paints the hint in grey while the value is empty. It uses the input's own font, and the
position where the input draws its first character, so the hint sits where the text will go.
Typing erases it: the input redraws its line, and the hook no longer paints the hint.

`Draw.drawText` draws the string as it is. A label or `Draw.drawTextBox` would treat an `@` in it as
the start of a symbol.

### Keyboard shortcuts on buttons

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ButtonShortcuts.scala -->
```scala
package recipes

import fltk.*

/** Buttons pressed from the keyboard. An `&` in a label underlines the next
  * letter, and that key presses the button; `shortcut` sets any other key,
  * with modifiers.
  */
object ButtonShortcuts:
  def main(args: Array[String]): Unit =
    val names  = Vector("Ada", "Grace", "Linus", "Margaret", "Dennis")
    val window = Window(360, 150, "Keyboard shortcuts")
    val shown  = Frame(20, 20, 320, 50)
    val prev   = Button(20, 90, 100, 34, "&Previous") // P
    val next   = Button(130, 90, 100, 34, "&Next")    // N
    val reset  = Button(240, 90, 100, 34, "Reset")
    window.end()
    shown.labelSize = 24
    reset.shortcut = Shortcut.Command | 'r' // Cmd-R on macOS, Ctrl-R elsewhere
    reset.tooltip = "Back to the first name"

    var i = 0
    def go(to: Int): Unit =
      i = (to + names.size) % names.size
      shown.label = s"${i + 1}. ${names(i)}"
    prev.setCallback(_ => go(i - 1))
    next.setCallback(_ => go(i + 1))
    reset.setCallback(_ => go(0))
    go(0)

    window.show()
    App.run()
```

![Buttons with underlined shortcut letters](../screenshots/learn_recipes_button_shortcuts.png)

An `&` in a button's label underlines the next letter, and that letter presses the button, in upper
or lower case, and also with Alt held. That works only while no text field has the focus: the focused
widget sees every key first, and a text field types it. Write `&&` for a real `&`.

`shortcut` sets any other key: `Shortcut.Command | 'r'` is Cmd-R on macOS and Ctrl-R elsewhere, and
`Shortcut.key(Key.F5)` a key without a letter. The modifiers must match: R alone doesn't press Reset.
A button with a `shortcut` ignores the `&` in its label. FLTK doesn't show a `shortcut` anywhere,
so mention it in a tooltip or the label.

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

From [rs/Editor.scala](../../examples/ports/src/main/scala/rs/Editor.scala).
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

From [rs/Pong.scala](../../examples/ports/src/main/scala/rs/Pong.scala) (`KeyA` and `KeyD` are
constants defined there). See [Callbacks and events](tutorial-callbacks.md).

### Move something with the arrow keys

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ArrowKeys.scala -->
```scala
package recipes

import fltk.*

/** The arrow keys move a box around a board. Keys go to the widget with the
  * keyboard focus, so the board takes the focus, and the button next to it
  * is told not to.
  */
object ArrowKeys:
  def main(args: Array[String]): Unit =
    val window = Window(360, 310, "Arrow keys")
    val board  = CustomWidget(10, 10, 340, 240)
    val status = Frame(10, 260, 240, 40, "Use the arrow keys.")
    status.align = Align.Left | Align.Inside
    val center = Button(260, 265, 90, 30, "Center")
    center.visibleFocus = false // a click on it leaves the focus (and the keys) with the board
    window.end()

    val size = 40
    var boxX = 0 // the box's top-left corner, relative to the board
    var boxY = 0
    def moveTo(x: Int, y: Int): Unit =
      boxX = x.max(0).min(board.w - size)
      boxY = y.max(0).min(board.h - size)
      status.label = s"The box is at ($boxX, $boxY)."
      board.redraw()

    board.draw({ b =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(b.x, b.y, b.w, b.h)
      Draw.setDrawColor(if b.hasFocus then Color.DarkRed else Color.Dark3) // grey: keys go elsewhere
      Draw.rectf(b.x + boxX, b.y + boxY, size, size)
    }, superDraw = false)

    board.handle { (b, ev) =>
      ev match
        case Event.Focus | Event.Unfocus => b.redraw(); true // true on Focus: "send me the keys"
        case Event.Push                  => b.takeFocus(); true
        case Event.KeyDown =>
          App.eventKey match
            case Key.Left  => moveTo(boxX - 20, boxY); true
            case Key.Right => moveTo(boxX + 20, boxY); true
            case Key.Up    => moveTo(boxX, boxY - 20); true
            case Key.Down  => moveTo(boxX, boxY + 20); true
            case _         => false // not ours: Tab, Esc and shortcuts keep working
        case _ => false
    }
    center.setCallback(_ => moveTo((board.w - size) / 2, (board.h - size) / 2))

    moveTo((board.w - size) / 2, (board.h - size) / 2)
    window.show()
    board.takeFocus() // so the keys work before the first click
    App.run()
```

![The box on the board](../screenshots/learn_recipes_arrow_keys.png)

Keys go to the widget with the keyboard focus, then to its parents. A widget gets the focus only if
its `handle` returns true for `Event.Focus`. Here it takes the focus after `show()`, and again when
it is clicked. Return true only for the keys you use: the others go on to FLTK, which uses Tab to
move the focus and Esc to close the window.

A button takes the focus when it is clicked. The next arrow key would then go to the button, which
doesn't use it, and FLTK would move the focus with it instead of moving the box.
`visibleFocus = false` keeps the button from taking the focus.

### Draw with the mouse

<!-- snippet: ../../examples/learn/src/main/scala/recipes/SketchPad.scala -->
```scala
package recipes

import fltk.*

/** Drawing with the mouse: each drag adds a stroke, kept as a list of
  * points and drawn again by the draw hook whenever FLTK asks. A button
  * clears the pad.
  */
object SketchPad:
  def main(args: Array[String]): Unit =
    val window = Window(400, 340, "Sketch")
    val pad    = CustomWidget(10, 10, 380, 280)
    val clear  = Button(300, 300, 90, 30, "Clear")
    window.end()

    // The strokes, oldest first; points relative to the pad's top-left corner.
    var strokes = Vector.empty[Vector[(Int, Int)]]
    def here(p: Widget) = (App.eventX - p.x, App.eventY - p.y)

    pad.draw({ p =>
      Draw.clipped(p.x, p.y, p.w, p.h) {
        Draw.setDrawColor(Color.White)
        Draw.rectf(p.x, p.y, p.w, p.h)
        Draw.setDrawColor(Color.Black)
        Draw.setLineStyle(LineStyle.Solid | LineStyle.CapRound | LineStyle.JoinRound, 3)
        for stroke <- strokes do
          if stroke.size == 1 then Draw.rectf(p.x + stroke(0)._1 - 1, p.y + stroke(0)._2 - 1, 3, 3) // a click: a dot
          for ((x1, y1), (x2, y2)) <- stroke.zip(stroke.tail) do Draw.line(p.x + x1, p.y + y1, p.x + x2, p.y + y2)
        Draw.setLineStyle(LineStyle.Solid) // the line style is global: put the default back
      }
    }, superDraw = false)

    pad.handle { (p, ev) =>
      ev match
        case Event.Push => // true: "I want this click", so FLTK sends the drags here too
          strokes = strokes :+ Vector(here(p)); p.redraw(); true
        case Event.Drag =>
          strokes = strokes.init :+ (strokes.last :+ here(p)); p.redraw(); true
        case _ => false
    }
    clear.setCallback { _ => strokes = Vector.empty; pad.redraw() }

    window.show()
    App.run()
```

![The sketch pad and its Clear button](../screenshots/learn_recipes_sketch_pad.png)

FLTK sends the drags and the release only to the widget that returned true for the push. A push
starts a new stroke, each drag adds a point to it, and `redraw()` asks for the hook to run again,
which draws every stroke. The points are stored relative to the pad, so they stay right if the pad
moves.

The line style is global drawing state: set it back to the default at the end of the hook, or every
widget drawn afterwards uses thick lines too.

A larger example, [rs/Paint.scala](../../examples/ports/src/main/scala/rs/Paint.scala), draws into an
image surface instead of keeping the strokes; its fp version claims the events with
`subscribeClaimedEvents` ([fp rs/Paint.scala](../../examples/fp/src/main/scala/rs/Paint.scala)).

### Find a widget by id

```scala
Frame().withLabel("0").withId("my_frame")
// elsewhere:
val frame = App.widgetFromId[Frame]("my_frame").get
```

From [rs/WidgetId.scala](../../examples/ports/src/main/scala/rs/WidgetId.scala). The lookup checks
the type: asking for a `Button` with a frame's id gives `None`.

### Hover effects: a widget that changes under the mouse

<!-- snippet: ../../examples/learn/src/main/scala/recipes/HoverEffects.scala -->
```scala
package recipes

import fltk.*

/** Buttons that light up under the mouse. FLTK sends a widget Enter when
  * the mouse comes in and Leave when it goes; the handle hook changes the
  * colour there. It returns true for Enter: FLTK sends Leave only to a
  * widget that took Enter. Buttons and frames take it anyway; the true makes
  * the hook work on any widget.
  */
object HoverEffects:
  val Normal = Color.rgb(225, 230, 240)
  val Lit    = Color.rgb(180, 205, 245)

  /** Lights `b` up while the mouse is over it. */
  def hover(b: Button): Unit =
    b.color = Normal
    b.handle { (w, event) =>
      if event == Event.Enter then
        w.color = Lit
        w.redraw()
        true // "this widget wants Leave too"
      else if event == Event.Leave then
        w.color = Normal
        w.redraw()
        true
      else false
    }

  def main(args: Array[String]): Unit =
    val window = Window(300, 170, "Hover")
    val pane   = Flex(20, 20, 260, 130).column()
    pane.setPad(10)
    for name <- List("New", "Open", "Save") do
      val b = Button()
      b.label = name
      b.box = BoxType.FlatBox
      hover(b)
    pane.end()
    window.end()
    window.show()
    App.run()
```

![Three flat buttons, the middle one lit](../screenshots/learn_recipes_hover_effects.png)

FLTK sends `Event.Enter` to a widget when the mouse comes over it and `Event.Leave` when it goes. The
handle hook runs after the widget's own handling, and the event counts as used if either returns
`true`. For Enter that matters: FLTK sends Leave only to the widget that took Enter (otherwise
`Fl_Group::handle` offers Enter to the widget behind). Buttons and frames take Enter by themselves;
returning `true` makes the hook work on any widget. `BoxType.FlatBox` gives buttons without a border,
so the colour is the only cue.

## Menus

### A menu bar with shortcuts, a check item and radio items

<!-- snippet: ../../examples/learn/src/main/scala/recipes/MenuBarOptions.scala -->
```scala
package recipes

import fltk.*

/** A menu bar with keyboard shortcuts, an item that is greyed out until it
  * makes sense (Save), a check item that shows or hides the status bar, and
  * three radio items that pick the text size.
  */
object MenuBarOptions:
  def main(args: Array[String]): Unit =
    val window = Window(440, 260, "Menus")
    val column = Flex(0, 0, 440, 260).column()
    column.setPad(0)
    val menu = MenuBar()
    column.fixed(menu, 30)
    val text = Frame()
    text.label = "Hello, menus"
    text.labelSize = 16
    val status = Frame()
    status.label = "Ready"
    status.box = BoxType.ThinDownBox
    status.align = Align.Left | Align.Inside
    column.fixed(status, 24)
    column.end()
    window.end()
    window.resizable(column)

    // MenuItem handles go stale when items are added: look items up when needed.
    def save = menu.findItem("&File/&Save").get
    def changed(what: String): Unit = { status.label = what; save.activate() }
    def setSize(px: Int): Unit =
      text.labelSize = px
      text.redrawLabel()
      changed(s"Text size $px")

    menu.add("&File/&New", Shortcut.Command | 'n') { _ => text.label = "New document"; changed("New") }
    menu.add("&File/&Save", Shortcut.Command | 's', MenuFlag.Inactive | MenuFlag.MenuDivider) { _ =>
      status.label = "Saved"
      save.deactivate()
    }
    menu.add("&File/&Close", Shortcut.Command | 'w')(_ => window.hide())
    menu.add("&View/Status &bar", Shortcut.Command | '/', MenuFlag.Toggle | MenuFlag.Value | MenuFlag.MenuDivider) { m =>
      if m.mvalue.exists(_.value) then status.show() else status.hide()
      column.layout() // a Flex doesn't notice a child being shown or hidden
    }
    menu.add("&View/&Small", Shortcut.Command | '1', MenuFlag.Radio)(_ => setSize(12))
    menu.add("&View/&Medium", Shortcut.Command | '2', MenuFlag.Radio | MenuFlag.Value)(_ => setSize(16))
    menu.add("&View/&Large", Shortcut.Command | '3', MenuFlag.Radio)(_ => setSize(24))

    window.show()
    App.run()
```

![The View menu's text size set to Large](../screenshots/learn_recipes_menu_bar_options.png)

`add(path, shortcut, flags)(callback)` adds an item: `/` in the path makes submenus and `&` marks
the letter to type while the menu is open. `Shortcut.Command | 's'` is Cmd-S on a Mac and Ctrl-S
elsewhere. `MenuFlag.Toggle` makes a check item, `MenuFlag.Radio` a radio item (FLTK turns the
others in the group off; a divider ends the group), `MenuFlag.Value` starts it on, and
`MenuFlag.Inactive` greys it out. An inactive item ignores its shortcut too.

Look items up with `findItem` when you need them: a `MenuItem` handle goes stale (and throws) once
items are added. In the check item's callback, `m.mvalue` is the item just picked, already flipped.
Hiding the status bar needs `column.layout()`: a `Flex` doesn't notice a child being hidden. This
`MenuBar` sits in the window; a `SysMenuBar` would use the macOS menu bar at the top of the screen.

[`Shortcut.Command`](api:ShortcutExtras.Command) is FLTK's `FL_COMMAND`: Cmd on macOS, Ctrl
elsewhere ([`regress/shortcut_command`](../EXAMPLES.md) checks it against FLTK's own value). A larger
example with a `SysMenuBar`: [rs/Editor.scala](../../examples/ports/src/main/scala/rs/Editor.scala).
See [Menus](tutorial-menus.md).

### A menu that opens on a right click

<!-- snippet: ../../examples/learn/src/main/scala/recipes/RightClickMenu.scala -->
```scala
package recipes

import fltk.*

/** A menu that opens on a right click over a widget: an invisible MenuButton
  * of type Popup3 laid over it. Left clicks go through to the widget below.
  */
object RightClickMenu:
  def main(args: Array[String]): Unit =
    val window = Window(360, 240, "Right-click menu")
    val card   = Frame(30, 30, 300, 180, "Right-click me")
    card.box = BoxType.BorderBox
    val plain  = card.color

    // Created after the card, so it is on top and sees the clicks first.
    val menu = MenuButton(30, 30, 300, 180)
    menu.popupType = MenuButtonType.Popup3 // opens on the right button only, draws nothing
    window.end()

    def paint(color: Color, name: String): Unit =
      card.color = color
      card.label = s"$name (right-click to change)"
      card.redraw() // setting a colour doesn't redraw
    menu.add("Red")(_ => paint(Color.fromHex(0xf4c7c3), "Red"))
    menu.add("Green")(_ => paint(Color.fromHex(0xb7e1cd), "Green"))
    menu.add("Blue", Shortcut.None, MenuFlag.MenuDivider)(_ => paint(Color.fromHex(0xc6dafc), "Blue"))
    menu.add("Reset")(_ => paint(plain, "Plain"))

    window.show()
    App.run()
```

![The card after picking Blue](../screenshots/learn_recipes_right_click_menu.png)

A `MenuButton` of type `Popup3` draws nothing and opens its menu on a right click over its area.
Make it the same size as the widget it belongs to and create it after that widget: FLTK offers a
click to the last child first, and the menu button lets every click but a right click through. On a
Mac, FLTK doesn't treat Ctrl-click as a right click
([Gotchas](gotchas.md#macos-ctrl-click-is-not-a-right-click)).

Setting a widget's `color` doesn't redraw it, hence `card.redraw()`. Setting a `label` does.

The same with fltk-rs's builder methods: [rs/MenuButton.scala](../../examples/ports/src/main/scala/rs/MenuButton.scala).

### An Open Recent submenu

<!-- snippet: ../../examples/learn/src/main/scala/recipes/OpenRecent.scala -->
```scala
package recipes

import fltk.*

/** An "Open Recent" submenu: the last five names opened, newest first,
  * rebuilt after each open. Opening from the submenu itself happens after
  * the menu's callback returns: FLTK still uses the menu's items during it,
  * so they can't be changed there (fltk-core refuses).
  */
object OpenRecent:
  val Recent = "&File/Open &Recent"

  /** A name as a menu label: a backslash escapes the next character in a
    * menu path (so "/" isn't a submenu), and "&" underlines unless doubled.
    */
  def menuText(name: String): String =
    Labels.escape(name).replace("\\", "\\\\").replace("/", "\\/")

  def main(args: Array[String]): Unit =
    val window = Window(400, 160, "Open Recent")
    val menu   = MenuBar(0, 0, 400, 25)
    val name   = Input(70, 45, 220, 28, "Name")
    val open   = ReturnButton(300, 45, 90, 28, "Open")
    val shown  = Frame(10, 90, 380, 28, "Nothing open")
    shown.align = Align.Left | Align.Inside
    window.end()

    var recent = List.empty[String]

    def rebuild(): Unit =
      menu.clearSubmenu(menu.findIndex(Recent))
      for (n, k) <- recent.zipWithIndex do
        // App.execute: open after this item's callback has returned.
        menu.add(s"$Recent/${k + 1}  ${menuText(n)}")(_ => App.execute(() => openFile(n)))
      menu.findItem(Recent).foreach(r => if recent.isEmpty then r.deactivate() else r.activate())
    def openFile(n: String): Unit =
      recent = (n :: recent.filterNot(_ == n)).take(5)
      shown.label = Labels.escape(s"Open: $n")
      rebuild()

    menu.add("&File/&Open...", Shortcut.Command | 'o')(_ => name.takeFocus())
    menu.add(Recent, Shortcut.None, MenuFlag.Submenu)(_ => ())
    menu.add("&File/&Quit", Shortcut.Command | 'q')(_ => window.hide())
    open.setCallback { _ =>
      val n = name.value.trim
      if n.nonEmpty then openFile(n)
    }

    rebuild()
    window.show()
    App.run()
```

![The window after opening a file whose name has a slash](../screenshots/learn_recipes_open_recent.png)

The submenu is rebuilt after each open: `clearSubmenu` empties it and `add` puts the names back, newest
first. Two things make a name safe as a menu label. In a menu path `/` separates levels and `\`
escapes the next character, so `menuText` escapes both; and `&` underlines the next letter unless
it's doubled, which `Labels.escape` does. Finding an item uses the plain path, without those escapes:
`findIndex("&File/Open &Recent/3  a/b.txt")` ([FINDINGS §14](../FINDINGS.md#14-seen-while-writing-the-recipes)).

Picking a recent name must not rebuild the menu while FLTK is still in the item's callback (fltk-core
refuses: the items are in use), so the callback hands the work to `App.execute`, which runs it once the
callback has returned.

## Dialogs

### Message, question, input

[`Dialog`](api:Dialog) has the FLTK message boxes: `message`, `alert`, `choice` (returns the index of
the button clicked; Esc or closing the dialog counts as button 0), `choice2` (`None` when the dialog
is closed), `input` and `password` (return `Option[String]`).

```scala
if Dialog.choice2("Are you sure you want to clear the buffer?", "&Yes", "&No").contains(0) then
```

`choice2` here because button 0 is the destructive answer: with `choice`, Esc would clear the buffer.

From [rs/Editor.scala](../../examples/ports/src/main/scala/rs/Editor.scala). See
[Dialogs](tutorial-dialogs.md).

### A dialog of your own, with OK and Cancel

<!-- snippet: ../../examples/learn/src/main/scala/recipes/CustomDialog.scala -->
```scala
package recipes

import fltk.*

/** A dialog window built by hand, with an input, OK and Cancel. It is modal
  * (the other windows ignore the mouse and keyboard while it is open) but it
  * doesn't block: `askName` returns at once, and `onDone` gets the answer
  * later, None for Cancel, Esc or the window's close button.
  */
object CustomDialog:
  def askName(current: String)(onDone: Option[String] => Unit): Unit =
    val dialog = Window(300, 110, "Rename")
    val input  = Input(70, 20, 210, 30, "Name")
    val cancel = Button(100, 65, 85, 30, "Cancel")
    val ok     = ReturnButton(195, 65, 85, 30, "OK") // Enter presses it
    dialog.end()
    input.value = current

    def close(answer: Option[String]): Unit =
      dialog.hide()
      dialog.delete() // in a callback, FLTK deletes it once the callback is over
      onDone(answer)
    ok.setCallback(_ => close(Some(input.value.trim).filter(_.nonEmpty)))
    cancel.setCallback(_ => close(None))
    dialog.setCallback(_ => close(None)) // Esc and the close button

    dialog.makeModal(true) // before show()
    dialog.show()

  def main(args: Array[String]): Unit =
    val window = Window(340, 150, "A dialog of my own")
    val label  = Frame(20, 25, 300, 40)
    val rename = Button(120, 85, 100, 34, "Rename...")
    window.end()

    var name = "Ada"
    def showName(): Unit = label.label = s"Name: $name"
    rename.setCallback { _ =>
      askName(name) {
        case Some(newName) => name = newName; showName()
        case None          => () // cancelled: nothing changes
      }
    }

    showName()
    window.show()
    App.run()
```

![The main window after renaming](../screenshots/learn_recipes_custom_dialog.png)

The dialog is an ordinary window with `makeModal(true)`: while it is open, the other windows get no
mouse or keyboard events. `askName` doesn't wait for the answer. It shows the dialog and returns,
and the buttons call `onDone` later. So the event loop keeps running and the rest of the program
needs no special care. Every way out goes through `close`: OK, Cancel, and the window's own
callback, which Esc and the close button run.

`dialog.delete()` frees the window and its widgets; inside a callback FLTK does it once the callback
is over. Without it, every hidden dialog would stay in memory. For a yes/no question or one line of text,
`Dialog.choice2` and `Dialog.input` are shorter. They block, though: they run an event loop of their own
until the user answers.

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

From [rs/Editor.scala](../../examples/ports/src/main/scala/rs/Editor.scala). The chooser must be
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

From [rs/Editor.scala](../../examples/ports/src/main/scala/rs/Editor.scala). The buffer outlives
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

From [go/StyledText.scala](../../examples/ports/src/main/scala/go/StyledText.scala). Set the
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
From [fltkexamples/BrowserSimple.scala](../../examples/ports/src/main/scala/fltkexamples/BrowserSimple.scala).

### A to-do list with check boxes

<!-- snippet: ../../examples/learn/src/main/scala/recipes/TodoList.scala -->
```scala
package recipes

import fltk.*

/** A to-do list with check boxes: add items, tick them, remove the done
  * ones. The list is rebuilt from the program's own data whenever items
  * are removed: cfltk can check one item of a CheckBrowser but not uncheck
  * one, so the data, not the widget, is where the state lives.
  */
object TodoList:
  final case class Todo(text: String, done: Boolean)

  def main(args: Array[String]): Unit =
    val window = Window(320, 300, "To do")
    val entry  = Input(10, 10, 220, 28)
    val add    = ReturnButton(240, 10, 70, 28, "Add")
    val list   = CheckBrowser(10, 48, 300, 170)
    val status = Frame(10, 224, 300, 24)
    status.align = Align.Left | Align.Inside
    val removeDone = Button(10, 258, 140, 30, "Remove done")
    window.end()

    var todos = Vector(Todo("Buy bread", false), Todo("Water the plants", true), Todo("Call Ana", false))

    def showStatus(): Unit =
      status.label = s"${todos.count(_.done)} of ${todos.size} done"
      removeDone.active = todos.exists(_.done)
    def refill(): Unit = // the list, from the data
      list.clear()
      for t <- todos do list.add(t.text, t.done)
      showStatus()

    // A tick (or untick) by the user changes the widget; read it back.
    list.setCallback { l =>
      todos = todos.zipWithIndex.map((t, i) => t.copy(done = l.checked(i + 1)))
      showStatus()
    }
    add.setCallback { _ =>
      val text = entry.value.trim
      if text.nonEmpty then
        todos :+= Todo(text, false)
        list.add(text)
        entry.value = ""
        showStatus()
    }
    removeDone.setCallback { _ =>
      todos = todos.filterNot(_.done)
      refill()
    }

    refill()
    window.show()
    App.run()
```

![The to-do list with one of three items ticked](../screenshots/learn_recipes_todo_list.png)

A `CheckBrowser` draws a check box before each line, and the user ticks them. The program keeps its
own list of `Todo`s and reads the ticks back in the browser's callback. The data is the source of
truth because cfltk can tick an item of a CheckBrowser but not untick one: removing the done items
rebuilds the list from the data (`refill`).

### A list with columns: click for details, double-click to open

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ContactList.scala -->
```scala
package recipes

import fltk.*

/** A list with columns to pick from: a click shows the line's details under
  * the list, a double-click opens the contact in a window of its own.
  */
object ContactList:
  final case class Contact(name: String, phone: String, city: String)

  val contacts = Vector(
    Contact("Ada Lovelace", "555-0101", "London"),
    Contact("Alan Turing", "555-0102", "Manchester"),
    Contact("Grace Hopper", "555-0103", "New York"),
    Contact("Edsger Dijkstra", "555-0104", "Austin"),
    Contact("Barbara Liskov", "555-0105", "Boston"),
  )

  def main(args: Array[String]): Unit =
    val window = Window(400, 240, "Contacts")
    val list   = HoldBrowser(10, 10, 380, 160)
    list.columnWidths = Seq(150, 110) // tab-separated columns; the last one takes the rest
    for c <- contacts do list.add(s"${c.name}\t${c.phone}\t${c.city}")
    val details = Frame(10, 180, 380, 50, "Click a contact, double-click to open it.")
    details.align = Align.Left | Align.Inside
    window.end()

    // The window a double-click opens: made once, filled in and shown again each time.
    val card     = Window(260, 110, "Contact")
    val cardText = Frame(10, 10, 240, 90)
    cardText.labelSize = 16
    card.end()

    list.setCallback { l =>
      contacts.lift(l.value - 1).foreach { c => // lines start at 1; 0 is "nothing selected"
        details.label = s"${c.name}, ${c.city}. Phone ${c.phone}."
        // The second click of a double-click. Check the event too: the click
        // count stays set after the mouse is released, while arrow keys move the selection.
        if App.event == Event.Released && App.eventClicks > 0 then
          card.label = c.name
          cardText.label = s"${c.name}\n${c.phone}\n${c.city}"
          card.show()
      }
    }

    window.show()
    App.run()
```

![Contacts, with Grace Hopper selected](../screenshots/learn_recipes_contact_list.png)

A browser splits each line at the tab character, and `columnWidths` gives the widths of all columns
but the last. Lines are numbered from 1, and `value` is 0 when nothing is selected, so
`contacts.lift(l.value - 1)` gives the contact or `None`. The callback runs on each click and when
the arrow keys move the selection.

A double-click is the second click of the pair: `App.eventClicks` is above 0. FLTK only sets that
count when a mouse button goes down, so it is still set when the user then presses an arrow key.
That is why the callback also checks `App.event == Event.Released`. Don't remove or change lines
from the browser's own callback (`remove`, `clear`, `setText` throw there); `add` is allowed.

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

From [rs/Table.scala](../../examples/ports/src/main/scala/rs/Table.scala) (one line that counts
draws is left out).

### A table that sorts when a header is clicked

<!-- snippet: ../../examples/learn/src/main/scala/recipes/PlanetTable.scala -->
```scala
package recipes

import fltk.*

/** A table with column headers, drawn cell by cell from a Scala collection.
  * Clicking a header sorts the rows by that column; clicking it again
  * reverses the order. Clicking a row selects it.
  */
object PlanetTable:
  final case class Planet(name: String, diameterKm: Int, distanceMkm: Int, dayHours: Int):
    def cells: Vector[String] = Vector(name, diameterKm.toString, distanceMkm.toString, dayHours.toString)

  val headers = Vector("Planet", "Diameter (km)", "Distance (Mkm)", "Day (hours)")
  val planets = Vector( // NASA's planetary fact sheet, rounded
    Planet("Mercury", 4879, 58, 4223), Planet("Venus", 12104, 108, 2802),
    Planet("Earth", 12756, 150, 24), Planet("Mars", 6792, 228, 25),
    Planet("Jupiter", 142984, 779, 10), Planet("Saturn", 120536, 1432, 11),
    Planet("Uranus", 51118, 2867, 17), Planet("Neptune", 49528, 4515, 16),
  )
  def ordering(col: Int): Ordering[Planet] =
    if col == 0 then Ordering.by((p: Planet) => p.name) else Ordering.by((p: Planet) => p.cells(col).toInt)

  def main(args: Array[String]): Unit =
    val window = Window(480, 250, "Planets")
    val table  = TableRow(10, 10, 460, 230)
    table.rows = planets.size
    table.cols = headers.size
    table.colHeader = true
    table.colHeaderHeight = 26
    table.setRowHeightAll(24)
    table.setColWidthAll(112)
    table.end() // a table is a group: without end() the next widgets would go inside it
    window.end()

    var shown      = planets // in the order shown
    var sortedBy   = -1
    var descending = false

    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.ColHeader =>
          val arrow = if col != sortedBy then "" else if descending then " ▼" else " ▲"
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
          Draw.setDrawColor(Color.Black)
          Draw.setFont(Font.HelveticaBold, 13)
          Draw.drawTextBox(headers(col) + arrow, x, y, w, h, Align.Center)
        case TableContext.Cell =>
          Draw.clipped(x, y, w, h) { // the text must not spill into the next cell
            Draw.setDrawColor(if t.rowSelected(row) then Color.fromHex(0xcfe0fa) else Color.White)
            Draw.rectf(x, y, w, h)
            Draw.setDrawColor(Color.Black)
            Draw.setFont(Font.Helvetica, 13)
            Draw.drawTextBox(shown(row).cells(col), x + 6, y, w - 12, h, if col == 0 then Align.Left else Align.Right)
            Draw.setDrawColor(Color.Light2)
            Draw.rect(x, y, w, h) // grid lines
          }
        case _ => ()
    }

    // The callback runs for pushes and releases on cells and headers alike:
    // callbackContext says where, App.event what.
    table.setCallback { t =>
      if t.callbackContext == TableContext.ColHeader && App.event == Event.Push then
        val col = t.callbackCol
        descending = col == sortedBy && !descending // the same header again: reverse
        sortedBy = col
        shown = planets.sorted(using if descending then ordering(col).reverse else ordering(col))
        t.selectAllRows(TableRowSelectFlag.Deselect) // selections are row numbers, not planets
        t.redraw()
    }

    window.show()
    App.run()
```

![The planets in order from the Sun, with Mercury selected](../screenshots/learn_recipes_planet_table.png)

A table holds no data. FLTK asks `drawCell` for each visible header and cell, and the hook draws it
from a Scala collection, here `shown`. To sort, sort the collection and call `redraw()`. Only the
visible cells are drawn, so a table with a million rows stays fast.

The table's callback runs for pushes and releases, on cells and on headers. `callbackContext` says
where, `callbackCol` which column, and `App.event` which event. React to the push only, or each
click sorts twice, the second time in reverse. A `TableRow` selects whole rows, by row number: clear the selection when the rows move.
A table is a group, so call `end()` after creating it.

### A table with a million rows

<!-- snippet: ../../examples/learn/src/main/scala/recipes/MillionRows.scala -->
```scala
package recipes

import fltk.*

/** A table of a million rows that scrolls without delay: a Table holds no
  * data, it asks for the cells it shows, so its cost depends on the window's
  * size, not the data's. The cells are computed from the row number here; a
  * real program would read them from its own collection.
  */
object MillionRows:
  val Rows    = 1_000_000
  val headers = Vector("n", "n squared", "hexadecimal", "binary digits")
  def cell(row: Int, col: Int): String =
    val n = row.toLong + 1
    col match
      case 0 => n.toString
      case 1 => (n * n).toString
      case 2 => "0x" + n.toHexString
      case _ => java.lang.Long.toBinaryString(n).length.toString

  /** Cells drawn so far, to show how few they are. */
  var drawn = 0L

  def main(args: Array[String]): Unit =
    val window = Window(520, 320, "A million rows")
    val table  = Table(10, 10, 500, 260)
    // The row height first, on one row: new rows copy the last row's height
    // (Fl_Table::rows). setRowHeightAll on a million rows would take hours:
    // each row's change sums the heights of all of them.
    table.rows = 1
    table.setRowHeight(0, 22)
    table.rows = Rows
    table.cols = headers.size
    table.colHeader = true
    table.setColWidthAll(120)
    table.end()
    val jump = Button(10, 280, 160, 30, "Go to the end")
    window.end()
    window.resizable(table)

    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.ColHeader =>
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
          Draw.setDrawColor(Color.Black)
          Draw.setFont(Font.HelveticaBold, 13)
          Draw.drawTextBox(headers(col), x, y, w, h, Align.Center)
        case TableContext.Cell =>
          drawn += 1
          Draw.clipped(x, y, w, h) {
            Draw.setDrawColor(if row % 2 == 0 then Color.White else Color.rgb(242, 245, 250))
            Draw.rectf(x, y, w, h)
            Draw.setDrawColor(Color.Black)
            Draw.setFont(Font.Helvetica, 13)
            Draw.drawTextBox(cell(row, col), x + 6, y, w - 12, h, Align.Right)
          }
        case _ => ()
    }
    jump.setCallback(_ => table.rowPosition = Rows - 1) // scrolls so the last row shows

    window.show()
    App.run()
```

![The first rows of the million-row table](../screenshots/learn_recipes_million_rows.png)

A `Table` holds no data: it knows how many rows and columns there are and their sizes, and asks
`drawCell` for each cell it shows. Scrolling to row 999 999 draws the dozen rows on screen and nothing
else, so a million rows cost what twenty do; the check counts the cells drawn for one screen (at most
60). `rowPosition` scrolls to a row.

One trap with big tables is setting the row height. `setRowHeightAll` changes the rows one by one,
and each change makes FLTK add up the heights of all of them: time proportional to rows², hours for
a million ([FINDINGS §14](../FINDINGS.md#14-seen-while-writing-the-recipes)). New rows take the
height of the last one, so the program sets the height on one row and then raises `rows`.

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
[rs/Tree.scala](../../examples/ports/src/main/scala/rs/Tree.scala). Item handles die with their
item ([Gotchas](gotchas.md#tree-items-die-with-their-tree-position)).

### A tree of folders

<!-- snippet: ../../examples/learn/src/main/scala/recipes/FolderTree.scala -->
```scala
package recipes

import fltk.*

/** A tree of folders and files built from paths; picking an item shows
  * its path, and for a folder how many items it holds.
  */
object FolderTree:
  val paths = List(
    "Documents/Letters/to the bank.txt",
    "Documents/Letters/to the school.txt",
    "Documents/taxes 2025.pdf",
    "Music/Bach/Goldberg Variations.flac",
    "Music/Satie/Gymnopedie 1.mp3",
    "Pictures/beach.jpg",
    "notes.txt",
  )

  def main(args: Array[String]): Unit =
    val window = Window(360, 320, "Files")
    val tree   = Tree(10, 10, 340, 250)
    tree.showRoot = false     // the items are the top level, not one "ROOT" above them
    for p <- paths do tree.add(p) // "a/b/c" makes the folders a and a/b as needed
    tree.close("Music")       // starts closed: click its [+] to open it
    val status = Frame(10, 270, 340, 40, "Pick a file or a folder.")
    status.align = Align.Left | Align.Inside
    window.end()

    tree.setCallback { t =>
      // The callback also runs when an item is opened, closed or deselected.
      if t.callbackReason == TreeReason.Selected then
        for item <- t.callbackItem; path <- t.itemPathname(item) do
          val n = item.childCount
          status.label =
            if item.hasChildren then s"Folder $path: $n item${if n == 1 then "" else "s"}"
            else s"File $path"
    }

    window.show()
    App.run()
```

![The tree with the Letters folder selected](../screenshots/learn_recipes_folder_tree.png)

`tree.add("a/b/c")` makes the folders `a` and `a/b` as needed, so a list of paths becomes a tree.
To FLTK a folder is just an item with children: an empty folder would look like a file. `close`
starts a folder closed; the user opens it with the small button in front of it.

The callback runs when an item is selected, and also when one is deselected, opened or closed. Check
`callbackReason`; `callbackItem` is the item it is about. In the default single-selection mode a
click first deselects the old item, with its own callback.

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

From [fltkexamples/HowtoDrawAnX.scala](../../examples/ports/src/main/scala/fltkexamples/HowtoDrawAnX.scala).
See [Drawing and custom widgets](tutorial-drawing.md) and [Drawing and surfaces](concepts-drawing.md).

### A widget that draws a chart

<!-- snippet: ../../examples/learn/src/main/scala/recipes/BarChart.scala -->
```scala
package recipes

import fltk.*

/** A widget that draws itself: a bar chart of a week of numbers, drawn in a
  * draw hook from Scala data. A button switches the data and redraws.
  */
object BarChart:
  val weeks = Vector(
    Vector("Mon" -> 120, "Tue" -> 95, "Wed" -> 140, "Thu" -> 80, "Fri" -> 160, "Sat" -> 60, "Sun" -> 40),
    Vector("Mon" -> 100, "Tue" -> 130, "Wed" -> 90, "Thu" -> 150, "Fri" -> 170, "Sat" -> 70, "Sun" -> 50),
  )

  def main(args: Array[String]): Unit =
    val window = Window(420, 300, "Visitors")
    val chart  = CustomWidget(10, 10, 400, 240)
    val title  = Frame(10, 260, 280, 30, "Visitors per day, week 1")
    title.align = Align.Left | Align.Inside
    val next = Button(300, 260, 110, 30, "Next week")
    window.end()

    var week = 0
    chart.draw({ c =>
      val data = weeks(week)
      Draw.clipped(c.x, c.y, c.w, c.h) { // never draw outside the widget
        Draw.setDrawColor(Color.White)
        Draw.rectf(c.x, c.y, c.w, c.h)
        // Widget coordinates are the window's: everything is relative to c.x and c.y.
        val top    = c.y + 25          // room for the numbers above the bars
        val bottom = c.y + c.h - 25    // and for the day names below
        val slot   = c.w / data.size
        val max    = data.map(_._2).max
        Draw.setFont(Font.Helvetica, 12)
        for ((day, value), i) <- data.zipWithIndex do
          val x      = c.x + i * slot
          val height = (bottom - top) * value / max
          Draw.setDrawColor(Color.fromHex(0x4070c0))
          Draw.rectf(x + slot / 4, bottom - height, slot / 2, height)
          Draw.setDrawColor(Color.Black)
          Draw.drawTextBox(value.toString, x, bottom - height - 20, slot, 20, Align.Center)
          Draw.drawTextBox(day, x, bottom, slot, 25, Align.Center)
        Draw.line(c.x + 5, bottom, c.x + c.w - 5, bottom)
      }
    }, superDraw = false) // a blank widget: nothing of FLTK's to draw first

    next.setCallback { _ =>
      week = (week + 1) % weeks.size
      title.label = s"Visitors per day, week ${week + 1}"
      chart.redraw() // the data changed: ask FLTK to call the draw hook again
    }

    window.show()
    App.run()
```

![A bar chart of a week of visitors](../screenshots/learn_recipes_bar_chart.png)

A `CustomWidget` is a blank widget: the draw hook draws all of it, so pass `superDraw = false`.
FLTK calls the hook whenever the widget needs drawing: when it is first shown, uncovered or resized,
and after `redraw()`. So keep the data in Scala, draw from it, and call `redraw()` when it changes.
Never draw from a button's callback: drawing only works inside the hook.

The widget's `x` and `y` are in window coordinates, so draw relative to them. FLTK doesn't stop a
widget from drawing outside its area; `Draw.clipped` does, and puts the clip back even if the hook
throws.

### Text that always fits its box

<!-- snippet: ../../examples/learn/src/main/scala/recipes/FitText.scala -->
```scala
package recipes

import fltk.*

/** Text that always fits its box: measure it, and pick the largest font
  * size (up to 48) at which it does. Draw.measure gives the size of a text
  * in the current font, as drawText would lay it out.
  */
object FitText:
  /** The largest size from 48 down to 8 at which `text` fits in w x h. */
  def fittingSize(text: String, font: Font, w: Int, h: Int): Int =
    (48 to 8 by -1).find { size =>
      Draw.setFont(font, size)
      val (tw, th) = Draw.measure(text)
      tw <= w && th <= h
    }.getOrElse(8)

  def main(args: Array[String]): Unit =
    val window = Window(360, 170, "Fit text")
    val text   = Input(10, 10, 340, 28)
    text.when = CallbackTrigger.Changed
    text.value = "Hello"
    val box = Frame(10, 50, 340, 80)
    box.box = BoxType.DownBox
    box.color = Color.White
    val sizeShown = Frame(10, 136, 340, 24)
    sizeShown.align = Align.Left | Align.Inside
    window.end()

    def fit(): Unit =
      val label = Labels.escape(text.value)
      val size  = fittingSize(label, box.labelFont, box.w - 16, box.h - 8)
      box.label = label
      box.labelSize = size
      sizeShown.label = s"Font size $size"
      window.redraw()

    text.setCallback(_ => fit())
    fit()
    window.show()
    App.run()
```

![A sentence drawn at the size that fits the white box](../screenshots/learn_recipes_fit_text.png)

`Draw.measure` gives the width and height of a text in the current font (set with `Draw.setFont`), as
it would be drawn, with lines broken at newlines. `fittingSize` tries sizes from large to small and
keeps the first that fits; with 41 sizes to try that is cheap, and a binary search would do for more.
The label is escaped first ([Show user text as a label](#show-user-text-as-a-label)), and the
escaped text is what gets measured, since that is what will be drawn.

### A grid of cells you can click: the Game of Life

<!-- snippet: ../../examples/learn/src/main/scala/recipes/GameOfLife.scala -->
```scala
package recipes

import fltk.*

/** Conway's Game of Life on a grid that wraps around at the edges. The rule
  * is a pure function from one board to the next; a repeating timer runs it
  * while the game runs, and a click flips a cell.
  */
object GameOfLife:
  val Cols = 40
  val Rows = 28
  val Size = 12 // pixels per cell

  /** The live cells, as (column, row). */
  type Board = Set[(Int, Int)]

  /** The next generation: a live cell with 2 or 3 live neighbours lives, an
    * empty cell with exactly 3 comes alive.
    */
  def step(board: Board): Board =
    val neighbours = board.toList
      .flatMap((c, r) => for dc <- -1 to 1; dr <- -1 to 1 if dc != 0 || dr != 0 yield ((c + dc + Cols) % Cols, (r + dr + Rows) % Rows))
      .groupMapReduce(identity)(_ => 1)(_ + _)
    // .iterator: a Map's collect giving pairs would build a Map, one cell per column.
    neighbours.iterator.collect { case (cell, 3) => cell; case (cell, 2) if board(cell) => cell }.toSet

  val glider: Board = Set((1, 0), (2, 1), (0, 2), (1, 2), (2, 2))

  def main(args: Array[String]): Unit =
    val window = Window(Cols * Size, Rows * Size + 44, "Game of Life")
    val canvas = CustomWidget(0, 0, Cols * Size, Rows * Size)
    val run    = Button(8, Rows * Size + 8, 80, 28, "Start")
    val next   = Button(96, Rows * Size + 8, 80, 28, "Step")
    val clear  = Button(184, Rows * Size + 8, 80, 28, "Clear")
    val seed   = Button(272, Rows * Size + 8, 80, 28, "Gliders")
    val status = Frame(360, Rows * Size + 8, 115, 28)
    status.align = Align.Left | Align.Inside
    window.end()

    val gliders    = glider ++ glider.map((c, r) => (c + 10, r + 8))
    var board      = gliders
    var generation = 0
    var ticker: Option[Timeout] = None

    def show(): Unit =
      status.label = s"Gen. $generation, ${board.size} alive"
      canvas.redraw()
    def advance(): Unit =
      board = step(board)
      generation += 1
      show()

    canvas.draw({ c =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
      Draw.setDrawColor(Color.rgb(30, 30, 30))
      for (col, row) <- board do Draw.rectf(c.x + col * Size + 1, c.y + row * Size + 1, Size - 1, Size - 1)
    }, superDraw = false)
    canvas.handle { (c, event) =>
      if event == Event.Push then
        val cell = ((App.eventX - c.x) / Size, (App.eventY - c.y) / Size)
        board = if board(cell) then board - cell else board + cell
        show()
        true
      else false
    }
    run.setCallback { b =>
      ticker match
        case None =>
          ticker = Some(App.repeat(0.1)(_ => advance()))
          b.label = "Stop"
        case Some(t) =>
          t.cancel()
          ticker = None
          b.label = "Start"
    }
    next.setCallback(_ => advance())
    clear.setCallback { _ =>
      board = Set.empty
      generation = 0
      show()
    }
    seed.setCallback { _ =>
      board ++= gliders
      show()
    }

    show()
    window.show()
    App.run()
```

![Two gliders on the board after six steps](../screenshots/learn_recipes_game_of_life.png)

The game is a pure function, `step`, from one set of live cells to the next; the window only shows
the set and changes it. `draw` paints the cells (`superDraw = false`: the widget draws all of its
area), and the handle hook turns a click into a cell by dividing the mouse position by the cell size.
`App.repeat` runs the next generation every 0.1 s until its `Timeout` is cancelled.

### Show an image file

```scala
val image = SharedImage.load(harness.Assets("calc.jpg"))
frame.image = Some(image) // a copy: the frame owns it
image.close()
frame.image.get.scale(200, 200, proportional = true, canExpand = true)
```

From [rs/ImageExample.scala](../../examples/ports/src/main/scala/rs/ImageExample.scala). Set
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

From [rs/HelloSvg.scala](../../examples/ports/src/main/scala/rs/HelloSvg.scala).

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

From [rs/Fb.scala](../../examples/ports/src/main/scala/rs/Fb.scala) (a frame counter is left out).

### Render a widget to an image

```scala
Using.resource(ImageSurface(w, h)) { surf =>
  surf.draw(drawx)
  Using.resource(surf.image()) { img =>
    val px = img.toRgbData
```

From [fltkexamples/HowtoDrawAnX.scala](../../examples/ports/src/main/scala/fltkexamples/HowtoDrawAnX.scala),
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

### A stopwatch: something that updates on a timer

<!-- snippet: ../../examples/learn/src/main/scala/recipes/Stopwatch.scala -->
```scala
package recipes

import fltk.*

/** A stopwatch: Start/Stop and Reset. A repeating timer refreshes the
  * display ten times a second while it runs; the time shown comes from the
  * clock, not from counting the timer's ticks.
  */
object Stopwatch:
  def main(args: Array[String]): Unit =
    val window = Window(260, 140, "Stopwatch")
    val display = Frame(10, 10, 240, 60, "0:00.0")
    display.labelSize = 36
    val startStop = Button(10, 90, 115, 34, "Start")
    val reset     = Button(135, 90, 115, 34, "Reset")
    window.end()

    var ticker: Option[Timeout] = None // the running timer, while the stopwatch runs
    var startedAt = 0L                 // System.nanoTime when last started (or reset while running)
    var before    = 0L                 // nanoseconds counted before that
    def elapsed = before + (if ticker.isDefined then System.nanoTime - startedAt else 0L)
    def show(): Unit =
      val tenths = elapsed / 100_000_000
      display.label = f"${tenths / 600}%d:${tenths / 10 % 60}%02d.${tenths % 10}%d"

    startStop.setCallback { b =>
      ticker match
        case None =>
          startedAt = System.nanoTime
          ticker = Some(App.repeat(0.1)(_ => show()))
          b.label = "Stop"
        case Some(t) =>
          before = elapsed
          t.cancel() // a stopped stopwatch has no timer running
          ticker = None
          b.label = "Start"
          show()
    }
    reset.setCallback { _ =>
      before = 0
      startedAt = System.nanoTime
      show()
    }

    window.show()
    App.run()
```

![The stopwatch, reset](../screenshots/learn_recipes_stopwatch.png)

`App.repeat(0.1)` runs its function on the GUI thread every tenth of a second until the returned
`Timeout` is cancelled; Stop cancels it, so a stopped stopwatch uses no CPU. The time shown comes
from `System.nanoTime`, not from counting ticks: a timer runs late when the GUI is busy, and a
count would fall behind.

Timer functions run between events, like callbacks, so they may change widgets. Keep them short:
the window doesn't respond while one runs.

### Update the GUI from a worker thread

```scala
App.awakeCallback {
  box.label = s"Hello!\n$n"
  // ...
}
```

`App.awakeCallback` (and `App.execute`) run the block on the GUI thread; any thread may call them.
From [zfltk/ThreadAwake.scala](../../examples/ports/src/main/scala/zfltk/ThreadAwake.scala).

### Search as you type, once the typing pauses

<!-- snippet: ../../examples/learn/src/main/scala/recipes/DebouncedSearch.scala -->
```scala
package recipes

import fltk.*

/** Search as you type, but only once the typing pauses: each keystroke
  * cancels the pending search and starts a new 0.3 s timer, so a word typed
  * quickly is searched once. Worth it when a search is slow (a disk, a
  * network, a big collection); here it filters a list of fruit.
  */
object DebouncedSearch:
  val fruit = Vector("apple", "apricot", "avocado", "banana", "blackberry", "blueberry", "cherry",
    "clementine", "coconut", "cranberry", "date", "fig", "grape", "grapefruit", "guava", "kiwi",
    "lemon", "lime", "lychee", "mango", "melon", "nectarine", "orange", "papaya", "passion fruit",
    "peach", "pear", "pineapple", "plum", "pomegranate", "raspberry", "strawberry", "watermelon")

  def main(args: Array[String]): Unit =
    val window = Window(300, 330, "Search")
    val query  = Input(10, 10, 280, 28)
    query.when = CallbackTrigger.Changed // a callback on every keystroke
    val list   = Browser(10, 46, 280, 240)
    val status = Frame(10, 292, 280, 28)
    status.align = Align.Left | Align.Inside
    window.end()

    var pending: Option[Timeout] = None // the search waiting for the typing to pause
    var searches = 0

    def search(text: String): Unit =
      searches += 1
      val found = fruit.filter(_.contains(text.trim.toLowerCase))
      list.clear()
      found.foreach(list.add)
      status.label = s"${found.size} found (searches so far: $searches)"

    query.setCallback { q =>
      pending.foreach(_.cancel())
      val text = q.value // read now: by the time the timer runs it may have changed again
      pending = Some(App.addTimeout(0.3) { _ =>
        pending = None
        search(text)
      })
    }

    search("")
    window.show()
    App.run()
```

![The fruit list filtered by "ber", after two searches](../screenshots/learn_recipes_debounced_search.png)

With `CallbackTrigger.Changed` the field calls back on each keystroke. Instead of searching there, the
callback cancels the search still waiting and schedules a new one 0.3 s later, so typing "berry"
quickly searches once (this is called *debouncing*). The text is read when the key is typed and
passed to the timer. Nothing here needs a thread: the timer runs on the GUI thread, like the
callback. In the fp layer the same is fs2's `debounce` ([the fp version](#search-as-you-type-once-the-typing-pauses-fp)).

### A long task with a progress bar and Cancel

<!-- snippet: ../../examples/learn/src/main/scala/recipes/BackgroundTask.scala -->
```scala
package recipes

import java.util.concurrent.atomic.AtomicBoolean

import fltk.*

/** A long task on a worker thread, so the window stays responsive: the
  * worker reports its progress to a progress bar and checks a flag that the
  * Cancel button sets.
  */
object BackgroundTask:
  val steps = 100 // the work: 100 steps of 20 ms

  def main(args: Array[String]): Unit =
    val window   = Window(360, 130, "Long task")
    val progress = Progress(10, 10, 340, 30)
    progress.maximum = steps
    progress.selectionColor = Color.fromHex(0x4070c0) // the bar's colour
    val status = Frame(10, 45, 340, 30, "Press Start.")
    val start  = Button(150, 85, 95, 30, "Start")
    val cancel = Button(255, 85, 95, 30, "Cancel")
    cancel.deactivate()
    window.end()

    val stop = AtomicBoolean(false) // set on the GUI thread, read by the worker

    start.setCallback { _ =>
      stop.set(false)
      start.deactivate()
      cancel.activate()
      progress.value = 0
      status.label = "Working..."
      Thread { () =>
        var done = 0
        while done < steps && !stop.get do
          Thread.sleep(20) // one step of the slow work
          done += 1
          val n = done
          // Widgets only on the GUI thread: hand the update over.
          App.awakeCallback { progress.value = n; progress.label = s"$n %" }
        val result = if done == steps then "Done." else s"Cancelled at $done %."
        App.awakeCallback { status.label = result; start.activate(); cancel.deactivate() }
      }.start()
    }
    cancel.setCallback(_ => stop.set(true))
    window.setCallback { w => stop.set(true); w.hide() } // closing the window stops the work too

    window.show()
    App.run()
```

![The progress bar at 100 %](../screenshots/learn_recipes_background_task.png)

Work done in a callback freezes the window until it ends, so the task runs on a thread of its own.
The worker must not touch widgets: every widget call checks the thread and throws on any other.
`App.awakeCallback` hands a block to the GUI thread, which runs it soon, in order. The tasks wait in
this library's own queue, so it doesn't matter how many the worker sends.

Cancel only sets a flag. The worker checks it between steps and stops at the next one; work that
can't be interrupted can't be cancelled sooner. Closing the window sets the flag too, so the worker
doesn't keep the program running.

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

From [rs/ThreadsWindows.scala](../../examples/ports/src/main/scala/rs/ThreadsWindows.scala). See
[Threads and the event loop](concepts-threading.md).

## Look and feel

### A modern look, or a dark theme

<!-- snippet: ../../examples/learn/src/main/scala/recipes/ThemeSwitcher.scala -->
```scala
package recipes

import fltk.*

/** A few widgets under one of FLTK's schemes (the shapes and shading of boxes)
  * and a light or dark palette (the colours), both chosen while the window is
  * open.
  */
object ThemeSwitcher:
  type Rgb = (Int, Int, Int)

  /** The colours most widgets are drawn with. */
  final case class Palette(background: Rgb, background2: Rgb, foreground: Rgb, selection: Rgb):
    /** Makes these the app's colours and redraws every window. */
    def use(): Unit =
      def set(f: (Int, Int, Int) => Unit, rgb: Rgb): Unit = f.tupled(rgb)
      set(App.setBackground, background)       // windows, buttons, menus
      set(App.setBackground2, background2)     // inside text fields and lists
      set(App.setForeground, foreground)       // labels and text
      set(App.setSelectionColor, selection)    // selected text and items
      App.reloadScheme() // redraws every window (and redoes the plastic scheme's background)

  val darkPalette = Palette((45, 45, 48), (30, 30, 30), (230, 230, 230), (38, 79, 120))

  /** The colours in use now: read them before changing them, to go back later. */
  def currentPalette: Palette =
    Palette(Color.Background.toRgb, Color.Background2.toRgb, Color.Foreground.toRgb, Color.Selection.toRgb)

  def main(args: Array[String]): Unit =
    val light = currentPalette // FLTK's own colours, before anything changes them
    App.setScheme(Scheme.Gtk)

    val window = Window(360, 250, "Themes")
    val scheme = Choice(90, 20, 140, 30, "Scheme")
    val dark   = CheckButton(250, 20, 90, 30, "Dark")
    val name   = Input(90, 70, 250, 30, "Name")
    val volume = HorNiceSlider(90, 120, 250, 25, "Volume")
    val news   = CheckButton(90, 160, 220, 30, "Send me the newsletter")
    ReturnButton(240, 205, 100, 30, "OK")
    window.end()

    name.value = "Ada"
    volume.align = Align.Left
    volume.value = 0.7
    news.setChecked(true)
    scheme.addChoice(Scheme.values.mkString("|")) // Base|Gtk|Gleam|Plastic|Oxy
    scheme.value = Scheme.values.indexOf(App.scheme)

    scheme.setCallback(c => App.setScheme(Scheme.values(c.value)))
    dark.setCallback(d => (if d.isChecked then darkPalette else light).use())

    window.show()
    App.run()
```

![The gtk+ scheme with the dark palette](../screenshots/learn_recipes_theme_switcher.png)

A scheme changes how boxes are drawn: `Scheme.Gtk`, `Gleam`, `Plastic` and `Oxy` look newer than
FLTK's `Base`. `App.setScheme` can be called at any time and redraws every window. Colours are a
separate setting. Widgets refer to a few shared colours by number (background, background2 for text
fields, foreground, selection), so changing those with `App.setBackground` and friends recolours
every widget that still uses them; widgets you gave a colour of their own keep it.

FLTK has no "light theme" to go back to, so read the colours with `toRgb` before changing them, as
`currentPalette` does. After changing colours, `App.reloadScheme()` redraws the windows; the plastic
scheme also needs it to redo its background in the new colour. FLTK can't tell whether the system
is in dark mode.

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

From [rs/Prefs.scala](../../examples/ports/src/main/scala/rs/Prefs.scala). The file is written when
the root is closed ([Findings 10](../FINDINGS.md#10-preferences)).

## The fp layer

These use `import fltk.effect.*` inside a `FltkApp`. See [The fp layer](tutorial-fp.md) and
[Rules of the fp layer](concepts-fp-rules.md). The first four are whole programs in
`examples/learn/src/main/scala/fprecipes/` (run one with `examples/learn/run.sh fprecipes.Stopwatch`),
checked by `examples/fp/smoke.sh learn/fprecipes`; the others are excerpts.

### Search as you type, once the typing pauses (fp)

<!-- snippet: ../../examples/learn/src/main/scala/fprecipes/DebouncedSearch.scala -->
```scala
package fprecipes

import cats.effect.{IO, Ref, Resource}
import scala.concurrent.duration.*

import fltk.effect.*

/** Search as you type, once the typing pauses, in the fp layer: the field's
  * edits are a stream, and fs2's `debounce` passes on the last edit of a
  * burst once 0.3 s have gone by without another.
  */
object DebouncedSearch extends FltkApp.Simple:
  val fruit = Vector("apple", "apricot", "avocado", "banana", "blackberry", "blueberry", "cherry",
    "clementine", "coconut", "cranberry", "date", "fig", "grape", "grapefruit", "guava", "kiwi",
    "lemon", "lime", "lychee", "mango", "melon", "nectarine", "orange", "papaya", "passion fruit",
    "peach", "pear", "pineapple", "plum", "pomegranate", "raspberry", "strawberry", "watermelon")

  final case class Ui(window: Window, query: Input, list: Widget[fltk.Browser], status: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window   <- gui.window(300, 330, "Search")
      query    <- window.input(10, 10, 280, 28) // calls back on every edit
      list     <- window.child(fltk.Browser(10, 46, 280, 240))
      status   <- window.frame(10, 292, 280, 28)
      _        <- Resource.eval(status.setAlign(fltk.Align.Left | fltk.Align.Inside))
      searches <- Resource.eval(Ref[IO].of(0))
      search    = (text: String) =>
                    searches.updateAndGet(_ + 1).flatMap { n =>
                      val found = fruit.filter(_.contains(text.trim.toLowerCase))
                      list.exec { l => l.clear(); found.foreach(f => l.add(f)) } >>
                        status.setLabel(s"${found.size} found (searches so far: $n)")
                    }
      _        <- Resource.eval(search("") >> window.show)
      edits    <- query.subscribeCallbacks(_.value)
      _        <- edits.debounce(300.millis).foreach(search).compile.drain.background
    yield Ui(window, query, list, status)

  def run(gui: Gui): IO[Unit] = ui(gui).use(_.window.closeRequested)
```

![The fruit list filtered by "ber"](../screenshots/learn_fprecipes_debounced_search.png)

The fp version of [the core recipe](#search-as-you-type-once-the-typing-pauses). `window.input` makes
a field that calls back on every edit, and `subscribeCallbacks(_.value)` turns the edits into a
stream of texts. fs2's `debounce(300.millis)` waits after each text: a new one within 0.3 s replaces
it, so only the last text of a burst of typing gets through. Each search runs in `IO` and writes the
widgets through `exec`. The stream runs in the background for as long as the UI resource is in use.

### A stopwatch: a timer that runs only while it's needed

<!-- snippet: ../../examples/learn/src/main/scala/fprecipes/Stopwatch.scala -->
```scala
package fprecipes

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.effect.*

/** A stopwatch as model / update / view, with a timer that runs only while
  * the model says so: `Mvu.withSubscriptions` starts the "tick" stream when
  * the watch starts and cancels it when it stops.
  */
object Stopwatch extends FltkApp.Simple:
  final case class Model(running: Boolean = false, tenths: Long = 0)

  enum Msg:
    case StartStop, Reset, Tick

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.StartStop => m.copy(running = !m.running)
    case Msg.Reset     => m.copy(tenths = 0)
    // A tick sent just before the watch stopped can arrive after: ignore it.
    case Msg.Tick      => if m.running then m.copy(tenths = m.tenths + 1) else m

  /** The streams that should run for model `m`, by name. */
  def subscriptions(m: Model): Map[String, Stream[IO, Msg]] =
    if m.running then Map("tick" -> Stream.fixedRate[IO](100.millis).as(Msg.Tick)) else Map.empty

  def time(tenths: Long): String = f"${tenths / 600}%02d:${tenths / 10 % 60}%02d.${tenths % 10}"

  final case class Ui(window: Window, shown: Frame, startStop: Button, reset: Button, mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window    <- gui.window(260, 130, "Stopwatch")
      shown     <- window.frame(10, 10, 240, 60)
      startStop <- window.button(10, 80, 115, 36)
      reset     <- window.button(135, 80, 115, 36, "Reset")
      _         <- Resource.eval(shown.setLabelSize(36) >> window.show)
      starts    <- startStop.subscribeCallbacks(_ => Msg.StartStop)
      resets    <- reset.subscribeCallbacks(_ => Msg.Reset)
      view       = (prev: Option[Model], m: Model) =>
                     View(gui)(
                       View.field(prev, m)(_.tenths)(t => shown.core.label = time(t)),
                       View.field(prev, m)(_.running)(r => startStop.core.label = if r then "Stop" else "Start"),
                     )
      mvu       <- Mvu.withSubscriptions(Model(), starts.merge(resets))(update)(view)(subscriptions)
    yield Ui(window, shown, startStop, reset, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
```

![The stopwatch at zero](../screenshots/learn_fprecipes_stopwatch.png)

`Mvu.withSubscriptions` is `Mvu` plus a function from the model to the streams that should be running,
by name. After each view it starts the streams whose names are new and cancels those whose names
are gone: the "tick" stream exists only while the watch runs, and stopping it stops the timer, with
no `Timeout` to keep and cancel by hand. A tick sent just before the stop can still arrive after it,
so `update` ignores ticks while stopped. Counting ticks is as accurate as the timer; for exact times,
keep the start time (`IO.monotonic`) in the model instead.

### Dice: handle a click inside its callback, and run an effect

<!-- snippet: ../../examples/learn/src/main/scala/fprecipes/DiceRoller.scala -->
```scala
package fprecipes

import cats.effect.{IO, Resource}
import cats.effect.std.Random
import scala.concurrent.duration.*

import fltk.effect.*

/** Model / update / view on the GUI thread (`Mvu.sync`): a click is handled
  * inside its callback, so when the callback returns the Roll button is
  * already inactive, and a second click can't start a second roll. The roll
  * itself is a command: an effect whose result comes back as a message.
  */
object DiceRoller extends FltkApp.Simple:
  final case class Model(rolling: Boolean = false, last: Option[Int] = None, history: List[Int] = Nil)

  enum Msg:
    case Roll
    case Rolled(n: Int)

  def update(random: Random[IO])(m: Model, msg: Msg): (Model, Cmd[Msg]) = msg match
    case Msg.Roll if m.rolling => (m, Cmd.none)
    case Msg.Roll              =>
      (m.copy(rolling = true), Cmd.perform(IO.sleep(400.millis) >> random.betweenInt(1, 7).map(Msg.Rolled(_))))
    case Msg.Rolled(n)         => (Model(rolling = false, Some(n), (n :: m.history).take(10)), Cmd.none)

  final case class Ui(window: Window, face: Frame, roll: Button, history: Frame, mvu: SyncMvu[Model, Msg])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window  <- gui.window(260, 170, "Dice")
      face    <- window.frame(10, 10, 240, 80)
      roll    <- window.button(80, 100, 100, 30, "Roll")
      history <- window.frame(10, 135, 240, 25)
      _       <- Resource.eval(face.setLabelSize(48) >> window.show)
      random  <- Resource.eval(Random.scalaUtilRandom[IO])
      // The view is core code, run on the GUI thread right after update.
      view     = (prev: Option[Model], m: Model) =>
                   roll.core.active = !m.rolling
                   face.core.label = if m.rolling then "..." else m.last.fold("?")(_.toString)
                   history.core.label = m.history.mkString(" ")
      mvu     <- Mvu.sync(gui, Model())(update(random))(view)
      _       <- Resource.eval(roll.exec(_.setCallback(_ => mvu.dispatch(Msg.Roll))))
    yield Ui(window, face, roll, history, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, ui.mvu.failed).void)
```

![The dice after two rolls](../screenshots/learn_fprecipes_dice_roller.png)

`Mvu` handles messages on a fiber, so for a moment after a click the window still shows the old
model; a quick second click can come in that moment. `Mvu.sync` runs `update` and the view inside
the callback, on the GUI thread, so when the click's callback returns the button is already
inactive. Its `update` returns the next model and a `Cmd`: effects to run afterwards (here a delay
and a random number), whose results come back as messages. The view is core code (`roll.core`), since
it runs on the GUI thread.

### A list whose rows follow the model (fp)

<!-- snippet: ../../examples/learn/src/main/scala/fprecipes/TodoList.scala -->
```scala
package fprecipes

import cats.effect.{IO, Resource}
import fs2.Stream
import fs2.concurrent.SignallingRef

import fltk.effect.*

/** A to-do list with a check box per item, in the fp layer: the model is a
  * list of to-dos, and `keyedChildren` keeps one row per to-do, by id. A row
  * that stays keeps its widget (and so its tick and focus); a removed one is
  * deleted; a new one is made.
  */
object TodoList extends FltkApp.Simple:
  final case class Todo(id: Int, text: String, done: Boolean = false)
  final case class Model(todos: Vector[Todo], nextId: Int)

  enum Msg:
    case Add(text: String)
    case Toggle(id: Int, done: Boolean)
    case RemoveDone

  val start = Model(Vector(Todo(1, "Buy bread"), Todo(2, "Water the plants"), Todo(3, "Call Ana")), 4)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Add(text) if text.trim.isEmpty => m
    case Msg.Add(text)       => Model(m.todos :+ Todo(m.nextId, text.trim), m.nextId + 1)
    case Msg.Toggle(id, d)   => m.copy(todos = m.todos.map(t => if t.id == id then t.copy(done = d) else t))
    case Msg.RemoveDone      => m.copy(todos = m.todos.filterNot(_.done))

  /** A row: a check box whose clicks become Toggle messages. */
  def row(rows: Widget[fltk.Pack], toggles: Emitter[Msg])(id: Int, text: String): Resource[IO, Widget[fltk.CheckButton]] =
    for
      box    <- rows.child { val b = fltk.CheckButton(0, 0, 280, 24); b.label = fltk.Labels.escape(text); b }
      clicks <- box.subscribeCallbacks(b => Msg.Toggle(id, b.value))
      _      <- clicks.foreach(toggles.send).compile.drain.background
    yield box

  final case class Ui(window: Window, entry: Widget[fltk.Input], add: Widget[fltk.ReturnButton],
      rows: Widget[fltk.Pack], status: Frame, removeDone: Button, shown: KeyedChildren[(Int, String)], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window     <- gui.window(320, 300, "To do")
      entry      <- window.child(fltk.Input(10, 10, 220, 28))
      add        <- window.child(fltk.ReturnButton(240, 10, 70, 28, "Add"))
      // The rows: a Pack stacks them (and grows to fit them) in a Scroll,
      // which shows a scrollbar when they don't fit. The frame is the
      // Scroll's: a Pack draws its own box over its children.
      area       <- window.child { val s = fltk.Scroll(10, 48, 300, 170); s.box = fltk.BoxType.DownBox; s }
      rows       <- area.child(fltk.Pack(12, 50, 280, 166))
      status     <- window.frame(10, 224, 300, 24)
      removeDone <- window.button(10, 258, 140, 30, "Remove done")
      _          <- Resource.eval(status.setAlign(fltk.Align.Left | fltk.Align.Inside) >> window.show)
      // The rows follow a list of keys: a to-do's id, and its text (which
      // never changes). Its tick isn't in the key: the check box has it.
      keys       <- Resource.eval(SignallingRef[IO].of(List.empty[(Int, String)]))
      toggles    <- Emitter[Msg]
      shown      <- rows.keyedChildren(keys)((id, text) => row(rows, toggles)(id, text))
      adds       <- add.subscribeCallbacks(_ => Msg.Add(entry.core.value)) // read in the callback
      removes    <- removeDone.subscribeCallbacks(_ => Msg.RemoveDone)
      view        = (prev: Option[Model], m: Model) =>
                      keys.set(m.todos.map(t => (t.id, t.text)).toList) >>
                        View(gui)(
                          View.field(prev, m)(_.nextId)(_ => entry.core.value = ""), // added: clear the field
                          View.field(prev, m)(_.todos) { todos =>
                            status.core.label = s"${todos.count(_.done)} of ${todos.size} done"
                            removeDone.core.active = todos.exists(_.done)
                          },
                        )
      mvu        <- Mvu(start, Stream(adds, removes, toggles.stream).parJoinUnbounded)(update)(view)
    yield Ui(window, entry, add, rows, status, removeDone, shown, mvu)

  def run(gui: Gui): IO[Unit] =
    ui(gui).use(ui => IO.race(ui.window.closeRequested, IO.race(ui.mvu.failed, ui.shown.failed)).void)
```

![The to-do list with one item ticked](../screenshots/learn_fprecipes_todo_list.png)

`keyedChildren` keeps one child of a group per key, in the order of a `Signal` of keys: a new key's
child is made with the function given, a gone key's child is deleted, and a key that stays keeps its
widget, moved if the order changed. Here the key is a to-do's id and text, and the view sets the keys
from the model; a row keeps its tick (and its focus) when other rows come and go, which rebuilding
the list would lose. Each row's clicks go to the update through an `Emitter`, merged with the other
messages. The rows are stacked by a `Pack` in a `Scroll`; the frame is drawn by the Scroll, because a
Pack draws its own box over its children
([FINDINGS §14](../FINDINGS.md#14-seen-while-writing-the-recipes)).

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
