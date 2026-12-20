// Ported from FLTK `test/fltk-versions.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fltk-versions.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/fltk-versions.cxx: the platform and FLTK's version numbers
  * (FL_VERSION, FL_API_VERSION, FL_ABI_VERSION) from the headers compared
  * with the library's, in a grid with OK/FAIL marks.
  */
object FltkVersions extends harness.Example:
  def source = harness.Source.fltk("test/fltk-versions.cxx")

  private val ww = 640; private val mw = 750 // initial, max. window width
  private val wh = 200; private val mh = 300 // initial, max. window height

  // The header constants: FL/Enumerations.H of the pinned FLTK 1.4.5 that
  // cfltk 1.5.24 was built from (FL_ABI_VERSION not configured: the default).
  private val FL_MAJOR_VERSION = 1
  private val FL_MINOR_VERSION = 4
  private val FL_PATCH_VERSION = 5
  val FL_VERSION: Double =
    FL_MAJOR_VERSION.toDouble + FL_MINOR_VERSION.toDouble * 0.01 + FL_PATCH_VERSION.toDouble * 0.0001
  val FL_API_VERSION: Int = FL_MAJOR_VERSION * 10000 + FL_MINOR_VERSION * 100 + FL_PATCH_VERSION
  val FL_ABI_VERSION: Int = FL_MAJOR_VERSION * 10000 + FL_MINOR_VERSION * 100

  // Function to determine the platform (system and backend).
  // Returns a string describing the system/platform and backend. (The
  // original asks the display, which must be open; this one reads the OS name.)
  private def getPlatform(): String =
    val os = System.getProperty("os.name", "").toLowerCase
    if os.contains("windows") then "Windows"
    else if os.contains("mac") then "macOS (native)"
    else if os.nonEmpty then "X11 or Wayland (backend unknown or display not opened)" // no fl_x11_display() in cfltk
    else "platform unknown, unsupported, or display not opened"

  // set box attributes and optionally set a background color (debug mode)
  private def setAttributes(w: Widget, col: Color): Unit =
    w.labelFont = Font.Courier
    w.labelSize = 16
    w.align = Align.Center | Align.Inside
    // (0) // 1 = debug: set a background color for a box (widget)
    //   w.box = BoxType.FlatBox; w.color = col

  private val version = new Array[String](9)
  private val box     = new Array[Frame](9)
  private var title: Frame = null
  private var grid: Grid   = null

  def run(): Unit =
    var versions = 0
    App.init() // fl_open_display(): App.init opens the display (the first widget would too)
    val platform = getPlatform()
    println(s"System/platform   = $platform")

    // Version comparison results (Unicode check marks in comments are experimental)
    val YES = "OK"   // "🗹"; // "✓";
    val NO  = "FAIL" // "🗷"; // "❌";

    def add(s: String): Unit = { version(versions) = s; versions += 1 }
    add(f"FL_VERSION        = $FL_VERSION%6.4f")
    add(f"Fl::version()     = ${App.version}%6.4f")
    add(if FL_VERSION == App.version then YES else NO)
    add(f"FL_API_VERSION    = $FL_API_VERSION%6d")
    add(f"Fl::api_version() = ${App.apiVersion}%6d")
    add(if FL_API_VERSION == App.apiVersion then YES else NO)
    add(f"FL_ABI_VERSION    = $FL_ABI_VERSION%6d")
    add(f"Fl::abi_version() = ${App.abiVersion}%6d")
    add(if FL_ABI_VERSION == App.abiVersion then YES else NO)

    for i <- 0 until versions do
      if i % 3 == 1 then print(s"${version(i)}  ") // 2nd line followed by check mark or text
      else println(version(i))                      // 1st and 3rd line
    Console.out.flush()

    if FL_ABI_VERSION != App.abiVersion then
      println(s"*** FLTK ABI version mismatch: headers = $FL_ABI_VERSION, lib = ${App.abiVersion} ***")
      Console.out.flush()
      Dialog.message(s"*** FLTK ABI version mismatch: headers = $FL_ABI_VERSION, lib = ${App.abiVersion} ***")

    val window = Window(ww, wh, "fltk-versions")
    grid = Grid(0, 0, ww, wh)
    grid.setLayout(4, 3, 20, 5)

    title = Frame(0, 0, 0, 0, platform)
    setAttributes(title, Color.Yellow)
    title.labelFont = Font.HelveticaBold
    grid.setWidget(title, 0 until 1, 0 until 3)
    grid.setRowHeight(0, 40)
    title.labelSize = 20

    for i <- 0 until 3 do
      box(3 * i)     = Frame(0, 0, 270, 0, version(3 * i))
      box(3 * i + 1) = Frame(0, 0, 270, 0, version(3 * i + 1))
      box(3 * i + 2) = Frame(0, 0, 40, 0, version(3 * i + 2))
      grid.setWidget(box(3 * i), i + 1, 0)
      grid.setWidget(box(3 * i + 1), i + 1, 1)
      grid.setWidget(box(3 * i + 2), i + 1, 2)
      grid.setRowHeight(i + 1, 30)

    for i <- 0 until 9 do setAttributes(box(i), Color.Green)

    window.end()
    window.resizable(grid)
    window.sizeRange(ww, wh, mw, mh)
    window.show()
    App.run()

  override def selfTest(): Unit =
    assert(title.label == getPlatform() && title.labelSize == 20)
    assert(Seq(2, 5, 8).map(i => box(i).label) == Seq("OK", "OK", "OK"),
      s"version checks: ${box.map(_.label).mkString(" | ")}")
    assert(box(0).label == "FL_VERSION        = 1.0405" && box(3).label == "FL_API_VERSION    =  10405",
      s"'${box(0).label}', '${box(3).label}'")
    // the title spans the three columns, inside the 20 px margins
    grid.layout()
    // (rows are at least 40 and 30 high; the window's extra height is shared among them)
    assert(title.x == 20 && title.w == grid.w - 40 && title.h >= 40, s"title ${title.x},${title.w}x${title.h}")
    assert(box(0).x == 20 && box(1).x > box(0).x && box(2).x > box(1).x && box(0).h >= 30)
    assert(box(2).x + box(2).w == title.x + title.w, "the OK column ends at the title's right edge")
