# The 7GUIs: seven classic tasks

[7GUIs](https://eugenkiss.github.io/7guis/tasks/) is a set of seven small programs, each built
around a problem most GUIs run into: keeping state, two fields that update each other, constraints
between widgets, a timer running while the user works, a list with a form, undo, and a spreadsheet.
They come in order of difficulty, and every toolkit can be compared on the same seven.

Tasks 1 to 5 were ported earlier from [go-fltk](https://github.com/pwiecz/go-fltk/tree/main/examples/7GUIs)
(MIT). This chapter says what each one teaches and links to its code rather than copying it: those
files carry go-fltk's notice. Tasks 6 and 7, the two hardest, were written for this tutorial from
the task descriptions alone. They're CC0, and shown whole below.

```sh
examples/ports/run.sh sevenguis.Counter          # also sevenguis.Temperature, sevenguis.FlightBooker,
                                                 # sevenguis.Timer, go.Crud
examples/learn/run.sh circledrawer.CircleDrawer
examples/learn/run.sh cells.Cells
```

Their checks: `examples/upstream/smoke.sh 'sevenguis|go/crud'`. Tasks 1 to 5 also have fp versions
(`examples/fp`, see [fp and core side by side](../FP-VS-CORE.md)), which must draw exactly like the
core ones.

## 1. Counter

A text field showing a number, and a button that adds one.
[Code](../../examples/ports/src/main/scala/sevenguis/Counter.scala),
[catalog entry](../EXAMPLES.md#sevenguis-counter).

- **State is a plain `var`** captured by the button's callback, and the callback writes it into the
  `Output`. Nothing else is needed for a single number.
- A `Flex` row places the two widgets, so they are created with zero sizes.

## 2. Temperature converter

Two fields, Celsius and Fahrenheit. Typing in either converts into the other.
[Code](../../examples/ports/src/main/scala/sevenguis/Temperature.scala),
[catalog entry](../EXAMPLES.md#sevenguis-temperature).

- **`when = CallbackTrigger.Changed`** runs a field's callback on every keystroke, not only on Enter.
- **No feedback loop:** setting `value` from code doesn't run the other field's callback, so the
  two fields can't keep updating each other.
- **Invalid input** (`value.toDoubleOption` is `None`) leaves the other field as it was.

## 3. Flight booker

A one-way or return flight, with dates typed as `dd.MM.yyyy`. An invalid date turns red, and Book is
active only for a booking that makes sense.
[Code](../../examples/ports/src/main/scala/sevenguis/FlightBooker.scala),
[catalog entry](../EXAMPLES.md#sevenguis-flight-booker).

- **One `update()` decides everything:** which field is active, which is red, and whether Book can
  be clicked. Every callback calls it, so no combination of edits can leave the window
  inconsistent.
- `active`, `color` (followed by `redraw()`), and a `Choice` whose items have no callbacks of their
  own, so picking one runs the `Choice`'s callback.

## 4. Timer

A progress bar fills up over a duration set with a slider, and Reset starts it again. The timer
must keep running while the user drags the slider.
[Code](../../examples/ports/src/main/scala/sevenguis/Timer.scala),
[catalog entry](../EXAMPLES.md#sevenguis-timer).

- **A thread ticks, and the GUI thread updates the widgets:** the thread only measures time and
  hands each update to `App.awakeCallback`. [Timers and threads](tutorial-timers-threads.md)
  explains why widgets must only be touched on the GUI thread.
- The elapsed time is added up between ticks and stops at the duration. Raising the duration
  resumes it from there.

## 5. CRUD

A list of names with a filter, a form for one name, and Create, Update and Delete buttons.
[Code](../../examples/ports/src/main/scala/go/Crud.scala),
[catalog entry](../EXAMPLES.md#go-crud).

- **The data lives apart from the widgets**, in a small `DataBase` class. The panel reads from it
  after every change and never stores names itself.
- A `HoldBrowser` shows the list. Nested `Flex` rows and columns lay out the panel and resize it.

## 6. Circle drawer

Clicking an empty spot of the canvas adds a circle. The circle under the mouse is filled.
Right-clicking it offers *Adjust diameter...*, which opens a small window with a slider. Undo and
Redo walk through the changes, and a whole slider drag counts as one change.

The model holds the circles and their history, and doesn't know about widgets:

<!-- snippet: ../../examples/learn/src/main/scala/circledrawer/Circles.scala -->
```scala
package circledrawer

/** A circle: its centre and diameter, in pixels from the canvas's corner. */
final case class Circle(x: Int, y: Int, diameter: Int):
  def distance(px: Int, py: Int): Double = math.hypot(px - x, py - y)
  def contains(px: Int, py: Int): Boolean = distance(px, py) <= diameter / 2.0

/** The circles and the history behind Undo and Redo, as plain data. Each
  * history entry is the whole list as it was: simple, and cheap enough for a
  * few hundred circles. No widgets here, so it can be tried on its own.
  */
final case class Circles(
    all: Vector[Circle] = Vector.empty,
    undos: List[Vector[Circle]] = Nil,
    redos: List[Vector[Circle]] = Nil,
):
  /** The circle under (x, y) whose centre is nearest, if any. */
  def at(x: Int, y: Int): Option[Int] =
    all.indices.filter(all(_).contains(x, y)).minByOption(all(_).distance(x, y))

  /** A new circle; one step of history. A change forgets what Redo would redo. */
  def add(c: Circle): Circles = Circles(all :+ c, all :: undos, Nil)

  /** Circle `i` with another diameter, and no history: a slider calls this on
    * every move, and only the last diameter counts (see [[commit]]).
    */
  def resize(i: Int, diameter: Int): Circles = copy(all = all.updated(i, all(i).copy(diameter = diameter)))

  /** Makes everything since `before` one step of history, if anything changed. */
  def commit(before: Vector[Circle]): Circles =
    if before == all then this else Circles(all, before :: undos, Nil)

  def canUndo: Boolean = undos.nonEmpty
  def canRedo: Boolean = redos.nonEmpty

  def undo: Circles = undos match
    case last :: older => Circles(last, older, all :: redos)
    case Nil           => this

  def redo: Circles = redos match
    case next :: later => Circles(next, all :: undos, later)
    case Nil           => this
```

- **The history is a list of snapshots.** `Vector[Circle]` is immutable, so keeping the previous
  list costs one reference. Undo moves the current list to the redo stack, and any new change
  clears that stack.
- **`resize` makes no history and `commit` does.** The slider calls `resize` on every move. Closing
  the slider's window calls `commit` with the list from before, so the whole adjustment is one
  step, and an unchanged diameter is none.

The window:

<!-- snippet: ../../examples/learn/src/main/scala/circledrawer/CircleDrawer.scala -->
```scala
package circledrawer

import fltk.*

/** The 7GUIs Circle Drawer. A left click on an empty spot of the canvas adds a
  * circle; the circle under the mouse is filled; a right click on it offers to
  * change its diameter with a slider. Undo and Redo walk the history.
  *
  * The window is a class so that what a click does is a method: the event
  * handler only turns events into calls of `click`, `hover` and `adjust`.
  */
final class CircleDrawer:
  var circles = Circles()
  /** The circle under the mouse, drawn filled. */
  var selected: Option[Int] = None
  /** While its diameter is being adjusted, a circle stays filled. */
  private var adjusting = false

  val window = Window(400, 340, "Circle Drawer")
  val undo   = Button(110, 10, 80, 30, "Undo")
  val redo   = Button(210, 10, 80, 30, "Redo")
  val canvas = Frame(10, 50, 380, 280)
  canvas.box = BoxType.DownBox
  canvas.color = Color.White
  window.end()

  undo.setCallback(_ => change(circles.undo))
  redo.setCallback(_ => change(circles.redo))
  change(circles)

  // The box first (FLTK draws it), then the circles, clipped to its inside.
  canvas.draw { c =>
    Draw.clipped(c.x + 2, c.y + 2, c.w - 4, c.h - 4) {
      for (circle, i) <- circles.all.zipWithIndex do
        val d      = circle.diameter
        val (x, y) = (c.x + circle.x - d / 2, c.y + circle.y - d / 2)
        if selected.contains(i) then
          Draw.setDrawColor(Color.Dark1)
          Draw.pie(x, y, d, d, 0, 360)
        Draw.setDrawColor(Color.Black)
        Draw.arc(x, y, d, d, 0, 360)
    }
  }

  // Positions relative to the canvas. Returning true from Enter asks FLTK
  // for the Move events that follow.
  canvas.handle { (c, event) =>
    val (x, y) = (App.eventX - c.x, App.eventY - c.y)
    event match
      case Event.Enter | Event.Move   => hover(x, y); true
      case Event.Leave                => hover(-1, -1); true
      case Event.Push if App.eventButton == 1 => click(x, y); true // left button
      case Event.Push if App.eventButton == 3 =>                   // right button
        for i <- selected do
          val menu = MenuItem("Adjust diameter...")
          try if menu.popup(App.eventX, App.eventY).isDefined then adjust(i)
          finally menu.close()
        true
      case _ => false
  }

  /** The circles become `next`: after Undo, Redo or a change. */
  private def change(next: Circles): Unit =
    circles = next
    selected = selected.filter(_ < circles.all.size)
    undo.active = circles.canUndo
    redo.active = circles.canRedo
    canvas.redraw()

  /** The mouse is at (x, y): fill the circle under it. */
  def hover(x: Int, y: Int): Unit =
    val under = circles.at(x, y)
    if !adjusting && under != selected then
      selected = under
      canvas.redraw()

  /** A left click at (x, y): a new circle, unless one is already there. */
  def click(x: Int, y: Int): Unit =
    if circles.at(x, y).isEmpty then
      change(circles.add(Circle(x, y, 30)))
      selected = circles.at(x, y)

  /** A window with a slider for circle `i`'s diameter. The circle follows the
    * slider; closing the window makes the last diameter one step of history.
    * It's modal: the main window ignores clicks until it's closed, and the
    * mouse leaving the canvas for it doesn't unfill the circle.
    */
  def adjust(i: Int): Window =
    val before = circles.all
    val circle = circles.all(i)
    adjusting = true
    selected = Some(i)
    val dialog = Window(320, 90, "Adjust diameter")
    Frame(10, 10, 300, 25, s"Adjust the diameter of the circle at (${circle.x}, ${circle.y}).")
    val slider = HorValueSlider(10, 45, 300, 25)
    slider.minimum = 4
    slider.maximum = 200
    slider.step = 1
    slider.value = circle.diameter
    slider.setCallback(s => change(circles.resize(i, s.value.toInt)))
    dialog.end()
    dialog.setCallback { d =>
      adjusting = false
      change(circles.commit(before))
      d.hide()
      d.delete()
    }
    dialog.makeModal(true)
    dialog.show()
    dialog

object CircleDrawer:
  def main(args: Array[String]): Unit =
    CircleDrawer().window.show()
    App.run()
```

![Circle drawer](../screenshots/learn_sevenguis_circle_drawer.png)

- **The canvas is a `Frame` with two hooks.** `draw` runs after FLTK has drawn the white box, and
  draws the circles clipped to its inside. `handle` receives the mouse events.
- **`Event.Enter` must return `true`.** FLTK only sends `Move` events to a widget that accepted the
  `Enter` before them. `App.eventX` and `App.eventY` are window coordinates, so the handler
  subtracts the canvas's position.
- **`App.eventButton`**: 1 is the left button and 3 the right one.
- **The popup menu** is a standalone `MenuItem` array. `popup` returns the item picked, or `None`,
  and `close()` frees the array afterwards.
- **The slider's window is modal** (`makeModal(true)`), so the main window ignores clicks until it
  closes. Its callback runs when the user closes it, then hides and deletes it. Showing it sends
  the canvas mouse events as the mouse leaves for the new window. That's why `hover` ignores the
  mouse while a circle is being adjusted, which keeps that circle filled.
- **The window is a class whose methods are the actions** (`click`, `hover`, `adjust`). The event
  handler only translates events into those calls. The check calls the same methods, since it
  can't move a mouse. It then draws the canvas into an `ImageSurface` and reads the pixels.

## 7. Cells

A spreadsheet with columns A to Z and rows 0 to 99. Double-clicking a cell shows what was typed
there. Enter stores the edit, and every cell that depends on it is recomputed. A cell holds a
number, a text, or a formula after `=`:

```text
=A1 + 2*(B3 - 1)        =SUM(A0:A9)        =MAX(B1, C2:D4, 10)        =AVG(A0:A3)
```

The parser turns a cell's text into a `Formula`, a tree:

<!-- snippet: ../../examples/learn/src/main/scala/cells/Formula.scala -->
```scala
package cells

/** A cell's address: column 0-25 (A-Z), row 0-99. */
final case class Cell(col: Int, row: Int):
  def name: String = s"${('A' + col).toChar}$row"

object Cell:
  val Cols = 26
  val Rows = 100

/** What a cell holds, parsed. Anything that doesn't start with "=" is a
  * number or a text; after "=" comes an expression:
  * `=A1 + 2*(B3 - 1)`, `=SUM(A0:A9)`, `=MAX(A1, B2:C4, 10)`.
  */
enum Formula:
  case Empty
  case Number(n: Double)
  case Text(s: String)
  case Ref(cell: Cell)
  case Range(from: Cell, to: Cell) // only as a function's argument
  case Neg(e: Formula)
  case Op(op: Char, left: Formula, right: Formula) // + - * /
  case Call(fn: String, args: List[Formula])
  case Invalid(why: String)

  /** The cells this formula reads. */
  def refs: Set[Cell] = this match
    case Ref(c)          => Set(c)
    case Range(a, b)     =>
      (for col <- a.col min b.col to (a.col max b.col); row <- a.row min b.row to (a.row max b.row)
       yield Cell(col, row)).toSet
    case Neg(e)          => e.refs
    case Op(_, l, r)     => l.refs ++ r.refs
    case Call(_, args)   => args.flatMap(_.refs).toSet
    case _               => Set.empty

object Formula:
  val Functions = Set("SUM", "PROD", "AVG", "MIN", "MAX")

  def parse(text: String): Formula =
    val t = text.trim
    if t.isEmpty then Empty
    else if t.startsWith("=") then
      try
        val p = Parser(t.drop(1).toUpperCase)
        val e = p.expr()
        p.end()
        e
      catch case e: IllegalArgumentException => Invalid(e.getMessage)
    else t.toDoubleOption.fold(Text(text))(Number(_))

  /** A recursive-descent parser: one method per rule, lowest precedence first.
    * expr = term (("+" | "-") term)*; term = factor (("*" | "/") factor)*;
    * factor = "-" factor | number | cell | cell ":" cell | NAME "(" args ")" | "(" expr ")"
    */
  private final class Parser(s: String):
    private var i = 0
    private def peek: Char = { while i < s.length && s(i) == ' ' do i += 1; if i < s.length then s(i) else '\u0000' }
    private def fail(what: String) = throw IllegalArgumentException(s"$what at ${i + 2}")
    private def expect(c: Char): Unit = if peek == c then i += 1 else fail(s"'$c' expected")
    def end(): Unit = if peek != '\u0000' then fail(s"unexpected '$peek'")

    def expr(): Formula =
      var e = term()
      while peek == '+' || peek == '-' do { val op = s(i); i += 1; e = Op(op, e, term()) }
      e

    private def term(): Formula =
      var e = factor(range = false)
      while peek == '*' || peek == '/' do { val op = s(i); i += 1; e = Op(op, e, factor(range = false)) }
      e

    private def factor(range: Boolean): Formula = peek match
      case '-' => i += 1; Neg(factor(range = false))
      case '(' => i += 1; val e = expr(); expect(')'); e
      case c if c.isDigit || c == '.' =>
        val start = i
        while i < s.length && (s(i).isDigit || s(i) == '.') do i += 1
        s.substring(start, i).toDoubleOption match
          case Some(n) => Number(n)
          case None    => fail("bad number")
      case c if c.isLetter =>
        val name = word()
        if peek == '(' then call(name)
        else
          val from = cell(name)
          if range && peek == ':' then { i += 1; Range(from, cell(word())) } else Ref(from)
      case _ => fail("a value expected")

    private def word(): String =
      peek // skips spaces
      val start = i
      while i < s.length && s(i).isLetterOrDigit do i += 1
      s.substring(start, i)

    private def cell(word: String): Cell =
      val row = word.drop(1).toIntOption
      if word.length >= 2 && word(0) >= 'A' && word(0) <= 'Z' && row.exists(r => r >= 0 && r < Cell.Rows) then
        Cell(word(0) - 'A', row.get)
      else fail(s"no cell $word")

    private def call(fn: String): Formula =
      if !Functions(fn) then fail(s"no function $fn")
      expect('(')
      val args = List.newBuilder[Formula]
      args += argument()
      while peek == ',' do { i += 1; args += argument() }
      expect(')')
      Call(fn, args.result())

    // An argument is a range or an expression; a range starts like a cell.
    private def argument(): Formula =
      val start = i
      factor(range = true) match
        case r: Range if peek == ',' || peek == ')' => r
        case _ => i = start; expr()
```

- **A recursive-descent parser has one method per grammar rule**, lowest precedence first: `expr`
  handles `+` and `-` between `term`s, and `term` handles `*` and `/` between `factor`s. So
  `1+2*3` is `1+(2*3)`, and `1-2-3` is `(1-2)-3`.
- A mistake throws inside the parser and becomes `Invalid`, which the cell shows as `#ERROR`.
- `refs` lists the cells a formula reads, which is what propagation needs.

The sheet keeps each cell's text, formula and value, and recomputes values when a cell changes:

<!-- snippet: ../../examples/learn/src/main/scala/cells/Sheet.scala -->
```scala
package cells

import java.math.MathContext

import scala.collection.mutable

/** What a cell shows. */
enum Value:
  case Empty
  case Number(n: Double)
  case Text(s: String)
  case Error(why: String)

  def show: String = this match
    case Empty     => ""
    case Number(n) =>
      if n.isNaN || n.isInfinite then "#NUM"
      else if n.isWhole && n.abs < 1e15 then n.toLong.toString
      else BigDecimal(n).round(MathContext(10)).bigDecimal.stripTrailingZeros.toString // 10 digits
    case Text(s)   => s
    case Error(w)  => w

/** The spreadsheet as plain data: what was typed in each cell, its parsed
  * formula and its value. `set` recomputes the changed cell and the cells that
  * depend on it, directly or not, and nothing else.
  */
final case class Sheet(
    texts: Map[Cell, String] = Map.empty,
    formulas: Map[Cell, Formula] = Map.empty,
    values: Map[Cell, Value] = Map.empty,
):
  def text(c: Cell): String   = texts.getOrElse(c, "")
  def value(c: Cell): Value   = values.getOrElse(c, Value.Empty)

  /** The cells whose formulas read `c`, and the cells that read those, and so on. */
  def dependents(c: Cell): Set[Cell] =
    val readers = formulas.toList.flatMap((cell, f) => f.refs.map(_ -> cell)).groupMap(_._1)(_._2)
    val found = mutable.Set.empty[Cell]
    def visit(x: Cell): Unit = for r <- readers.getOrElse(x, Nil) if found.add(r) do visit(r)
    visit(c)
    found.toSet

  /** Cell `c` now holds `text`. */
  def set(c: Cell, text: String): Sheet =
    val formula = Formula.parse(text)
    val next = Sheet(
      if text.isBlank then texts - c else texts.updated(c, text),
      if formula == Formula.Empty then formulas - c else formulas.updated(c, formula),
      values,
    )
    next.recompute(next.dependents(c) + c)

  private def recompute(stale: Set[Cell]): Sheet =
    val fresh = mutable.Map.empty[Cell, Value]
    // `path`: the cells being computed, to catch a cell that reads itself.
    def valueOf(c: Cell, path: Set[Cell]): Value =
      if !stale(c) then value(c)
      else if path(c) then Value.Error("#CYCLE")
      else fresh.getOrElseUpdate(c, eval(formulas.getOrElse(c, Formula.Empty), path + c))

    def eval(f: Formula, path: Set[Cell]): Value =
      def num(f: Formula): Either[Value, Double] = eval(f, path) match
        case Value.Number(n) => Right(n)
        case Value.Empty     => Right(0)
        case e: Value.Error  => Left(e)
        case Value.Text(_)   => Left(Value.Error("#VALUE"))
      f match
        case Formula.Empty      => Value.Empty
        case Formula.Number(n)  => Value.Number(n)
        case Formula.Text(s)    => Value.Text(s)
        case Formula.Invalid(_) => Value.Error("#ERROR")
        case Formula.Ref(c)     => valueOf(c, path)
        case Formula.Range(_, _) => Value.Error("#VALUE") // a range outside a function
        case Formula.Neg(e)     => num(e).fold(identity, n => Value.Number(-n))
        case Formula.Op(op, l, r) =>
          (for a <- num(l); b <- num(r) yield (a, b)).fold(identity, (a, b) => op match
            case '+' => Value.Number(a + b)
            case '-' => Value.Number(a - b)
            case '*' => Value.Number(a * b)
            case _   => if b == 0 then Value.Error("#DIV/0") else Value.Number(a / b))
        case Formula.Call(fn, args) =>
          // A range gives the numbers in it (empty cells and texts are left
          // out); any other argument gives its value.
          val values = args.flatMap {
            case r: Formula.Range => r.refs.toList.map(valueOf(_, path)).filter {
                case _: Value.Number | _: Value.Error => true
                case _                                => false
              }
            case a                => List(eval(a, path))
          }
          values.collectFirst { case e: Value.Error => e }.getOrElse {
            val ns = values.collect { case Value.Number(n) => n }
            fn match
              case "SUM"  => Value.Number(ns.sum)
              case "PROD" => Value.Number(ns.product)
              case _ if ns.isEmpty => Value.Error("#VALUE")
              case "AVG"  => Value.Number(ns.sum / ns.size)
              case "MIN"  => Value.Number(ns.min)
              case _      => Value.Number(ns.max)
          }

    val updated = stale.toList.map(c => c -> valueOf(c, Set.empty))
    copy(values = updated.foldLeft(values) {
      case (vs, (c, Value.Empty)) => vs - c
      case (vs, (c, v))           => vs.updated(c, v)
    })
```

- **Only what a change affects is recomputed:** the changed cell, plus `dependents`, the cells
  that read it directly or through others. Every other cell keeps its value.
- **Order comes for free:** `valueOf` computes a stale cell the first time something asks for it,
  and remembers it (`fresh`), so a cell's inputs are always ready before the cell itself.
- **Cycles** (`A0` reads `B0`, which reads `A0`) are caught by `path`, the cells being computed
  right now. A cell already on the path reads as `#CYCLE`. Changing any cell of the cycle
  recomputes all of them, so fixing one fixes all.
- Empty cells count as 0 in arithmetic. Ranges leave empty cells and texts out of a sum.

The window is a `Table` that draws the values and an `Input` that edits them:

<!-- snippet: ../../examples/learn/src/main/scala/cells/Cells.scala -->
```scala
package cells

import fltk.*

/** The 7GUIs Cells: a spreadsheet of columns A-Z and rows 0-99. A double
  * click on a cell puts an input field over it, holding what was typed there;
  * Enter (or a click on another cell) stores it, and every cell that depends
  * on it is recomputed. Escape gives up.
  */
final class Cells:
  var sheet = Sheet()
  private var editing: Option[Cell] = None

  val window = Window(640, 400, "Cells")
  val table  = Table(0, 0, 640, 400)
  table.rows = Cell.Rows
  table.cols = Cell.Cols
  table.rowHeader = true
  table.rowHeaderWidth = 40
  table.colHeader = true
  table.setColWidthAll(90)
  table.setRowHeightAll(24)
  // Made inside the table, so it scrolls with the cells.
  val input = Input()
  input.hide()
  input.when = CallbackTrigger.EnterKeyAlways
  input.setCallback(_ => commit())
  input.handle { (_, event) =>
    event == Event.KeyDown && App.eventKey == Key.Escape && { cancel(); true }
  }
  table.end()
  window.resizable(table)
  window.end()

  table.drawCell { (t, context, row, col, x, y, w, h) =>
    context match
      case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
      case TableContext.ColHeader => header(s"${('A' + col).toChar}", x, y, w, h)
      case TableContext.RowHeader => header(row.toString, x, y, w, h)
      case TableContext.Cell      =>
        val value = sheet.value(Cell(col, row))
        Draw.clipped(x, y, w, h) {
          Draw.setDrawColor(if t.isSelected(row, col) then Color.Light2 else Color.White)
          Draw.rectf(x, y, w, h)
          Draw.setDrawColor(Color.Light1)
          Draw.rect(x, y, w, h)
          value match
            case Value.Number(_) => Draw.setDrawColor(Color.Black); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Right)
            case Value.Error(_)  => Draw.setDrawColor(Color.Red); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Left)
            case _               => Draw.setDrawColor(Color.Black); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Left)
        }
      case _ => ()
  }

  // The table's callback runs on every click on it. The second click of a
  // double click has `eventClicks` 1.
  table.setCallback { t =>
    if t.callbackContext == TableContext.Cell && App.event == Event.Push then
      commit()
      if App.eventClicks > 0 then edit(Cell(t.callbackCol, t.callbackRow))
  }

  private def header(s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, table.colHeaderColor)
    Draw.setDrawColor(Color.Black)
    Draw.drawTextBox(s, x, y, w, h, Align.Center)

  /** Shows the input field over `cell`, holding what was typed there. */
  def edit(cell: Cell): Unit =
    for (x, y, w, h) <- table.findCell(TableContext.Cell, cell.row, cell.col) do
      editing = Some(cell)
      input.resize(x, y, w, h)
      input.value = sheet.text(cell)
      input.show()
      input.takeFocus()

  /** Stores what the input field holds, if a cell is being edited. */
  def commit(): Unit =
    for cell <- editing do
      sheet = sheet.set(cell, input.value)
      cancel()

  /** Hides the input field; the cell keeps what it had. */
  def cancel(): Unit =
    editing = None
    input.hide()
    table.redraw()

object Cells:
  def main(args: Array[String]): Unit =
    Cells().window.show()
    App.run()
```

![Cells](../screenshots/learn_sevenguis_cells.png)

- **A `Table` stores nothing.** It asks `drawCell` for each visible cell and header, so 2,600 cells
  cost only what is on screen.
- **The table's callback runs on every click**, and `callbackRow` and `callbackCol` say where. The
  second click of a double-click has `App.eventClicks` at 1.
- **One `Input` does all the editing.** It's made inside the table, so it scrolls with the cells,
  and `findCell` gives the rectangle to move it to. `CallbackTrigger.EnterKeyAlways` runs its
  callback on Enter, even when nothing changed.
- **Escape**: the input's `handle` hook runs after the `Input`'s own handling (cfltk's default), and
  returning `true` keeps the key from reaching the window, which would close it.
- The check tests the parser and the sheet on their own, then drives the window through `edit`,
  the input field and `commit`, and reads the texts the table draws.

### Things to try

- Undo and Redo for the spreadsheet: `Sheet` is immutable, so the circle drawer's snapshot history
  works unchanged.
- Keep the readers map in `Sheet` instead of rebuilding it in `dependents`, and update it in `set`.
- An fp version of either program: see [The fp layer](tutorial-fp.md).
