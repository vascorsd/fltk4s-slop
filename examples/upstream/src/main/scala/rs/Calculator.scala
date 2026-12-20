// Ported from fltk-rs `fltk/examples/calculator.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/calculator.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/calculator.rs: Packs of buttons with shortcuts, each
  * emitting a message on a channel; a hand-written `waitEvent` loop does the
  * arithmetic.
  *
  * Deviation: upstream doesn't reset `txt`, the number being typed, after an
  * operator or "=", so it drifts from the display: a digit after "=" showed
  * "04", 1 2 + . 5 = gave 24.5, and "=" after CE crashed parsing "". Here
  * `txt` restarts at "0" after an operator, "=" and a Back that empties it,
  * a digit replaces a `txt` of "0" (upstream: a display of "0"), and "="
  * reads an empty operand as 0.
  */
object Calculator extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/calculator.rs")

  enum Ops:
    case None, Add, Sub, Mul, Div, Eq, CE, C, Back

  enum Message:
    case Number(n: Int)
    case Op(op: Ops)
    case Dot

  private def myButton(title: String): Button =
    val b = Button(0, 0, 90, 0, title)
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

  private var out: Output         = null
  private var buttons: Map[String, Button] = Map.empty

  // The loop's variables: the pending operation, the number being typed and the left operand
  private var operation = Ops.None
  private var txt       = "0"
  private var oldVal    = "0"

  private val OpsByLabel = Map("+" -> Ops.Add, "-" -> Ops.Sub, "x" -> Ops.Mul, "/" -> Ops.Div, "=" -> Ops.Eq,
    "CE" -> Ops.CE, "C" -> Ops.C, "@<-" -> Ops.Back)

  /** The message a button labelled `l` sends. */
  private def message(l: String): Message =
    OpsByLabel.get(l).map(Message.Op(_)).getOrElse(if l == "." then Message.Dot else Message.Number(l.toInt))

  /** The loop body: what a button's message does to the display. */
  private def onMessage(msg: Message): Unit = msg match
    case Message.Number(num) =>
      if txt == "0" then txt = ""
      txt += num.toString
      out.value = txt
    case Message.Dot =>
      if operation == Ops.Eq then // as upstream: never true, "=" sets Ops.None
        txt = ""
        operation = Ops.None
        out.value = "0."
        txt = "0."
      if !txt.contains('.') then
        txt += "."
        out.value = txt
    case Message.Op(op) =>
      op match
        case Ops.Add | Ops.Sub | Ops.Div | Ops.Mul =>
          oldVal = out.value
          operation = op
          txt = "0"
          out.value = "0"
        case Ops.Back =>
          txt = txt.dropRight(1)
          if txt.isEmpty then txt = "0"
          out.value = txt
        case Ops.CE =>
          txt = "0"; oldVal = ""
          out.value = txt
        case Ops.C =>
          txt = "0"
          out.value = txt
        case Ops.Eq =>
          val (o, n) = (oldVal.toDoubleOption.getOrElse(0.0), out.value.toDoubleOption.getOrElse(0.0))
          val v = operation match
            case Ops.Div => o / n
            case Ops.Mul => o * n
            case Ops.Add => o + n
            case Ops.Sub => o - n
            case _       => n
          operation = Ops.None
          txt = "0"
          out.value = v.toString
        case _ => ()

  def run(): Unit =
    val (winW, winH, border, butRow) = (400, 500, 20, 180)

    val wind = Window().withLabel("FLTK Calc").withSize(winW, winH)
    wind.centerScreen()
    wind.color = Color.Light3

    out = Output(border, border, winW - 40, 140)
    out.textSize = 36
    out.value = "0"

    val vpack = Pack(border, butRow, winW - 40, 300)
    val rows = List(List("CE", "C", "@<-", "/"), List("7", "8", "9", "x"), List("4", "5", "6", "-"),
      List("1", "2", "3", "+"), List(".", "0", "="))
    for row <- rows do
      val hpack = Pack(0, 0, winW - 40, 60)
      row.foreach(t => buttons += t -> myButton(t))
      hpack.end()
      hpack.packType = PackType.Horizontal
    vpack.end()

    wind.makeResizable(false)
    wind.end()
    App.setScheme(Scheme.Gtk) // show_with_args(["-scheme", "gtk+", "-nokbd"])
    App.setVisibleFocus(false)
    wind.show()
    App.setFocus(buttons("1"))

    val (s, r) = App.channel[Message]()
    for (l, b) <- buttons do b.emit(s, message(l))

    while App.waitEvent() do r.recv().foreach(onMessage)

  /** Runs the loop body on the messages of the buttons `labels`, returns the display. */
  private def press(labels: String*): String =
    labels.foreach(l => onMessage(message(l)))
    out.value

  override def selfTest(): Unit =
    // The display and `txt` stay in step (upstream: a crash, 24.5 and "04")
    assert(press("CE", "=") == "0.0", s"CE = shows '${out.value}'")
    assert(press("1", "2", "+", ".", "5", "=") == "12.5", s"12 + .5 = shows '${out.value}'")
    assert(press("4") == "4", s"a digit after = shows '${out.value}'")
    press("C")
    // 12 + 3 = 15: these messages go through the channel, so the result
    // shows up after the loop has run (checked in finalCheck).
    List("1", "2", "+", "3", "=").foreach(buttons(_).doCallback())

  override def finalCheck(): Unit =
    assert(out.value == "15.0", s"display shows '${out.value}'")
    // The packs were laid out when drawn: the buttons are side by side.
    assert(buttons("2").x == buttons("1").x + 90, s"'2' at x=${buttons("2").x}, '1' at ${buttons("1").x}")
