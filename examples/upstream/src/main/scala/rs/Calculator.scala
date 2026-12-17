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

  def run(): Unit =
    val (winW, winH, border, butRow) = (400, 500, 20, 180)
    var operation = Ops.None
    var txt       = "0"
    var oldVal    = "0"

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
    for d <- 0 to 9 do buttons(d.toString).emit(s, Message.Number(d))
    val ops = Map("+" -> Ops.Add, "-" -> Ops.Sub, "x" -> Ops.Mul, "/" -> Ops.Div, "=" -> Ops.Eq,
      "CE" -> Ops.CE, "C" -> Ops.C, "@<-" -> Ops.Back)
    for (l, op) <- ops do buttons(l).emit(s, Message.Op(op))
    buttons(".").emit(s, Message.Dot)

    while App.waitEvent() do
      r.recv().foreach {
        case Message.Number(num) =>
          if out.value == "0" then txt = ""
          txt += num.toString
          out.value = txt
        case Message.Dot =>
          if operation == Ops.Eq then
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
              out.value = "0"
            case Ops.Back =>
              val v = out.value
              txt = txt.dropRight(1)
              out.value = if v.length > 1 then txt else "0"
            case Ops.CE =>
              txt = "0"; oldVal = ""
              out.value = txt
            case Ops.C =>
              txt = "0"
              out.value = txt
            case Ops.Eq =>
              val (o, n) = (oldVal.toDouble, out.value.toDouble)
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
      }

  // 12 + 3 = 15, then 15 x 4 = 60: the messages go through the channel, so
  // the result shows up after the loop has run (checked in finalCheck).
  override def selfTest(): Unit =
    List("1", "2", "+", "3", "=").foreach(buttons(_).doCallback())

  override def finalCheck(): Unit =
    assert(out.value == "15.0", s"display shows '${out.value}'")
    // The packs were laid out when drawn: the buttons are side by side.
    assert(buttons("2").x == buttons("1").x + 90, s"'2' at x=${buttons("2").x}, '1' at ${buttons("1").x}")
