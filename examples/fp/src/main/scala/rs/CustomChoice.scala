// Ported from fltk-rs `fltk/examples/custom_choice.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_choice.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/CustomChoice.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import scala.concurrent.duration.*
import cats.effect.{IO, Ref, Resource}
import cats.syntax.all.*

import fltk.App
import fltk.effect.*
import harness.Check

/** fltk-rs examples/custom_choice.rs: a choice widget made of a frame and a
  * button that opens a popup window of buttons (run with a nested event
  * loop).
  *
  * The popup is a core widget. The choice's button clicks, with the popup
  * position read when the click happens, are a stream; each one runs the
  * popup with `gui.modal` (not inside the button's callback, as the core
  * version does) and puts the pick in the frame. The choices are part of the
  * program's state (a `Ref`).
  *
  * Deviation: closing the popup without a pick (it closes when it loses
  * focus) keeps the current choice; upstream set the frame's label to "".
  */
object CustomChoice extends harness.FpExample:
  def name    = "rs/custom_choice"
  def mirrors = Some("examples/upstream/src/main/scala/rs/CustomChoice.scala")

  private def popupButton(label: String): fltk.Button =
    val b = fltk.Button().withLabel(label)
    b.box = BoxType.FlatBox
    b.color = Color.White
    b.handle { (b, ev) =>
      ev match
        case Event.Enter =>
          b.color = Color.Blue
          b.topWindow.foreach(_.redraw())
          true
        case Event.Leave =>
          b.color = Color.White
          b.topWindow.foreach(_.redraw())
          true
        case _ => false
    }
    b

  /** Rust's `MyPopup`, a core widget. GUI thread only. */
  final class MyPopup(choices: Seq[String]):
    private var value = ""
    private var idx   = 0
    val win: fltk.Window = fltk.Window().withSize(120, choices.length * 25)
    win.color = Color.White
    win.box = BoxType.BorderBox
    private val pack = fltk.Pack(1, 1, win.w - 2, win.h - 2)
    win.border = false
    win.end()
    val buttons: Seq[fltk.Button] = for (choice, i) <- choices.zipWithIndex yield
      val but = popupButton(choice)
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        idx = i
        win.hide()
      }
      pack.add(but)
      but
    pack.autoLayout()

    /** Runs a nested loop until it's closed: run it with `gui.modal`. */
    def popup(x: Int, y: Int): (String, Int) =
      win.show()
      win.handle { (w, ev) =>
        ev match
          case Event.Unfocus => w.hide(); true
          case _             => false
      }
      win.forcePosition(true)
      win.setPos(x, y)
      while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
      (value, idx)

  /** Rust's `MyChoice`: its widgets, the choices, and the popup open now. */
  final case class MyChoice(
      widget: Widget[fltk.Group],
      frame: Frame,
      button: Button,
      choices: Ref[IO, Seq[String]],
      openPopup: Ref[IO, Option[MyPopup]]
  ):
    def addChoices(cs: Seq[String]): IO[Unit] = choices.set(cs)
    def setCurrentChoice(idx: Int): IO[Unit]  = choices.get.flatMap(cs => frame.setLabel(cs(idx)))
    def choice: IO[String]                    = frame.label
    def value: IO[Int]                        = (choices.get, choice).mapN(_.indexOf(_))

    /** Runs the popup for each click and shows the pick. */
    def logic(clicks: fs2.Stream[IO, (Int, Int)]): IO[Unit] =
      val gui = widget.gui
      clicks.foreach { (x, y) =>
        Resource.make(choices.get.flatMap(cs => gui.exec(fltk.Group.unparented(MyPopup(cs)))))(m =>
          openPopup.set(None) >> gui.exec(m.win.delete())
        ).use(menu => openPopup.set(Some(menu)) >> gui.modal(menu.popup(x, y)))
          // "": closed without a pick (upstream cleared the label)
          .flatMap((s, _) => frame.setLabel(s).whenA(s.nonEmpty))
      }.compile.drain

  private def myChoice(x: Int, y: Int, w: Int, h: Int, label: String = ""): fltk.Group =
    val g     = fltk.Group(x, y, w, h, label).withAlign(Align.Left)
    val frame = fltk.Frame(x, y, w - w / 4, h)
    frame.box = BoxType.DownBox
    frame.color = Color.Background2
    val button = fltk.Button(x + w - w / 4, y, w / 4, h, "@2>")
    button.visibleFocus = false
    g.end()
    g

  final case class Ui(win: Window, choice: MyChoice, failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.Window().withSize(400, 300))
      group  <- win.child(myChoice(160, 200, 100, 30))
      parts  <- Resource.eval(gui.exec((
                  gui.wrap(group.core.child(0).get.asInstanceOf[fltk.Frame]),
                  gui.wrap(group.core.child(1).get.asInstanceOf[fltk.Button]))))
      (frame, button) = parts
      choice <- Resource.eval((Ref[IO].of(Seq.empty[String]), Ref[IO].of(Option.empty[MyPopup])).mapN(
                  MyChoice(group, frame, button, _, _)))
      _      <- Resource.eval(choice.addChoices(Seq("choice1", "choice2", "choice3")) >> choice.setCurrentChoice(1))
      _      <- Resource.eval(button.setBox(BoxType.BorderBox) >> frame.setBox(BoxType.BorderBox))
      _      <- Resource.eval(win.show)
      // where the popup goes, read when the button is clicked
      clicks <- button.subscribeCallbacks { b =>
                  val btnWin = b.window.get
                  (b.x + btnWin.x - frame.core.w, b.y + btnWin.y + b.h)
                }
      failed <- harness.Logic(choice.logic(clicks))
    yield Ui(win, choice, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.choice
    def state = (choice.choice, choice.value).tupled
    def open: IO[MyPopup] =
      for
        _ <- choice.button.click
        p <- Check.eventually(choice.openPopup.get.flatMap(IO.fromOption(_)(AssertionError("no popup"))))
        _ <- Check.eventually(gui.exec(p.win.shown).flatMap(s => Check(s, "popup not shown")))
      yield p
    def closed: IO[Unit] =
      Check.eventually(choice.openPopup.get.flatMap(p => Check(p.isEmpty, "popup still open")))
    def pickIn(p: MyPopup): IO[Unit] =
      gui.exec(p.buttons(2).doCallback()) >>
        Check.eventually(state.flatMap(s => Check(s == ("choice3", 2), s"after picking: $s")), 3.seconds)
    for
      s0 <- state
      _  <- Check(s0 == ("choice2", 1), s"initial $s0")
      // closing the popup without a pick (it closes itself when it loses
      // focus) keeps the current choice. Clicks are handled in order: once
      // the next popup is open, the closed one's result has been applied.
      p1 <- open
      _  <- gui.exec(p1.win.hide()) >> closed
      p2 <- open
      s1 <- state
      _  <- Check(s1 == ("choice2", 1), s"after dismissing: $s1")
      // pick the 3rd entry while its loop runs. If something else took focus
      // first (another app, a loaded machine), the popup closed without a
      // pick: try once more.
      _  <- pickIn(p2).handleErrorWith(_ => closed >> open.flatMap(pickIn))
    yield ()
