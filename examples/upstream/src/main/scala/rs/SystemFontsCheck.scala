package rs

import fltk.*
import harness.Find

/** Checks [[SystemFonts]] from outside: the system fonts were loaded, and
  * the frame shows a font's name in that font.
  */
object SystemFontsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/system_fonts.rs")
  def run(): Unit = _root_.rs.SystemFonts.main(Array.empty)

  private var frame: Frame = null

  override def selfTest(): Unit =
    frame = Find.all[Frame].head

  override def finalCheck(): Unit =
    val fonts = App.fonts
    assert(fonts.length > 16, s"only ${fonts.length} fonts: system fonts not loaded")
    assert(frame.label == s"[${fonts(frame.labelFont.code)}]", s"label '${frame.label}'")
