package fltktest

import fltk.*
import harness.Find

/** Checks [[Keyboard]] from outside: every widget against keyboard_ui.fl
  * (a table taken from the .fl file by a script); the key names against
  * the original's code, compiled with FLTK and run on the same key codes;
  * the buttons lit for given keys held down and shift flags, and the two
  * outputs; the mouse wheel turning the dials; the window keeping mouse and
  * focus events from its widgets while passing keys on; the global handler
  * that keeps Esc from closing the window. cfltk can't set event data, so
  * the state is given to the functions the event loop calls with FLTK's.
  */
object KeyboardCheck extends harness.Example:
  def source = harness.Source.fltk("test/keyboard.cxx")
  def run(): Unit = _root_.fltktest.Keyboard.main(Array.empty)

  /** Every widget of keyboard_ui.fl in order: class, label, x y w h, label size,
    * align, label type and color ("-": unset), callback, user data. Extracted from
    * the .fl file by a script, user data evaluated with FL/Enumerations.H. */
  val fromFluid: List[String] = List(
    "Output|Fl::event_key():|15 20 170 30|9|5|-|-||0",
    "Output|Fl::event_text():|195 20 190 30|9|5|-|-||0",
    "Button|Esc |15 70 20 20|8|-|-|-|key_cb|65307",
    "Button|F1|50 70 20 20|10|-|-|-|key_cb|65470",
    "Button|F2|70 70 20 20|10|-|-|-|key_cb|65471",
    "Button|F3|90 70 20 20|10|-|-|-|key_cb|65472",
    "Button|F4|110 70 20 20|10|-|-|-|key_cb|65473",
    "Button|F5|140 70 20 20|10|-|-|-|key_cb|65474",
    "Button|F6|160 70 20 20|10|-|-|-|key_cb|65475",
    "Button|F7|180 70 20 20|10|-|-|-|key_cb|65476",
    "Button|F8|200 70 20 20|10|-|-|-|key_cb|65477",
    "Button|F9|230 70 20 20|10|-|-|-|key_cb|65478",
    "Button|F10|250 70 20 20|10|-|-|-|key_cb|65479",
    "Button|F11|270 70 20 20|10|-|-|-|key_cb|65480",
    "Button|F12|290 70 20 20|10|-|-|-|key_cb|65481",
    "Button|Print |325 70 20 20|8|-|-|-|key_cb|65377",
    "Button|Sclk |345 70 20 20|8|-|-|-|key_cb|65300",
    "Button|Paus |365 70 20 20|8|-|-|-|key_cb|65299",
    "Button|Help|400 70 20 20|8|-|-|-|key_cb|65384",
    "Button|=|420 70 20 20|10|-|-|-|key_cb|65469",
    "Dial|x:|440 70 20 20|9|5|-|-|wheel_cb|0",
    "Dial|y:|460 70 20 20|9|5|-|-|wheel_cb|0",
    "Button|`|15 100 20 20|10|-|-|-|key_cb|0",
    "Button|1|35 100 20 20|10|-|-|-|key_cb|0",
    "Button|2|55 100 20 20|10|-|-|-|key_cb|0",
    "Button|3|75 100 20 20|10|-|-|-|key_cb|0",
    "Button|4|95 100 20 20|10|-|-|-|key_cb|0",
    "Button|5|115 100 20 20|10|-|-|-|key_cb|0",
    "Button|6|135 100 20 20|10|-|-|-|key_cb|0",
    "Button|7|155 100 20 20|10|-|-|-|key_cb|0",
    "Button|8|175 100 20 20|10|-|-|-|key_cb|0",
    "Button|9|195 100 20 20|10|-|-|-|key_cb|0",
    "Button|0|215 100 20 20|10|-|-|-|key_cb|0",
    "Button|-|235 100 20 20|10|-|-|-|key_cb|0",
    "Button|=|255 100 20 20|10|-|-|-|key_cb|0",
    "Button|Bksp|275 100 35 20|8|20|SHADOW_LABEL|-|key_cb|65288",
    "Button|Ins |325 100 20 20|8|-|-|-|key_cb|65379",
    "Button|Home|345 100 20 20|8|-|-|-|key_cb|65360",
    "Button|pgup |365 100 20 20|8|-|-|-|key_cb|65365",
    "Button|Num|400 100 20 20|8|-|-|-|key_cb|65407",
    "Button|/|420 100 20 20|10|-|-|-|key_cb|65455",
    "Button|*|440 100 20 20|10|-|-|-|key_cb|65450",
    "Button|-|460 100 20 20|10|-|-|-|key_cb|65453",
    "Button|Tab|15 120 27 20|8|20|-|-|key_cb|65289",
    "Button|Q|42 120 20 20|10|-|-|-|key_cb|0",
    "Button|W|62 120 20 20|10|-|-|-|key_cb|0",
    "Button|E|82 120 20 20|10|-|-|-|key_cb|0",
    "Button|R|102 120 20 20|10|-|-|-|key_cb|0",
    "Button|T|122 120 20 20|10|-|-|-|key_cb|0",
    "Button|Y|142 120 20 20|10|-|-|-|key_cb|0",
    "Button|U|162 120 20 20|10|-|-|-|key_cb|0",
    "Button|I|182 120 20 20|10|-|-|-|key_cb|0",
    "Button|O|202 120 20 20|10|-|-|-|key_cb|0",
    "Button|P|222 120 20 20|10|-|-|-|key_cb|0",
    "Button|[|242 120 20 20|10|-|-|-|key_cb|0",
    "Button|]|262 120 20 20|10|-|-|-|key_cb|0",
    "Button|\\|282 120 28 20|10|20|-|-|key_cb|0",
    "Button|Del |325 120 20 20|8|-|-|-|key_cb|65535",
    "Button|End |345 120 20 20|8|-|-|-|key_cb|65367",
    "Button|pgdn |365 120 20 20|8|-|-|-|key_cb|65366",
    "Button|7|400 120 20 20|10|-|-|-|key_cb|65463",
    "Button|8|420 120 20 20|10|-|-|-|key_cb|65464",
    "Button|9|440 120 20 20|10|-|-|-|key_cb|65465",
    "Button|+|460 120 20 40|10|17|-|-|key_cb|65451",
    "Button|Lock|15 140 36 20|8|20|-|-|key_cb|65509",
    "Button|A|51 140 20 20|10|-|-|-|key_cb|0",
    "Button|S|71 140 20 20|10|-|-|-|key_cb|0",
    "Button|D|91 140 20 20|10|-|-|-|key_cb|0",
    "Button|F|111 140 20 20|10|-|-|-|key_cb|0",
    "Button|G|131 140 20 20|10|-|-|-|key_cb|0",
    "Button|H|151 140 20 20|10|-|-|-|key_cb|0",
    "Button|J|171 140 20 20|10|-|-|-|key_cb|0",
    "Button|K|191 140 20 20|10|-|-|-|key_cb|0",
    "Button|L|211 140 20 20|10|-|-|-|key_cb|0",
    "Button|;|231 140 20 20|10|-|-|-|key_cb|0",
    "Button|'|251 140 20 20|10|-|-|-|key_cb|0",
    "Button|Enter|271 140 39 20|8|20|-|-|key_cb|65293",
    "Button|4|400 140 20 20|10|-|-|-|key_cb|65460",
    "Button|5|420 140 20 20|10|-|-|-|key_cb|65461",
    "Button|6|440 140 20 20|10|-|-|-|key_cb|65462",
    "Button|Shift|15 160 45 20|8|20|-|-|key_cb|65505",
    "Button|Z|60 160 20 20|10|-|-|-|key_cb|0",
    "Button|X|80 160 20 20|10|-|-|-|key_cb|0",
    "Button|C|100 160 20 20|10|-|-|-|key_cb|0",
    "Button|V|120 160 20 20|10|-|-|-|key_cb|0",
    "Button|B|140 160 20 20|10|-|-|-|key_cb|0",
    "Button|N|160 160 20 20|10|-|-|-|key_cb|0",
    "Button|M|180 160 20 20|10|-|-|-|key_cb|0",
    "Button|,|200 160 20 20|10|-|-|-|key_cb|0",
    "Button|.|220 160 20 20|10|-|-|-|key_cb|0",
    "Button|/|240 160 20 20|10|-|-|-|key_cb|0",
    "Button|Shift|260 160 50 20|8|20|-|-|key_cb|65506",
    "Button|@8->|345 160 20 20|10|-|SHADOW_LABEL|47|key_cb|65362",
    "Button|1|400 160 20 20|10|-|-|-|key_cb|65457",
    "Button|2|420 160 20 20|10|-|-|-|key_cb|65458",
    "Button|3|440 160 20 20|10|-|-|-|key_cb|65459",
    "Button||460 160 20 40|14|-|-|-|key_cb|65421",
    "Button|Ctrl|15 180 30 20|8|20|-|-|key_cb|65507",
    "Button|Meta |45 180 30 20|8|-|-|-|key_cb|65511",
    "Button|Alt |75 180 30 20|8|-|-|-|key_cb|65513",
    "Button||105 180 85 20|10|-|-|-|key_cb|32",
    "Button|Alt |190 180 30 20|8|-|-|-|key_cb|65514",
    "Button|Meta |220 180 30 20|8|-|-|-|key_cb|65512",
    "Button|Menu |250 180 30 20|8|-|-|-|key_cb|65383",
    "Button|Ctrl|280 180 30 20|8|20|-|-|key_cb|65508",
    "Button|@4->|325 180 20 20|10|-|SHADOW_LABEL|47|key_cb|65361",
    "Button|@2->|345 180 20 20|10|-|SHADOW_LABEL|47|key_cb|65364",
    "Button|@6->|365 180 20 20|10|-|SHADOW_LABEL|47|key_cb|65363",
    "Button|0|400 180 40 20|10|20|-|-|key_cb|65456",
    "Button|.|440 180 20 20|10|-|-|-|key_cb|65454",
    "Box|Fl::event_state():|400 15 80 0|9|5|-|-||0",
    "Button|shift |400 15 20 10|8|-|-|-|shift_cb|65536",
    "Button|lock |420 15 20 10|8|-|-|-|shift_cb|131072",
    "Button|ctrl|440 15 20 10|8|-|-|-|shift_cb|262144",
    "Button|alt|460 15 20 10|8|-|-|-|shift_cb|524288",
    "Button|num|400 25 20 10|8|-|-|-|shift_cb|1048576",
    "Button|?|420 25 20 10|8|-|-|-|shift_cb|32",
    "Button|meta |440 25 20 10|8|-|-|-|shift_cb|4194304",
    "Button|sclk|460 25 20 10|8|-|-|-|shift_cb|8388608",
    "Button|b1|400 35 20 10|8|-|-|-|shift_cb|16777216",
    "Button|b2|420 35 20 10|8|-|-|-|shift_cb|33554432",
    "Button|b3|440 35 20 10|8|-|-|-|shift_cb|67108864",
    "Button|bck|460 35 20 10|8|-|-|-|shift_cb|134217728",
    "Button|fwd|400 45 20 10|8|-|-|-|shift_cb|268435456",
    "Button|?|420 45 20 10|8|-|-|-|shift_cb|8192",
    "Button|?|440 45 20 10|8|-|-|-|shift_cb|16384",
    "Button|?|460 45 20 10|8|-|-|-|shift_cb|32768")

  /** `keyname` in the original, compiled against FLTK 1.4.5 and run on these codes. */
  val fromC: List[(Int, String)] = List(
    0 -> "0",
    1 -> "'\u0001'",
    9 -> "'\u0009'",
    32 -> "' '",
    97 -> "'a'",
    81 -> "'Q'",
    126 -> "'~'",
    127 -> "'\u007f'",
    128 -> "0x0080",
    159 -> "0x009f",
    160 -> "'\u00a0'",
    233 -> "'\u00e9'",
    255 -> "'\u00ff'",
    256 -> "0x0100",
    4660 -> "0x1234",
    65255 -> "0xfee7",
    65256 -> "FL_Button+0",
    65259 -> "FL_Button+3",
    65263 -> "FL_Button+7",
    65264 -> "0xfef0",
    65292 -> "FL_Iso_Key",
    65307 -> "FL_Escape",
    65407 -> "FL_Num_Lock",
    65408 -> "FL_KP+'",
    65456 -> "FL_KP+'0'",
    65469 -> "FL_KP+'='",
    65421 -> "FL_KP+'\u000d'",
    65469 -> "FL_KP+'='",
    65469 -> "FL_KP+'='",
    65470 -> "FL_F+1",
    65481 -> "FL_F+12",
    65504 -> "FL_F+35",
    65505 -> "FL_Shift_L",
    65505 -> "FL_Shift_L",
    65509 -> "FL_Caps_Lock",
    65514 -> "FL_Alt_R",
    65535 -> "FL_Delete",
    65027 -> "FL_Alt_Gr",
    65028 -> "0xfe04",
    65536 -> "0x10000")

  override def selfTest(): Unit =
    import _root_.fltktest.Keyboard as P
    val win = P.window
    def geom(w: Widget) = s"${w.x} ${w.y} ${w.w} ${w.h}"
    def same(a: Widget, b: Widget) = a.widgetPtr == b.widgetPtr

    // the window and every widget
    assert(win.w == 495 && win.h == 215 && win.label == "keyboard", "line 201")
    val kids = win.children.toList
    assert(kids.size == fromFluid.size && fromFluid.size == 127, s"line 203: ${kids.size}")
    for (w, row) <- kids.zip(fromFluid) do
      val Array(kind, label, xywh, size, align, ltype, lcolor, cb, arg) = row.split("\\|", -1)
      val k = w match
        case _: Output => "Output"
        case _: Button => "Button"
        case _: Dial   => "Dial"
        case _: Frame  => "Box"
        case _         => "?"
      assert(k == kind && w.label == label && geom(w) == xywh && w.labelSize == size.toInt, s"line 212: $row: $k ${w.label} ${geom(w)} ${w.labelSize}")
      assert(w.align.code == (if align == "-" then 0 else align.toInt), s"line 213: $row: align ${w.align}")
      assert(w.labelType == (if ltype == "SHADOW_LABEL" then LabelType.Shadow else LabelType.Normal), s"line 214: $row")
      assert(w.labelColor.code == (if lcolor == "-" then 0 else lcolor.toInt), s"line 215: $row")
      val marked = cb match
        case "key_cb"   => P.keyButtons.find((b, _) => same(b, w)).map(_._2)
        case "shift_cb" => P.shiftButtons.find((b, _) => same(b, w)).map(_._2)
        case "wheel_cb" => Option.when(same(w, P.rollerX) || same(w, P.rollerY))(0)
        case _          => Some(0)
      assert(marked.contains(arg.toInt), s"line 221: $row: $marked")
    assert(P.keyButtons.size == 106 && P.shiftButtons.size == 16, "line 222")
    assert(P.shiftButtons.forall((b, _) => b.box == BoxType.ThinUpBox && b.selectionColor == Color(3)), "line 223")
    for d <- List(P.rollerX, P.rollerY) do
      assert(d.box == BoxType.RoundUpBox && d.selectionColor == Color(49) && d.step == 0.1, "line 225")
    assert(same(kids(0), P.keyOutput) && same(kids(1), P.textOutput), "line 226")

    // key names, as the original's code gives them
    for (k, want) <- fromC do
      assert(P.keyName(k) == want, s"line 230: $k: ${P.keyName(k)} for $want")

    // the buttons lit: keys by user data, or their label's first character;
    // shift flags by their bit
    def lit = (P.keyButtons ++ P.shiftButtons).collect { case (b, _) if b.value => (b.label, b.x, b.y) }.toSet
    val held = Set(Key.ShiftL.code, 'Q'.toInt, ' '.toInt, 0xff80 + '7', Key.KPEnter.code, 0xffbd + 12)
    P.update(held.contains, 0x00010000 | 0x01000000 | 0x2000, 0xffbd + 3, "abc")
    assert(lit == Set(("Shift", 15, 160), ("Q", 42, 120), ("", 105, 180), ("7", 400, 120), ("", 460, 160),
      ("F12", 290, 70), ("shift ", 400, 15), ("b1", 400, 35), ("?", 420, 45)), s"line 238: $lit")
    assert(P.keyOutput.value == "FL_F+3" && P.textOutput.value == "abc", "line 239")
    P.update(_ => false, 0, 0, "")
    assert(lit.isEmpty && P.keyOutput.value == "0" && P.textOutput.value == "", "line 241")
    P.update(_ == '`'.toInt, 0x8000, 0xe9, "é")
    assert(lit == Set(("`", 15, 100), ("?", 460, 45)) && P.keyOutput.value == "'é'" && P.textOutput.value == "é", s"line 243: $lit")
    // FLTK's own state: no key is held on a quiet desktop
    P.updateFromEvent()
    assert(P.keyButtons.forall(!_._1.value), "line 246")

    // the wheel turns the dials a step per notch
    val (x0, y0) = (P.rollerX.value, P.rollerY.value)
    P.wheel(1, -2)
    assert(math.abs(P.rollerX.value - x0 - 0.1) < 1e-9 && math.abs(P.rollerY.value - y0 + 0.2) < 1e-9, "line 251")

    // the window takes mouse and focus events, so no widget gets them; it
    // passes keys on (no widget has the focus, so nothing uses them)
    for e <- List(Event.Push, Event.Released, Event.Drag, Event.Move, Event.Enter, Event.Focus, Event.MouseWheel) do
      assert(win.handleEvent(e), s"line 256: $e")
    assert(!App.focus.exists(f => kids.exists(same(_, f))) && P.keyButtons.forall(!_._1.value), s"line 257: ${App.focus} $lit")
    assert(!win.handleEvent(Event.KeyDown) && !win.handleEvent(Event.KeyUp), "line 258")

    // the global handler takes Esc as a shortcut, and nothing else
    assert(P.handle(Event.Shortcut, Key.Escape), "line 261")
    assert(!P.handle(Event.Shortcut, Key('a')) && !P.handle(Event.KeyDown, Key.Escape), "line 262")
