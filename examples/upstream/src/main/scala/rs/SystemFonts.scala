package rs

import fltk.*

/** fltk-rs examples/system_fonts.rs: loads all system fonts and shows each
  * name in its own face, one every half second, from a `waitEvent` loop.
  */
object SystemFonts extends harness.Example:
  def source = "fltk-rs/fltk/examples/system_fonts.rs"

  private var frame: Frame          = null
  private var fonts: IndexedSeq[String] = IndexedSeq.empty
  private var shown                 = 0

  def run(): Unit =
    App.init()
    App.loadSystemFonts()
    fonts = App.fonts
    val wind = Window().withSize(400, 300)
    frame = Frame().sizeOf(wind)
    frame.labelSize = 30
    wind.color = Color.White
    wind.end()
    wind.show()
    println(s"The system has ${fonts.length} fonts!\nStarting slideshow!")
    var i = 0
    while App.waitEvent() do
      if i == fonts.length then i = 0
      frame.label = s"[${fonts(i)}]"
      frame.labelFont = Font.byIndex(i)
      shown += 1
      App.sleep(0.5)
      i += 1

  override def finalCheck(): Unit =
    assert(fonts.length > 16, s"only ${fonts.length} fonts: system fonts not loaded")
    assert(shown >= 1 && frame.label == s"[${fonts(frame.labelFont.code)}]", s"label '${frame.label}'")
