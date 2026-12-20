// Ported from FLTK `test/input_choice.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/input_choice.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/InputChoice.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/input_choice.cxx: an `Fl_Input_Choice` and an `Fl_Choice`
  * side by side in a group that a check button activates and deactivates,
  * a scheme chooser, and a terminal logging every callback. Each widget's
  * callbacks are a stream of log lines (and, for the check button, an
  * action); the merged stream goes to the terminal. Unlike the core port,
  * active_cb's clear_changed() runs one async step after the callback, in
  * the stream (FLTK's do_callback has cleared the flag by then anyway); the
  * click's changed() is read inside the callback.
  */
object InputChoice extends harness.FpExample:
  def name    = "fltktest/input_choice"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/InputChoice.scala")

  val TERMINAL_HEIGHT = 150

  final case class Ui(
      win: Widget[fltk.DoubleWindow],
      tty: Widget[fltk.Terminal],
      activeGroup: Widget[fltk.Group],
      in: Widget[fltk.InputChoice],
      choice: Widget[fltk.Choice],
      active: Widget[fltk.CheckButton],
      logged: fs2.concurrent.SignallingRef[IO, Int],
      logic: IO[Nothing]
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win <- gui.window(fltk.DoubleWindow(300, 200 + TERMINAL_HEIGHT, "input_choice"))
      tty <- win.child(fltk.Terminal(0, 200, 300, TERMINAL_HEIGHT))
      // this group can be activated and deactivated:
      activeGroup <- win.child(fltk.Group(0, 0, 300, 120))
      // all *_Choice widgets must be aligned for easier visual comparison:
      in <- activeGroup.child {
              val in = fltk.InputChoice(180, 40, 100, 25, "Fl_Input_Choice:")
              in.add("one"); in.add("two"); in.add("three")
              in.valueIndex = 0
              in
            }
      choice <- activeGroup.child {
                  val c = fltk.Choice(180, 70, 100, 25, "Fl_Choice:")
                  c.addItem("aaa"); c.addItem("bbb"); c.addItem("ccc")
                  c.value = 1
                  c
                }
      // Interactive control of scheme
      _      <- win.child { val sch = FlSchemeChoice(180, 120, 100, 25, "Choose scheme:"); sch.visibleFocus = false; sch }
      active <- win.child { val a = fltk.CheckButton(50, 160, 160, 30, "Activate/deactivate"); a.value = true; a }
      _      <- Resource.eval(win.exec { w => w.resizable(w); w.sizeRange(200, 160) } >> win.show)

      ins     <- in.subscribeCallbacks(in => List(s"Fl_Input_Choice value='${in.value}'"))
      choices <- choice.subscribeCallbacks(c => List(s"Fl_Choice       value='${c.value}'"))
      // active_cb: the click's value and changed() are read when it happens
      actives <- active.subscribeCallbacks(b => (b.value, b.changed)).map(_.evalMap { (on, changed) =>
                   gui.exec {
                     val g = activeGroup.core
                     val line =
                       if on then { g.activate(); "activate group" }
                       else { g.deactivate(); "deactivate group" }
                     g.redraw()
                     if changed then active.core.clearChanged() // the click set it
                     if changed then List(line, "Callback: changed() is set") else List(line)
                   }
                 })
      logged  <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      logic   <- Logic(ins.merge(choices).merge(actives)
                   .foreach(lines => tty.exec(t => lines.foreach(l => t.append(l + "\n"))) >> logged.update(_ + 1))
                   .compile.drain)
    yield Ui(win, tty, activeGroup, in, choice, active, logged, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def logs(action: IO[Unit]) = logged.get.flatMap(n => action >> logged.waitUntil(_ > n))
    for
      s <- gui.exec((in.core.value, choice.core.value))
      _ <- Check(s == ("one", 1), s.toString)
      _ <- logs(in.trigger)
      _ <- logs(choice.trigger)
      _ <- logs(active.exec { a => a.value = false; a.doCallback() })
      s <- gui.exec((activeGroup.core.active, in.core.activeR, choice.core.activeR))
      _ <- Check(s == (false, false, false), "the group wasn't deactivated")
      // a click sets changed() before the callback; the callback clears it
      _ <- logs(active.exec { a => a.value = true; a.setChanged(); a.doCallback() })
      s <- gui.exec((activeGroup.core.active, active.core.changed))
      _ <- Check(s == (true, false))
      _ <- logs(in.exec { i => i.valueIndex = 2; i.doCallback() })
      log <- tty.exec(_.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList)
      _ <- Check(log == List(
             "Fl_Input_Choice value='one'",
             "Fl_Choice       value='1'",
             "deactivate group",
             "activate group",
             "Callback: changed() is set",
             "Fl_Input_Choice value='three'"), log.mkString("\n"))
    yield ()
