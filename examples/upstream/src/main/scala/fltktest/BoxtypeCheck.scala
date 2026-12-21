package fltktest

import fltk.*
import harness.Find

/** Checks [[Boxtype]] from outside: 48 buttons, each drawn with the box
  * type its label names (FL_UP_BOX: `BoxType.UpBox`), placed four to a row
  * with the rows' gaps where the C++ skips slots; the title names the
  * scheme; the scheme choice sets it.
  */
object BoxtypeCheck extends harness.Example:
  def source = harness.Source.fltk("test/boxtype.cxx")
  def run(): Unit = _root_.fltktest.Boxtype.main(Array.empty)

  override def selfTest(): Unit =
    val win = Find.window
    val buttons = Find.all[fltk.Button].filter(_.label.startsWith("FL_"))
    assert(buttons.size == 48, s"${buttons.size} buttons")
    // the type each label names: FL_RSHADOW_BOX is BoxType.RShadowBox
    for b <- buttons do
      val name = b.label.stripPrefix("FL_").split('_').map(_.toLowerCase.capitalize).mkString
      assert(b.box.name.equalsIgnoreCase(name), s"${b.label} has ${b.box.name}")
      assert(b.labelSize == 11 && b.w == 180 && b.h == 30 && b.active)
    // their slots: in order, skipping 2 after FL_FLAT_BOX, after the 6
    // plastic boxes and after the 2 round plastic boxes
    val skipsAfter = Set(1, 35, 37)
    val slots = buttons.indices.scanLeft(0)((s, i) => s + 1 + (if skipsAfter(i) then 2 else 0)).init
    for (b, s) <- buttons.zip(slots) do
      assert(b.x == (s % 4) * 200 + 10 && b.y == (s / 4) * 50 + 10, s"${b.label} at ${b.x},${b.y}, slot $s")
    assert(win.w == 800 && win.h == 700 && win.color == Color.rgb(51, 173, 255))
    // Fl::scheme() is NULL for "base" (src/Fl_get_system_colors.cxx:202)
    val scheme =
      if App.scheme == Scheme.Base then "none"
      else Seq("plastic" -> Scheme.Plastic, "gtk+" -> Scheme.Gtk, "gleam" -> Scheme.Gleam, "oxy" -> Scheme.Oxy)
        .find(_._2 == App.scheme).fold("?")(_._1)
    assert(win.label == s"FLTK boxtypes: scheme = '$scheme'", win.label)

    val choice = Find.all[Choice].head
    assert(choice.label == "Scheme:" && choice.choice.contains(if scheme == "none" then "base" else scheme))
    val start = App.scheme
    choice.value = 2; choice.doCallback()
    assert(App.scheme == Scheme.Gtk)
    choice.value = 0; choice.doCallback()
    assert(App.scheme == Scheme.Base)
    App.setScheme(start)
