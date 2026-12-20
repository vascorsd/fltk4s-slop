// Ported from fltk-rs `fltk/examples/calculator.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/calculator.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Calculator.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.Stream

import fltk.{App, Key, PackType, Shortcut}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/calculator.rs: Packs of buttons with shortcuts, each
  * emitting a message. Rust's channel + `app.wait()` loop is the merged
  * stream of the buttons' messages; its loop body, with the variables it
  * kept (`operation`, `txt`, `oldVal`) and the display, is a pure `update`
  * (shared with calculator2, whose loop is the same).
  *
  * Deviation: upstream doesn't reset `txt`, the number being typed, after an
  * operator or "=", so it drifts from the display: a digit after "=" showed
  * "04", 1 2 + . 5 = gave 24.5, and "=" after CE crashed parsing "". Here
  * `txt` restarts at "0" after an operator, "=" and a Back that empties it,
  * a digit replaces a `txt` of "0" (upstream: a display of "0"), and "="
  * reads an empty operand as 0.
  */
object Calculator extends harness.FpExample:
  def name    = "rs/calculator"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Calculator.scala")

  enum Ops:
    case None, Add, Sub, Mul, Div, Eq, CE, C, Back

  enum Message:
    case Number(n: Int)
    case Op(op: Ops)
    case Dot

  /** The loop's variables, and what the display shows. */
  final case class Model(operation: Ops, txt: String, oldVal: String, display: String)
  val Init = Model(Ops.None, "0", "0", "0")

  def update(m: Model, msg: Message): Model = msg match
    case Message.Number(num) =>
      val txt = (if m.txt == "0" then "" else m.txt) + num.toString
      m.copy(txt = txt, display = txt)
    case Message.Dot =>
      // as upstream: operation is never Eq, "=" sets Ops.None
      val m1 = if m.operation == Ops.Eq then m.copy(operation = Ops.None, display = "0.", txt = "0.") else m
      if !m1.txt.contains('.') then m1.copy(txt = m1.txt + ".", display = m1.txt + ".") else m1
    case Message.Op(op) =>
      op match
        case Ops.Add | Ops.Sub | Ops.Div | Ops.Mul => m.copy(oldVal = m.display, operation = op, txt = "0", display = "0")
        case Ops.Back =>
          val txt = m.txt.dropRight(1) match
            case "" => "0"
            case t  => t
          m.copy(txt = txt, display = txt)
        case Ops.CE => m.copy(txt = "0", oldVal = "", display = "0")
        case Ops.C  => m.copy(txt = "0", display = "0")
        case Ops.Eq =>
          val (o, n) = (m.oldVal.toDoubleOption.getOrElse(0.0), m.display.toDoubleOption.getOrElse(0.0))
          val v = m.operation match
            case Ops.Div => o / n
            case Ops.Mul => o * n
            case Ops.Add => o + n
            case Ops.Sub => o - n
            case _       => n
          m.copy(operation = Ops.None, txt = "0", display = v.toString)
        case _ => m

  val Rows = List(List("CE", "C", "@<-", "/"), List("7", "8", "9", "x"), List("4", "5", "6", "-"),
    List("1", "2", "3", "+"), List(".", "0", "="))

  private val OpsByLabel = Map("+" -> Ops.Add, "-" -> Ops.Sub, "x" -> Ops.Mul, "/" -> Ops.Div, "=" -> Ops.Eq,
    "CE" -> Ops.CE, "C" -> Ops.C, "@<-" -> Ops.Back)

  /** The message a button labelled `l` sends. */
  def message(l: String): Message =
    OpsByLabel.get(l).map(Message.Op(_)).getOrElse(if l == "." then Message.Dot else Message.Number(l.toInt))

  /** All buttons' messages, merged (subscribed once acquired). */
  def messages(buttons: Map[String, Button]): Resource[IO, Stream[IO, Message]] =
    buttons.toList.traverse((l, b) => b.subscribeCallbacks(_ => message(l))).map(_.reduce(_ merge _))

  private def myButton(title: String): fltk.Button =
    val b = fltk.Button(0, 0, 90, 0, title)
    b.labelSize = 20
    b.compact = true
    title match
      case "0" =>
        b.resize(0, 0, 90 * 2, 0)
        b.color = Color.Light3
        b.shortcut = Shortcut('0'.toInt)
      case "CE" =>
        b.color = Color.Red
        b.shortcut = Shortcut.None + Key.Delete
      case "x" | "/" | "+" | "-" | "=" | "C" | "@<-" =>
        b.color = Color.Yellow
        val sc = if title == "x" then '*' else title.head
        b.shortcut = Shortcut(sc.toInt)
        if sc == '@' then b.shortcut = Shortcut.None + Key.BackSpace
        if sc == '=' then b.shortcut = Shortcut.None + Key.Enter
      case _ =>
        b.color = Color.Light3
        b.shortcut = Shortcut(title.head.toInt)
    b

  final case class Ui(win: Window, out: Widget[fltk.Output], buttons: Map[String, Button], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    val (winW, winH, border, butRow) = (400, 500, 20, 180)
    for
      win     <- gui.window {
                   val w = fltk.Window().withLabel("FLTK Calc").withSize(winW, winH)
                   w.centerScreen()
                   w.color = Color.Light3
                   w
                 }
      out     <- win.child { val o = fltk.Output(border, border, winW - 40, 140); o.textSize = 36; o.value = "0"; o }
      vpack   <- win.child(fltk.Pack(border, butRow, winW - 40, 300))
      buttons <- Rows.flatTraverse { row =>
                   vpack.child { val p = fltk.Pack(0, 0, winW - 40, 60); p.packType = PackType.Horizontal; p }
                     .flatMap(hpack => row.traverse(t => hpack.child(myButton(t)).map(t -> _)))
                 }.map(_.toMap)
      _       <- Resource.eval(gui.exec {
                   win.core.makeResizable(false)
                   App.setScheme(Scheme.Gtk) // show_with_args(["-scheme", "gtk+", "-nokbd"])
                   App.setVisibleFocus(false)
                 })
      _       <- Resource.eval(win.show >> gui.exec(App.setFocus(buttons("1").core)))
      msgs    <- messages(buttons)
      mvu     <- Mvu(Init, msgs)(update)((prev, m) =>
                   if prev.exists(_.display == m.display) then IO.unit else out.exec(_.value = m.display))
    yield Ui(win, out, buttons, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  /** Clicks the buttons `labels` and checks that the display then shows `expected`. */
  def pressCheck(buttons: Map[String, Button], mvu: Mvu[Model], labels: List[String], expected: String,
      display: IO[String]): IO[Unit] =
    labels.traverse_(b => mvu.after(buttons(b).click)) >> display.flatMap(v =>
      Check(v == expected, s"${labels.mkString(" ")} shows '$v', not '$expected'"))

  /** The display and `txt` stay in step (upstream: a crash, 24.5 and "04"), then C. */
  def checkSequences(buttons: Map[String, Button], mvu: Mvu[Model], display: IO[String]): IO[Unit] =
    pressCheck(buttons, mvu, List("CE", "="), "0.0", display) >>
      pressCheck(buttons, mvu, List("1", "2", "+", ".", "5", "="), "12.5", display) >>
      pressCheck(buttons, mvu, List("4"), "4", display) >>
      pressCheck(buttons, mvu, List("C"), "0", display)

  // 12 + 3 = 15
  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- checkSequences(buttons, mvu, out.exec(_.value))
      _ <- List("1", "2", "+", "3", "=").traverse_(b => mvu.after(buttons(b).click))
      v <- out.exec(_.value)
      _ <- Check(v == "15.0", s"display shows '$v'")
      // The packs were laid out when drawn: the buttons are side by side.
      _ <- Check.eventually(gui.exec((buttons("1").core.x, buttons("2").core.x)).flatMap((x1, x2) =>
             Check(x2 == x1 + 90, s"'2' at x=$x2, '1' at $x1")))
    yield ()
