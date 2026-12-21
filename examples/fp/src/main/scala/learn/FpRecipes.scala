// Checks of the fp recipe programs in examples/learn (docs/manual/recipes.md). CC0-1.0.

package learn

import cats.effect.IO
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.effect.*
import fltk.effect.testkit.{Pixels, User}
import harness.Check
import _root_.fprecipes.{DebouncedSearch, DiceRoller, Stopwatch, TodoList}

/** Debounced search: three quick keystrokes, no search while typing, then
  * one search once the typing pauses, and no other.
  */
object FpDebouncedSearch extends harness.FpExample:
  def name    = "learn/fprecipes/debounced_search"
  def mirrors = None
  type Ui = DebouncedSearch.Ui
  def ui(gui: Gui) = DebouncedSearch.ui(gui)
  def awaitDone(ui: Ui) = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def state = gui.exec((list.core.size, status.core.label))
    val after = (5, "5 found (searches so far: 2)")
    for
      s <- state
      _ <- Check(s == (33, "33 found (searches so far: 1)"), s"at the start: $s")
      _ <- "ber".toList.traverse_(c => User.typeAtEnd(query, c.toString))
      s <- state
      _ <- Check(s._1 == 33, s"searched while typing: $s")
      _ <- Check.eventually(state.flatMap(s => Check(s == after, s"after the pause: $s")))
      _ <- IO.sleep(500.millis)
      s <- state
      _ <- Check(s == after, s"searched again: $s")
    yield ()

/** Stopwatch: the tick stream runs while the watch runs, and only then (no
  * message at all once stopped); Reset goes back to zero.
  */
object FpStopwatch extends harness.FpExample:
  def name    = "learn/fprecipes/stopwatch"
  def mirrors = None
  type Ui = Stopwatch.Ui
  def ui(gui: Gui) = Stopwatch.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def labels = gui.exec((shown.core.label, startStop.core.label))
    for
      l  <- labels
      _  <- Check(l == ("00:00.0", "Start"), s"at the start: $l")
      m  <- mvu.after(startStop.click)
      l  <- labels
      _  <- Check(m.running && l._2 == "Stop", s"started: $m, $l")
      _  <- Check.eventually(mvu.model.flatMap(m => Check(m.tenths >= 3, s"${m.tenths} tenths")))
      m  <- mvu.after(startStop.click)
      _  <- IO.sleep(150.millis) // a tick sent before the stop may still come
      h1 <- mvu.handled
      _  <- IO.sleep(500.millis)
      h2 <- mvu.handled
      m2 <- mvu.model
      l  <- labels
      _  <- Check(h2 == h1, s"messages after the stop: ${h2 - h1}")
      _  <- Check(!m2.running && m2.tenths == m.tenths && l == (Stopwatch.time(m.tenths), "Start"), s"stopped: $m2, $l")
      m  <- mvu.after(reset.click)
      l  <- labels
      _  <- Check(m.tenths == 0 && l._1 == "00:00.0", s"reset: $m, $l")
    yield ()

/** Dice: two clicks in one GUI-thread call (a double click): the first is
  * handled inside its callback, so the button is inactive at once and the
  * second click doesn't roll again. The roll's result comes back as a
  * message.
  */
object FpDiceRoller extends harness.FpExample:
  def name    = "learn/fprecipes/dice_roller"
  def mirrors = None
  type Ui = DiceRoller.Ui
  def ui(gui: Gui) = DiceRoller.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def state = gui.exec((face.core.label, roll.core.active, history.core.label))
    def rolled(n: Int) = Check.eventually(mvu.model.flatTap(m => Check(!m.rolling && m.history.size == n, s"$m")))
    for
      s <- state
      _ <- Check(s == ("?", true, ""), s"at the start: $s")
      s <- gui.exec { roll.core.doCallback(); val s = (face.core.label, roll.core.active); roll.core.doCallback(); s }
      _ <- Check(s == ("...", false), s"right after the click: $s")
      m <- rolled(1)
      s <- state
      _ <- Check(m.last.exists((1 to 6).contains) && s == (m.last.get.toString, true, m.last.get.toString), s"rolled: $m, $s")
      _ <- IO.sleep(600.millis)
      m <- mvu.model
      _ <- Check(m.history.size == 1, s"the second click rolled too: $m")
      _ <- gui.exec(roll.core.doCallback())
      m <- rolled(2)
      s <- state
      _ <- Check(s._3 == m.history.mkString(" "), s"history: $s")
    yield ()

/** To-do list: rows follow the model by id. Ticking a row is a message; a
  * new to-do gets a new row; removing the done ones deletes their rows and
  * keeps the others' widgets; the rows are drawn.
  */
object FpTodoList extends harness.FpExample:
  def name    = "learn/fprecipes/todo_list"
  def mirrors = None
  type Ui = TodoList.Ui
  def ui(gui: Gui) = TodoList.ui(gui)
  def awaitDone(ui: Ui) = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def boxes  = rows.exec(_.children.toList.collect { case b: fltk.CheckButton => b })
    def labels = rows.exec(_.children.toList.map(_.label))
    def tick(b: fltk.CheckButton) = gui.exec { b.value = !b.value; b.doCallback() }
    def applied(ids: Int*) = shown.applied.waitUntil(_.map(_._1) == ids.toList).timeout(3.seconds)
    for
      _  <- applied(1, 2, 3)
      bs <- boxes
      s  <- gui.exec((bs.map(b => (b.label, b.value)), status.core.label, removeDone.core.active))
      _  <- Check(s == (List(("Buy bread", false), ("Water the plants", false), ("Call Ana", false)), "0 of 3 done", false),
              s"at the start: $s")
      _  <- mvu.after(tick(bs(1)))
      s  <- gui.exec((status.core.label, removeDone.core.active))
      _  <- Check(s == ("1 of 3 done", true), s"ticked: $s")
      m  <- mvu.after(add.click) // nothing typed: nothing added
      _  <- Check(m.todos.size == 3, s"added an empty to-do: $m")
      _  <- User.replace(entry, "Book the train")
      _  <- mvu.after(add.click)
      _  <- applied(1, 2, 3, 4)
      l  <- labels
      e  <- entry.value
      _  <- Check(l == List("Buy bread", "Water the plants", "Call Ana", "Book the train") && e == "",
              s"added: $l, entry '$e'")
      _  <- mvu.after(removeDone.click)
      _  <- applied(1, 3, 4)
      b3 <- boxes
      l  <- labels
      gone <- gui.exec(bs(1).isDeleted)
      _  <- Check(l == List("Buy bread", "Call Ana", "Book the train") && gone, s"removed: $l")
      _  <- Check((b3(0) eq bs(0)) && (b3(1) eq bs(2)), "a row that stayed was made again")
      // The rows are drawn: the inside of "Call Ana"'s check box is white
      // (the box is labelSize wide, 2 px in, centred: Fl_Light_Button::draw).
      at <- gui.exec { val b = b3(1); (b.x + 2 + b.labelSize / 2, b.y + b.h / 2) }
      px <- Pixels.of(window)
      _  <- Check(px.at(at._1, at._2) == (255, 255, 255), s"a row's check box isn't drawn: ${px.at(at._1, at._2)}")
      _  <- mvu.after(tick(b3(0)))
      s  <- gui.exec((status.core.label, removeDone.core.active))
      _  <- Check(s == ("1 of 3 done", true), s"at the end: $s")
    yield ()
