// Ported from fltk-rs `fltk/examples/calculator2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/calculator2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Calculator2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.{App, Key, PackType, Shortcut}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/calculator2.rs: the dark-themed calculator (flat boxes,
  * hover colors, a Frame as display). Its message loop is the same as
  * calculator's, so it uses that `update` (with its deviation: `txt` is reset
  * after an operator and "="). The digit buttons' hover colors come from
  * their event streams (Enter / Leave).
  */
object Calculator2 extends harness.FpExample:
  def name    = "rs/calculator2"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Calculator2.scala")

  import Calculator.{Model, Rows, Init, update, messages, checkSequences}

  val Hover  = Color.fromHex(0x2b2b2b)
  val Normal = Color.fromHex(0x424242)

  private def isDigit(title: String) = !Set("CE", "x", "/", "+", "-", "=", "C", "@<-")(title)

  private def myButton(title: String): fltk.Button =
    val b = fltk.Button(0, 0, 100, 0, title)
    b.labelSize = 24
    b.box = BoxType.FlatBox
    title match
      case "CE" =>
        b.color = Color.fromHex(0xd50000)
        b.shortcut = Shortcut.None + Key.Delete
      case "x" | "/" | "+" | "-" | "=" | "C" | "@<-" =>
        b.color = Color.fromHex(0xffee58)
        b.labelColor = Color.Black
        val sc = if title == "x" then '*' else title.head
        b.shortcut = Shortcut(sc.toInt)
        if sc == '@' then b.shortcut = Shortcut.None + Key.BackSpace
        if sc == '=' then b.shortcut = Shortcut.None + Key.Enter
      case _ =>
        if title == "0" then b.resize(0, 0, 100 * 2, 0)
        b.labelColor = Color.White
        b.selectionColor = Color.fromHex(0x1b1b1b)
        b.shortcut = Shortcut(title.head.toInt)
    b

  final case class Ui(win: Window, out: Frame, buttons: Map[String, Button], mvu: Mvu[Model], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    val (winW, winH, butRow) = (400, 500, 160)
    for
      _       <- Resource.eval(gui.exec { App.setVisibleFocus(false); App.background(0x42, 0x42, 0x42) })
      win     <- gui.window { val w = fltk.Window().withLabel("FLTK Calc").withSize(winW, winH); w.centerScreen(); w }
      out     <- win.child {
                   val o = fltk.Frame(0, 0, winW, 160).withAlign(Align.Right | Align.Inside)
                   o.color = Color.fromHex(0x1b1b1b)
                   o.box = BoxType.FlatBox
                   o.labelColor = Color.White
                   o.labelSize = 36
                   o.label = "0"
                   o
                 }
      vpack   <- win.child(fltk.Pack(0, butRow, winW, winH - 170))
      buttons <- Rows.flatTraverse { row =>
                   vpack.child { val p = fltk.Pack(0, 0, winW, 68); p.packType = PackType.Horizontal; p }
                     .flatMap(hpack => row.traverse(t => hpack.child(myButton(t)).map(t -> _)))
                 }.map(_.toMap)
      _       <- Resource.eval(win.exec(_.makeResizable(false)) >> win.show)
      _       <- Resource.eval(gui.exec { App.setFocus(buttons("1").core); App.getSystemColors() })
      // hover colors of the digit buttons
      hovers  <- buttons.toList.filter((t, _) => isDigit(t)).traverse { (_, b) =>
                   b.subscribeEvents.map(_.foreach { e =>
                     if e.event == Event.Enter then b.setColor(Hover)
                     else if e.event == Event.Leave then b.setColor(Normal)
                     else IO.unit
                   })
                 }
      failed  <- harness.Logic(hovers.reduce(_ merge _).compile.drain)
      msgs    <- messages(buttons)
      mvu     <- Mvu(Init, msgs)(update)((prev, m) =>
                   if prev.exists(_.display == m.display) then IO.unit else out.setLabel(m.display))
    yield Ui(win, out, buttons, mvu, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, IO.race(ui.mvu.failed, ui.failed)).void

  // 9 / 4 = 2.25
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val b = buttons("5")
    for
      _ <- checkSequences(buttons, mvu, out.label)
      _ <- List("9", "/", "4", "=").traverse_(b => mvu.after(buttons(b).click))
      l <- out.label
      _ <- Check(l == "2.25", s"display shows '$l'")
      // The hover stream works: an Enter event recolors a digit button.
      _ <- b.exec(_.handleEvent(Event.Enter))
      _ <- Check.eventually(b.exec(_.color).flatMap(c => Check(c == Hover, s"hover color ${c.toHexString}")))
    yield ()
