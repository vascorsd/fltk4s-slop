// Ported from fltk-rs `fltk/examples/calculator2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/calculator2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/calculator2.rs: the dark-themed calculator (flat boxes,
  * hover colors via a handle hook, a Frame as display), driven by a channel.
  *
  * Deviation: as in [[Calculator]] (the loop is the same), `txt` restarts at
  * "0" after an operator, "=" and a Back that empties it, a digit replaces a
  * `txt` of "0", and "=" reads an empty operand as 0. Upstream's `txt` drifts
  * from the display: a digit after "=" showed "04", 1 2 + . 5 = gave 24.5,
  * and "=" after CE crashed parsing "".
  */
object Calculator2 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/calculator2.rs")

  enum Ops:
    case None, Add, Sub, Mul, Div, Eq, CE, C, Back

  enum Message:
    case Number(n: Int)
    case Op(op: Ops)
    case Dot

  private def myButton(title: String): Button =
    val b = Button(0, 0, 100, 0, title)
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
        b.handle { (b, ev) =>
          if ev == Event.Enter then { b.color = Color.fromHex(0x2b2b2b); b.redraw(); true }
          else if ev == Event.Leave then { b.color = Color.fromHex(0x424242); b.redraw(); true }
          else false
        }
    b

  private var out: Frame                   = null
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
      out.label = txt
    case Message.Dot =>
      if operation == Ops.Eq then // as upstream: never true, "=" sets Ops.None
        operation = Ops.None
        out.label = "0."
        txt = "0."
      if !txt.contains('.') then
        txt += "."
        out.label = txt
    case Message.Op(op) =>
      op match
        case Ops.Add | Ops.Sub | Ops.Div | Ops.Mul =>
          oldVal = out.label
          operation = op
          txt = "0"
          out.label = "0"
        case Ops.Back =>
          txt = txt.dropRight(1)
          if txt.isEmpty then txt = "0"
          out.label = txt
        case Ops.CE =>
          txt = "0"; oldVal = ""
          out.label = txt
        case Ops.C =>
          txt = "0"
          out.label = txt
        case Ops.Eq =>
          val (o, n) = (oldVal.toDoubleOption.getOrElse(0.0), out.label.toDoubleOption.getOrElse(0.0))
          val v = operation match
            case Ops.Div => o / n
            case Ops.Mul => o * n
            case Ops.Add => o + n
            case Ops.Sub => o - n
            case _       => n
          operation = Ops.None
          txt = "0"
          out.label = v.toString
        case _ => ()

  def run(): Unit =
    App.setVisibleFocus(false)
    App.background(0x42, 0x42, 0x42)
    val (winW, winH, butRow) = (400, 500, 160)

    val wind = Window().withLabel("FLTK Calc").withSize(winW, winH)
    wind.centerScreen()

    out = Frame(0, 0, winW, 160).withAlign(Align.Right | Align.Inside)
    out.color = Color.fromHex(0x1b1b1b)
    out.box = BoxType.FlatBox
    out.labelColor = Color.White
    out.labelSize = 36
    out.label = "0"

    val vpack = Pack(0, butRow, winW, winH - 170)
    val rows = List(List("CE", "C", "@<-", "/"), List("7", "8", "9", "x"), List("4", "5", "6", "-"),
      List("1", "2", "3", "+"), List(".", "0", "="))
    for row <- rows do
      val hpack = Pack(0, 0, winW, 68)
      row.foreach(t => buttons += t -> myButton(t))
      hpack.end()
      hpack.packType = PackType.Horizontal
    vpack.end()

    wind.makeResizable(false)
    wind.end()
    wind.show()
    App.setFocus(buttons("1"))
    App.getSystemColors()

    val (s, r) = App.channel[Message]()
    for (l, b) <- buttons do b.emit(s, message(l))

    while App.waitEvent() do r.recv().foreach(onMessage)

  /** Runs the loop body on the messages of the buttons `labels`, returns the display. */
  private def press(labels: String*): String =
    labels.foreach(l => onMessage(message(l)))
    out.label

  override def selfTest(): Unit =
    // The display and `txt` stay in step (upstream: a crash, 24.5 and "04")
    assert(press("CE", "=") == "0.0", s"CE = shows '${out.label}'")
    assert(press("1", "2", "+", ".", "5", "=") == "12.5", s"12 + .5 = shows '${out.label}'")
    assert(press("4") == "4", s"a digit after = shows '${out.label}'")
    press("C")
    // 9 / 4 = 2.25: these messages go through the channel, so the result
    // shows up after the loop has run (checked in finalCheck).
    List("9", "/", "4", "=").foreach(buttons(_).doCallback())

  override def finalCheck(): Unit =
    assert(out.label == "2.25", s"display shows '${out.label}'")
    // The hover hook works: an Enter event recolors a digit button.
    val b = buttons("5")
    b.handleEvent(Event.Enter)
    assert(b.color == Color.fromHex(0x2b2b2b), s"hover color ${b.color.toHexString}")
