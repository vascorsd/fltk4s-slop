package fltktest

import fltk.*
import harness.Find

/** Checks [[Valuators]] from outside: the layout and settings the FLUID
  * file gives (types, ranges, colors, dial angles, spinner wrap); each
  * valuator's callback logging its name and value to the terminal, the
  * value in bold (ANSI escapes) and formatted as C's `%g`; the value output
  * logging "???", its user data being on its group. (The program's
  * `ansi(true)` is FLTK's default, src/Fl_Terminal.cxx#L3498: without it
  * the escapes are still read.)
  */
object ValuatorsCheck extends harness.Example:
  def source = harness.Source.fltk("test/valuators.fl")
  def run(): Unit = _root_.fltktest.Valuators.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Valuators as P
    val win = Find.window
    val tty = P.tty
    def byTip[W <: Widget](tip: String)(using ct: scala.reflect.ClassTag[W]): W =
      Find.all[W].find(_.tooltip.contains(tip)).getOrElse(throw AssertionError(s"no widget with tooltip $tip"))

    /** The last line logged (joining the rows it wrapped over), and the
      * part of it in bold.
      */
    def lastLine: (String, String) =
      var r = tty.cursorRow - 1
      var rows = List(tty.u8cDispRow(r).trim)
      while r > 0 && tty.u8cDispRow(r - 1).trim.length == tty.displayColumns do
        r -= 1
        rows = tty.u8cDispRow(r).trim :: rows
      val cells = rows.flatMap(_.cells)
      (cells.map(_.text).mkString, cells.filter(c => (c.attrib.code & Attrib.Bold.code) != 0).map(_.text).mkString)

    // the window and its groups
    assert(win.label == "Valuator classes, showing values for type()" && win.w == 580 && win.h == 640, "line 36")
    assert(win.color == Color(43) && win.selectionColor == Color(43), "line 37")
    val groups = Find.all[Group].filter(g => g.parent.contains(win) && g.box == BoxType.EngravedBox)
    assert(groups.map(_.label) == List("Fl_Slider", "Fl_Value_Slider", "Fl_Value_Input", "Fl_Value_Output", "   Fl_Scrollbar",
      "Fl_Adjuster", "Fl_Counter", "Fl_Spinner", "Fl_Dial", "Fl_Roller"), groups.map(_.label).toString)
    assert(groups.forall(_.labelFont == Font.HelveticaBold), "line 41")
    assert(groups.forall(g => g.align == (if g.label == "   Fl_Scrollbar" then Align.Top | Align.Left | Align.Inside else Align.Top | Align.Inside)), "line 42")

    // the widgets, by class: types and settings from the .fl file
    val sliders = Find.all[Slider]
    assert(sliders.map(_.typeCode) == List(0, 2, 4, 1, 3, 5), sliders.map(_.typeCode).toString)
    assert(sliders.forall(s => s.selectionColor == Color(1) && s.labelSize == 8), "line 47")
    assert(sliders.filter(_.typeCode >= 4).forall(s => s.box == BoxType.FlatBox && s.color == Color(10)), "line 48")
    val vsliders = Find.all[ValueSlider]
    assert(vsliders.map(_.typeCode) == List(0, 2, 4, 1, 3, 5) && vsliders.forall(_.selectionColor == Color(1)), "line 50")
    val vi = byTip[ValueInput]("Value Input")
    val vo = byTip[ValueOutput]("Value Output")
    assert(vi.maximum == 100 && vi.step == 0.1 && vo.maximum == 100 && vo.step == 0.1, "line 53")
    val hsb = byTip[Scrollbar]("Horizontal Scrollbar")
    val vsb = byTip[Scrollbar]("Vertical Scrollbar")
    assert(hsb.typeCode == 1 && vsb.typeCode == 0 && hsb.value == 20 && vsb.value == 20 && vsb.maximum == 100, "line 56")
    assert(vsb.align == (Align.Top | Align.Left | Align.Right), "line 57")
    assert(Find.all[Adjuster].size == 2 && Find.all[Roller].map(_.typeCode) == List(0, 1), "line 58")
    assert(Find.all[Counter].map(_.typeCode) == List(0, 1), "line 59")
    val spinners = Find.all[Spinner]
    val (si, sf) = (spinners(0), spinners(1))
    assert(si.minimum == -30 && si.maximum == 30 && si.step == 2 && si.value == 5 && si.wrap, "line 62")
    assert(sf.typeCode == 1 && sf.minimum == 0 && sf.maximum == 1 && sf.step == 0.01 && sf.value == 0.05 && !sf.wrap, "line 63")
    assert(spinners.forall(s => s.align == Align.Bottom && s.labelSize == 8), "line 64")
    val dials = Find.all[Dial]
    assert(dials.map(_.typeCode) == List(0, 1, 2) && dials.map(_.value) == List(0.5, 0.5, 1.0), "line 66")
    // angles(0,315) and (0,360) set; the line dial keeps FLTK's 45..315 (src/Fl_Dial.cxx)
    assert(dials.map(_.angles) == List((0, 315), (45, 315), (0, 360)), dials.map(_.angles).toString)
    assert(dials.forall(d => d.color == Color(10) && d.selectionColor == Color(1)), "line 69")
    val note = Find.all[Frame].find(_.label.startsWith("Some widgets have color(FL_GREEN)")).get
    assert(note.box == BoxType.BorderFrame && note.align == Align.Wrap && note.labelSize == 11 && note.color == Color(0), "line 71")
    assert(tty.x == 10 && tty.y == 513 && tty.w == 560 && tty.h == 117 && tty.ansi, "line 72")

    // every valuator logs its name and value, the value in bold, as %g
    val valuators: List[Widget & ValuatorExt] = sliders ++ vsliders ++ List(vi, vo, hsb, vsb) ++ Find.all[Adjuster] ++
      Find.all[Counter] ++ dials ++ Find.all[Roller]
    assert(valuators.size == 25, s"line 77: ${valuators.size}")
    val values = List(0.25, 3.0, 0.1, 1e-5, 1234567.0, -2.5)
    // (dials inside their range: FLTK draws a dial at its value's angle, and
    // with cairo (Linux) 1234567 turns take minutes to fill, FINDINGS 15.4)
    for (v, i) <- valuators.zipWithIndex do
      val x = v match
        case d: Dial => values(i % values.size).max(d.minimum).min(d.maximum)
        case _       => values(i % values.size)
      v.value = x
      v.doCallback()
      val name = P.names.getOrElse(v, "???")
      val shown = P.g(v.value)
      assert(lastLine == (s"callback(): $name value() = $shown", shown), s"${v.label}: $lastLine")
    // %g: what C prints
    assert(List(0.25, 3.0, 1e-5, 1234567.0, 0.05, 20.0).map(P.g) == List("0.25", "3", "1e-05", "1.23457e+06", "0.05", "20"), "line 87")
    // the value output's user data is on its group: "???"
    vo.value = 7
    vo.doCallback()
    assert(lastLine._1 == "callback(): ??? value() = 7", lastLine._1)
    // names as the .fl file has them (the first value slider's is "FL_VERT_SLIDER")
    assert(P.names(vsliders.head) == "FL_VERT_SLIDER" && P.names(sliders.head) == "Fl_Slider FL_VERT_SLIDER", "line 93")
    // spinners through their own callback
    sf.value = 0.05
    sf.doCallback()
    assert(lastLine == ("callback(): Fl_Spinner FL_FLOAT_INPUT value() = 0.05", "0.05"), lastLine.toString)
    si.value = -30
    si.doCallback()
    assert(lastLine == ("callback(): Fl_Spinner FL_INT_INPUT value() = -30", "-30"), lastLine.toString)
