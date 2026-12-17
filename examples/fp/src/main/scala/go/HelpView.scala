// Ported from go-fltk `examples/helpview/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/helpview/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/HelpView.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Check

/** go-fltk examples/helpview/main.go: an HTML list in a HelpView, with
  * buttons scrolling to the top and the bottom: two click streams, each
  * mapped to a scroll.
  */
object HelpView extends harness.FpExample:
  def name    = "go/help_view"
  def mirrors = Some("examples/upstream/src/main/scala/go/HelpView.scala")

  final case class Ui(win: Window, helpView: Widget[fltk.HelpView], top: Button, bottom: Button, logic: IO[Nothing], scrolls: fs2.concurrent.SignallingRef[IO, Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    val helpContent = (0 until 100).map(i => s"<li>$i</li>").mkString("List:<ul>", "", "</ul>The end")
    for
      win     <- gui.window(300, 135, "")
      hv      <- win.child { val h = fltk.HelpView(5, 5, 290, 100); h.value = helpContent; h }
      top     <- win.button(5, 110, 65, 20, "Top")
      bottom  <- win.button(155, 110, 65, 20, "Bottom")
      _       <- Resource.eval(win.show)
      tops    <- top.subscribeCallbacks(_ => false)
      bottoms <- bottom.subscribeCallbacks(_ => true)
      scrolls <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      logic   <- harness.Logic(
                   tops.merge(bottoms).evalMap { toBottom =>
                     val scroll =
                       if toBottom then IO.println("Scrolling to bottom") >> hv.exec { h =>
                         h.topLine = 1000000
                         h.topLine = h.topLine - h.h
                       }
                       else IO.println("Scrolling to top") >> hv.exec(_.topLine = 0)
                     scroll >> scrolls.update(_ + 1)
                   }.compile.drain
                 )
    yield Ui(win, hv, top, bottom, logic, scrolls)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def scrolled(click: IO[Unit]) = scrolls.get.flatMap(n => click >> scrolls.waitUntil(_ > n))
    for
      _      <- helpView.exec(h => assert(h.value.exists(_.endsWith("</ul>The end"))))
      _      <- helpView.exec(h => assert(h.topLine == 0))
      _      <- scrolled(bottom.click)
      bottom <- helpView.exec(_.topLine)
      _      <- Check(bottom > 0, s"scrolled to $bottom")
      _      <- scrolled(top.click)
      _      <- helpView.exec(h => assert(h.topLine == 0))
      _      <- helpView.exec(h => assert(h.find("The end").isDefined))
    yield ()
