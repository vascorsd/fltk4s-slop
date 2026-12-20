// Ported from fltk-rs `fltk/examples/custom_popup.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_popup.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/CustomPopup.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.Check

/** fltk-rs examples/custom_popup.rs: a popup menu made of a borderless
  * modal window of buttons, run with a nested event loop.
  *
  * The popup is a core widget (its buttons pick a value and close it; its
  * `popup` runs the nested loop). The program runs it with `gui.modal`, from
  * a stream of the frame's right-button pushes (with the pointer's screen
  * position, read when the event arrives), so it can be cancelled.
  *
  * Deviation: `popup` forgets the previous pick when it opens, so closing the
  * popup without picking (Esc) returns "" instead of the last pick again.
  */
object CustomPopup extends harness.FpExample:
  def name    = "rs/custom_popup"
  def mirrors = Some("examples/upstream/src/main/scala/rs/CustomPopup.scala")

  /** Rust's `PopupButton`: hover colours are the button's own look. */
  private def popupButton(label: String): fltk.Button =
    val b = fltk.Button().withLabel(label)
    b.box = BoxType.FlatBox
    b.handle { (b, ev) =>
      ev match
        case Event.Enter =>
          b.color = Color.Blue
          b.topWindow.foreach(_.redraw())
          true
        case Event.Leave =>
          b.color = Color.Background
          b.topWindow.foreach(_.redraw())
          true
        case _ => false
    }
    b

  /** Rust's `MyPopup`, a core widget. GUI thread only. */
  final class MyPopup(choices: Seq[String]):
    private var value = ""
    val win: fltk.Window = fltk.Window().withSize(120, choices.length * 25)
    private val pack     = fltk.Pack().sizeOfParent()
    pack.box = BoxType.ThinUpFrame
    pack.color = Color.Black
    win.border = false
    win.makeModal(true)
    win.end()
    val buttons: Seq[fltk.Button] = for choice <- choices yield
      val but = popupButton(choice)
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        win.hide()
      }
      pack.add(but)
      but
    pack.autoLayout()

    /** Shows it at (x, y) and runs a nested loop until it's closed: run it with `gui.modal`. */
    def popup(x: Int, y: Int): String =
      value = "" // upstream keeps the last pick, which Esc then returned
      win.show()
      win.setPos(x, y)
      win.redraw()
      while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
      value

  final case class Ui(win: Window, frame: Frame, menu: MyPopup, failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.Window().withSize(400, 300))
      // Frame().withSize(200, 100).centerOfParent()
      frame  <- win.child {
                  val f = fltk.Frame(100, 100, 200, 100, "Right click me!")
                  f.box = BoxType.BorderFrame
                  f.color = Color.Red
                  f
                }
      _      <- Resource.eval(win.show)
      menu   <- Resource.make(gui.exec(fltk.Group.unparented(MyPopup(Seq("1st item", "2nd item", frame.core.box.name)))))(
                  m => gui.exec(if !m.win.isDeleted then m.win.delete()))
      // the right button's pushes, with the pointer's screen position at the time
      rights <- frame.subscribeEventsWith(e =>
                  Option.when(e.event == Event.Push && e.button == 3)((App.eventXRoot, App.eventYRoot)))
      failed <- harness.Logic(
                  rights.unNone.foreach((x, y) => gui.modal(menu.popup(x, y)).flatMap(IO.println)).compile.drain)
    yield Ui(win, frame, menu, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // pick the 3rd item while the nested loop runs
      popup <- gui.modal(menu.popup(100, 100)).start
      _     <- Check.eventually(gui.exec(menu.win.shown).flatMap(s => Check(s, "popup not shown")))
      _     <- IO.sleep(50.millis) >> gui.exec(menu.buttons(2).doCallback())
      v     <- popup.joinWithNever.timeout(3.seconds)
      _     <- Check(v == "BorderFrame", s"popup returned '$v'")
      st    <- gui.exec((menu.win.shown, menu.buttons.map(_.h)))
      _     <- Check(!st._1, "popup still shown")
      _     <- Check(st._2.forall(_ == 25), s"button heights ${st._2}")
      // closing it without a pick (what Esc does) returns nothing, not the last pick
      again <- gui.modal(menu.popup(100, 100)).start
      _     <- Check.eventually(gui.exec(menu.win.shown).flatMap(s => Check(s, "popup not shown again")))
      _     <- gui.exec(menu.win.hide())
      none  <- again.joinWithNever.timeout(3.seconds)
      _     <- Check(none == "", s"dismissed popup returned '$none'")
    yield ()
