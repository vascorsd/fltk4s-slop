// Ported from FLTK `test/keyboard.cxx`, with its UI `test/keyboard_ui.fl` (a FLUID file,
// translated by hand) and `test/keyboard.h`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/keyboard.cxx
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/keyboard_ui.fl
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/keyboard: continuously displays FLTK's event state. A
  * keyboard of buttons lights up the keys held down, a row of small ones
  * the shift flags and mouse buttons (`Fl::event_state()`); two outputs show
  * `Fl::event_key()` by name and `Fl::event_text()`; two dials turn with
  * the mouse wheel. The window's own `handle()` keeps every event from its
  * widgets, and a global handler stops Esc from closing it.
  *
  * Deviation: the window is shown without the command line (the original
  * passes argv to `show`, which also titles it with the program's name,
  * "keyboard"; the port sets that title).
  */
object Keyboard:
  var window: PlainWindow = null
  var keyOutput: Output = null
  var textOutput: Output = null
  var rollerX: Dial = null
  var rollerY: Dial = null
  /** The buttons `key_cb` marks, with their user data (0: the key is the
    * label's first character), in the window's order.
    */
  var keyButtons: Vector[(Button, Int)] = Vector.empty
  /** The buttons `shift_cb` marks, with the `Fl::event_state()` bit each shows. */
  var shiftButtons: Vector[(Button, Int)] = Vector.empty

  // FL/Enumerations.H
  private val FL_F = 0xffbd
  private val FL_F_Last = 0xffe0
  private val FL_KP = 0xff80
  private val FL_KP_Last = 0xffbd
  private val FL_Button = 0xfee8
  private def F(n: Int) = FL_F + n
  private def KP(c: Char) = FL_KP + c

  /** `key_table`: names of the other keys. */
  val keyTable: Vector[(Int, String)] = Vector(
    Key.Escape.code -> "FL_Escape", Key.BackSpace.code -> "FL_BackSpace", Key.Tab.code -> "FL_Tab",
    Key.IsoKey.code -> "FL_Iso_Key", Key.Enter.code -> "FL_Enter", Key.Print.code -> "FL_Print",
    Key.ScrollLock.code -> "FL_Scroll_Lock", Key.Pause.code -> "FL_Pause", Key.Insert.code -> "FL_Insert",
    Key.Home.code -> "FL_Home", Key.PageUp.code -> "FL_Page_Up", Key.Delete.code -> "FL_Delete",
    Key.End.code -> "FL_End", Key.PageDown.code -> "FL_Page_Down", Key.Left.code -> "FL_Left",
    Key.Up.code -> "FL_Up", Key.Right.code -> "FL_Right", Key.Down.code -> "FL_Down",
    Key.ShiftL.code -> "FL_Shift_L", Key.ShiftR.code -> "FL_Shift_R", Key.ControlL.code -> "FL_Control_L",
    Key.ControlR.code -> "FL_Control_R", Key.CapsLock.code -> "FL_Caps_Lock", Key.AltL.code -> "FL_Alt_L",
    Key.AltR.code -> "FL_Alt_R", Key.MetaL.code -> "FL_Meta_L", Key.MetaR.code -> "FL_Meta_R",
    Key.Menu.code -> "FL_Menu", Key.Help.code -> "FL_Help", Key.NumLock.code -> "FL_Num_Lock",
    Key.KPEnter.code -> "FL_KP_Enter", 0xfe03 -> "FL_Alt_Gr")

  /** This is used to stop Esc from exiting the program. Other keystrokes
    * like zoom keys (ctrl/+/-/0) must pass though.
    */
  def handle(e: Event, key: Key): Boolean = e == Event.Shortcut && key == Key.Escape

  /** `MyWindow::handle` for the mouse wheel: the dials turn by a step per notch. */
  def wheel(dx: Int, dy: Int): Unit =
    rollerX.value = rollerX.value + dx * rollerX.step
    rollerY.value = rollerY.value + dy * rollerY.step

  /** The name shown for key code `k`. */
  def keyName(k: Int): String =
    // (cut at a NUL, as the C string is: FL_KP itself is "FL_KP+'")
    keyName0(k).takeWhile(_ != '\u0000')
  private def keyName0(k: Int): String =
    if k == 0 then "0"
    else if k < 128 then s"'${k.toChar}'" // ASCII
    else if k >= 0xa0 && k <= 0xff then s"'${k.toChar}'" // ISO-8859-1 (international keyboards)
    else if k > FL_F && k <= FL_F_Last then s"FL_F+${k - FL_F}"
    else if k >= FL_KP && k <= FL_KP_Last then s"FL_KP+'${(k - FL_KP).toChar}'"
    else if k >= FL_Button && k <= FL_Button + 7 then s"FL_Button+${k - FL_Button}"
    else keyTable.find(_._1 == k).fold(f"0x$k%04x")(_._2)

  /** What `main` does after each event: update all the buttons with the
    * current key and shift state, then the two outputs.
    */
  def update(keyDown: Int => Boolean, state: Int, key: Int, text: String): Unit =
    for (btn, arg) <- keyButtons do
      val i = if arg != 0 then arg else btn.label.head.toInt
      val down = keyDown(i)
      if btn.value != down then btn.value = down
    for (btn, mask) <- shiftButtons do
      val on = (state & mask) != 0
      if btn.value != on then btn.value = on
    val keyname = keyName(key)
    if keyOutput.value != keyname then keyOutput.value = keyname
    if textOutput.value != text then textOutput.value = text

  /** `update` with FLTK's event state. */
  def updateFromEvent(): Unit =
    update(i => App.eventKeyDown(Key(i)), App.eventState.code, App.eventKey.code, App.eventText)

  /** `make_window()`, from keyboard_ui.fl. */
  def makeWindow(): PlainWindow =
    val w = PlainWindow(495, 215, "") // no label (main gives it one)
    // MyWindow::handle: the wheel turns the dials; every other event is left
    // unhandled without being passed on, so the widgets get none. Through
    // cfltk the hook runs first (with superHandleFirst(false)) and an event
    // it declines goes on to Fl_Window::handle, so the hook takes the mouse
    // and focus events instead. Keys go on: no widget can get the focus, so
    // Fl_Group's navigation does nothing, and FLTK offers each key as a
    // shortcut, as for the original.
    w.superHandleFirst(false)
    w.handle { (_, e) =>
      e match
        case Event.MouseWheel =>
          wheel(App.eventDx, App.eventDy); true
        case Event.Push | Event.Released | Event.Drag | Event.Move | Event.Enter | Event.Leave |
             Event.Focus | Event.Unfocus | Event.DndEnter | Event.DndDrag | Event.DndLeave | Event.DndRelease =>
          true
        case _ => false
    }

    keyOutput = Output(15, 20, 170, 30, "Fl::event_key():")
    keyOutput.labelSize = 9; keyOutput.align = Align.Top | Align.Left
    textOutput = Output(195, 20, 190, 30, "Fl::event_text():")
    textOutput.labelSize = 9; textOutput.align = Align.Top | Align.Left

    val keys = Vector.newBuilder[(Button, Int)]
    /** A `key_cb` button: user data `arg` (0 for none). */
    def key(x: Int, y: Int, w: Int, h: Int, label: String | Null, arg: Int = 0, size: Int = 10, align: Option[Align] = None): Button =
      val b = if label == null then Button(x, y, w, h) else Button(x, y, w, h, label)
      b.labelSize = size
      align.foreach(b.align = _)
      keys += b -> arg
      b
    val left = Some(Align.Left | Align.Inside) // align 20
    def arrow(x: Int, y: Int, label: String, arg: Int): Unit =
      val b = key(x, y, 20, 20, label, arg)
      b.labelType = LabelType.Shadow
      b.labelColor = Color(47)

    key(15, 70, 20, 20, "Esc ", Key.Escape.code, 8)
    for (n, x) <- (1 to 12).zip(List(50, 70, 90, 110, 140, 160, 180, 200, 230, 250, 270, 290)) do
      key(x, 70, 20, 20, s"F$n", F(n))
    key(325, 70, 20, 20, "Print ", Key.Print.code, 8)
    key(345, 70, 20, 20, "Sclk ", Key.ScrollLock.code, 8)
    key(365, 70, 20, 20, "Paus ", Key.Pause.code, 8)
    key(400, 70, 20, 20, "Help", Key.Help.code, 8)
    key(420, 70, 20, 20, "=", KP('='))
    def dial(x: Int, label: String): Dial =
      val d = Dial(x, 70, 20, 20, label)
      d.box = BoxType.RoundUpBox
      d.selectionColor = Color(49)
      d.labelSize = 9
      d.align = Align.Top | Align.Left
      d.step = 0.1
      d.setCallback(_ => ()) // wheel_cb: only marks the dials
      d
    rollerX = dial(440, "x:")
    rollerY = dial(460, "y:")

    for (l, i) <- "`1234567890-=".zipWithIndex do key(15 + 20 * i, 100, 20, 20, l.toString)
    key(275, 100, 35, 20, "Bksp", Key.BackSpace.code, 8, left).labelType = LabelType.Shadow
    key(325, 100, 20, 20, "Ins ", Key.Insert.code, 8)
    key(345, 100, 20, 20, "Home", Key.Home.code, 8)
    key(365, 100, 20, 20, "pgup ", Key.PageUp.code, 8)
    key(400, 100, 20, 20, "Num", Key.NumLock.code, 8)
    key(420, 100, 20, 20, "/", KP('/'))
    key(440, 100, 20, 20, "*", KP('*'))
    key(460, 100, 20, 20, "-", KP('-'))

    key(15, 120, 27, 20, "Tab", Key.Tab.code, 8, left)
    for (l, i) <- "QWERTYUIOP[]".zipWithIndex do key(42 + 20 * i, 120, 20, 20, l.toString)
    key(282, 120, 28, 20, "\\", 0, 10, left)
    key(325, 120, 20, 20, "Del ", Key.Delete.code, 8)
    key(345, 120, 20, 20, "End ", Key.End.code, 8)
    key(365, 120, 20, 20, "pgdn ", Key.PageDown.code, 8)
    key(400, 120, 20, 20, "7", KP('7'))
    key(420, 120, 20, 20, "8", KP('8'))
    key(440, 120, 20, 20, "9", KP('9'))
    key(460, 120, 20, 40, "+", KP('+'), 10, Some(Align.Top | Align.Inside)) // align 17

    key(15, 140, 36, 20, "Lock", Key.CapsLock.code, 8, left)
    for (l, i) <- "ASDFGHJKL;'".zipWithIndex do key(51 + 20 * i, 140, 20, 20, l.toString)
    key(271, 140, 39, 20, "Enter", Key.Enter.code, 8, left)
    key(400, 140, 20, 20, "4", KP('4'))
    key(420, 140, 20, 20, "5", KP('5'))
    key(440, 140, 20, 20, "6", KP('6'))

    key(15, 160, 45, 20, "Shift", Key.ShiftL.code, 8, left)
    for (l, i) <- "ZXCVBNM,./".zipWithIndex do key(60 + 20 * i, 160, 20, 20, l.toString)
    key(260, 160, 50, 20, "Shift", Key.ShiftR.code, 8, left)
    arrow(345, 160, "@8->", Key.Up.code)
    key(400, 160, 20, 20, "1", KP('1'))
    key(420, 160, 20, 20, "2", KP('2'))
    key(440, 160, 20, 20, "3", KP('3'))
    key(460, 160, 20, 40, null, Key.KPEnter.code, 14) // FLTK's default size

    key(15, 180, 30, 20, "Ctrl", Key.ControlL.code, 8, left)
    key(45, 180, 30, 20, "Meta ", Key.MetaL.code, 8)
    key(75, 180, 30, 20, "Alt ", Key.AltL.code, 8)
    key(105, 180, 85, 20, null, ' '.toInt)
    key(190, 180, 30, 20, "Alt ", Key.AltR.code, 8)
    key(220, 180, 30, 20, "Meta ", Key.MetaR.code, 8)
    key(250, 180, 30, 20, "Menu ", Key.Menu.code, 8)
    key(280, 180, 30, 20, "Ctrl", Key.ControlR.code, 8, left)
    arrow(325, 180, "@4->", Key.Left.code)
    arrow(345, 180, "@2->", Key.Down.code)
    arrow(365, 180, "@6->", Key.Right.code)
    key(400, 180, 40, 20, "0", KP('0'), 10, left)
    key(440, 180, 20, 20, ".", KP('.'))
    keyButtons = keys.result()

    val title = Frame(400, 15, 80, 0, "Fl::event_state():")
    title.labelSize = 9; title.align = Align.Top | Align.Left

    // FL_SHIFT, FL_CAPS_LOCK, FL_CTRL, FL_ALT, FL_NUM_LOCK, FL_META,
    // FL_SCROLL_LOCK and FL_BUTTON1..5 (FL/Enumerations.H), and three bits
    // with no name
    val flags = List(
      ("shift ", 0x00010000), ("lock ", 0x00020000), ("ctrl", 0x00040000), ("alt", 0x00080000),
      ("num", 0x00100000), ("?", 0x20), ("meta ", 0x00400000), ("sclk", 0x00800000),
      ("b1", 0x01000000), ("b2", 0x02000000), ("b3", 0x04000000), ("bck", 0x08000000),
      ("fwd", 0x10000000), ("?", 0x2000), ("?", 0x4000), ("?", 0x8000))
    shiftButtons = flags.zipWithIndex.map { case ((l, mask), i) =>
      val b = Button(400 + 20 * (i % 4), 15 + 10 * (i / 4), 20, 10, l)
      b.box = BoxType.ThinUpBox
      b.selectionColor = Color(3)
      b.labelSize = 8
      b -> mask
    }.toVector
    for (b, _) <- keyButtons ++ shiftButtons do b.setCallback(_ => ()) // key_cb, shift_cb: only mark them
    w.end()
    w

  def main(args: Array[String]): Unit =
    App.addHandler(e => handle(e, App.eventKey))
    window = makeWindow()
    window.label = "keyboard"
    window.show()
    while App.waitEvent() do updateFromEvent()
