// Ported from FLTK `examples/browser-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/browser-simple.cxx
//   Copyright 2019 Greg Ercolano. Copyright 1998-2016 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/BrowserSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** FLTK examples/browser-simple.cxx: a Hold browser and a Multi browser with
  * preselected items; their callbacks print the picked/selected lines. Each
  * callback's snapshot is the lines to print; the model is everything
  * printed.
  */
object BrowserSimple extends harness.FpExample:
  def name    = "fltkexamples/browser_simple"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/BrowserSimple.scala")

  // Hold Browser's callback: invoked whenever an item clicked
  private def holdLines(brow: fltk.HoldBrowser): Vector[String] =
    val line = brow.value
    Vector(s"[hold browser] item $line picked: ${brow.text(line).getOrElse("")}")

  // Multi Browser's callback: invoked whenever an item(s) clicked/selected.
  // Multi browser can have many items selected, so print all selected
  private def multiLines(brow: fltk.MultiBrowser): Vector[String] =
    (1 to brow.size).filter(brow.selected).map(t => s"[multi browser] item $t selected: ${brow.text(t).getOrElse("")}").toVector :+ ""

  final case class Ui(win: Widget[fltk.DoubleWindow], hold: Widget[fltk.HoldBrowser], multi: Widget[fltk.MultiBrowser], mvu: Mvu[Vector[String]])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gtk))
      win   <- gui.window(fltk.DoubleWindow(250, 220, "Simple Browser"))
      // Create Hold Browser, add some items, preselect first item "One"
      hold  <- win.child {
                 val b = fltk.HoldBrowser(10, 10, 250 - 20, 80, "Hold")
                 Seq("One", "Two", "Three", "Four").foreach(b.add)
                 b.select(1)
                 b
               }
      // Create Multi Browser, add some items, preselect first two items "Aaa" and "Bbb"
      multi <- win.child {
                 val b = fltk.MultiBrowser(10, 120, 250 - 20, 80, "Multi")
                 Seq("Aaa", "Bbb", "Ccc", "Ddd").foreach(b.add)
                 b.select(1)
                 b.select(2)
                 b
               }
      _     <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      holds <- hold.subscribeCallbacks(holdLines)
      mults <- multi.subscribeCallbacks(multiLines)
      mvu   <- Mvu(Vector.empty[String], holds.merge(mults))(_ ++ _) { (prev, printed) =>
                 IO(printed.drop(prev.fold(0)(_.size)).foreach(println))
               }
    yield Ui(win, hold, multi, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- gui.exec {
             val (h, m) = (hold.core, multi.core)
             assert(h.size == 4 && h.value == 1 && h.selectedText.contains("One"), s"hold: ${h.value}")
             assert(m.size == 4 && m.selectedItems == IndexedSeq(1, 2), s"multi: ${m.selectedItems}")
           }
      // pick "Three" in the hold browser: one selection only
      p <- mvu.after(hold.exec { h => h.select(3); h.doCallback() })
      _ <- hold.exec(h => assert(!h.selected(1) && h.value == 3, s"hold value ${h.value}"))
      _ <- Check(p.last == "[hold browser] item 3 picked: Three", p.last)
      // add "Ddd" to the multi browser's selection
      n  = p.size
      p <- mvu.after(multi.exec { m => m.select(4); m.doCallback() })
      _ <- Check(p.drop(n) == Vector(
             "[multi browser] item 1 selected: Aaa",
             "[multi browser] item 2 selected: Bbb",
             "[multi browser] item 4 selected: Ddd",
             ""), p.drop(n).mkString("|"))
    yield ()
