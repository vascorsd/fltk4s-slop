// Ported from FLTK `test/fltk-versions.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fltk-versions.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/FltkVersions.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.App
import harness.Check

/** FLTK test/fltk-versions.cxx: the platform and FLTK's version numbers
  * (FL_VERSION, FL_API_VERSION, FL_ABI_VERSION) from the headers compared
  * with the library's, in a grid with OK/FAIL marks. The version lines are
  * a pure function of the numbers; the window shows them.
  */
object FltkVersions extends harness.FpExample:
  def name    = "fltktest/fltk_versions"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/FltkVersions.scala")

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

  // Version comparison results (Unicode check marks in comments are experimental)
  val YES = "OK"   // "🗹"; // "✓";
  val NO  = "FAIL" // "🗷"; // "❌";

  /** The nine lines: header value, library value, check mark, three times. */
  def versions(version: Double, api: Int, abi: Int): Seq[String] = Seq(
    f"FL_VERSION        = $FL_VERSION%6.4f",
    f"Fl::version()     = $version%6.4f",
    if FL_VERSION == version then YES else NO,
    f"FL_API_VERSION    = $FL_API_VERSION%6d",
    f"Fl::api_version() = $api%6d",
    if FL_API_VERSION == api then YES else NO,
    f"FL_ABI_VERSION    = $FL_ABI_VERSION%6d",
    f"Fl::abi_version() = $abi%6d",
    if FL_ABI_VERSION == abi then YES else NO
  )

  // set box attributes and optionally set a background color (debug mode)
  private def setAttributes(w: fltk.Widget, col: Color): Unit =
    w.labelFont = Font.Courier
    w.labelSize = 16
    w.align = Align.Center | Align.Inside
    // (0) // 1 = debug: set a background color for a box (widget)
    //   w.box = BoxType.FlatBox; w.color = col

  final case class Ui(window: Window, grid: Widget[fltk.Grid], title: Frame, box: Seq[Frame], platform: String)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // fl_open_display(): the Gui's App.init has opened it
      info <- Resource.eval(gui.exec((getPlatform(), App.version, App.apiVersion, App.abiVersion)))
      (platform, v, api, abi) = info
      _    <- Resource.eval(IO.println(s"System/platform   = $platform"))
      version = versions(v, api, abi)
      _    <- Resource.eval(IO {
                for i <- version.indices do
                  if i % 3 == 1 then print(s"${version(i)}  ") // 2nd line followed by check mark or text
                  else println(version(i))                      // 1st and 3rd line
                Console.out.flush()
              })
      _    <- Resource.eval(
                if FL_ABI_VERSION == abi then IO.unit
                else
                  val msg = s"*** FLTK ABI version mismatch: headers = $FL_ABI_VERSION, lib = $abi ***"
                  IO.println(msg) >> gui.message(msg)
              )
      window <- gui.window(ww, wh, "fltk-versions")
      grid   <- window.child { val g = fltk.Grid(0, 0, ww, wh); g.setLayout(4, 3, 20, 5); g }
      title  <- grid.child { val t = fltk.Frame(0, 0, 0, 0, platform); setAttributes(t, Color.Yellow); t.labelFont = Font.HelveticaBold; t }
      _      <- Resource.eval(grid.exec { g =>
                  g.setWidget(title.core, 0 until 1, 0 until 3)
                  g.setRowHeight(0, 40)
                  title.core.labelSize = 20
                })
      box    <- (0 until 3).toList.flatTraverse { i =>
                  for
                    a <- grid.child(fltk.Frame(0, 0, 270, 0, version(3 * i)))
                    b <- grid.child(fltk.Frame(0, 0, 270, 0, version(3 * i + 1)))
                    c <- grid.child(fltk.Frame(0, 0, 40, 0, version(3 * i + 2)))
                    _ <- Resource.eval(grid.exec { g =>
                           g.setWidget(a.core, i + 1, 0)
                           g.setWidget(b.core, i + 1, 1)
                           g.setWidget(c.core, i + 1, 2)
                           g.setRowHeight(i + 1, 30)
                         })
                  yield List(a, b, c)
                }
      _      <- Resource.eval(gui.exec(box.foreach(b => setAttributes(b.core, Color.Green))))
      _      <- Resource.eval(window.exec { w => w.resizable(grid.core); w.sizeRange(ww, wh, mw, mh) } >> window.show)
    yield Ui(window, grid, title, box, platform)

  def awaitDone(ui: Ui): IO[Unit] = ui.window.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      t <- title.exec(t => (t.label, t.labelSize))
      _ <- Check(t == (getPlatform(), 20), t.toString)
      labels <- gui.exec(box.map(_.core.label))
      _ <- Check(Seq(2, 5, 8).map(labels) == Seq("OK", "OK", "OK"), s"version checks: ${labels.mkString(" | ")}")
      _ <- Check(labels(0) == "FL_VERSION        = 1.0405" && labels(3) == "FL_API_VERSION    =  10405", s"'${labels(0)}', '${labels(3)}'")
      // the title spans the three columns, inside the 20 px margins
      // (rows are at least 40 and 30 high; the window's extra height is shared among them)
      bad <- gui.exec {
               grid.core.layout()
               val (ti, g, b) = (title.core, grid.core, box.map(_.core))
               List(
                 Option.when(!(ti.x == 20 && ti.w == g.w - 40 && ti.h >= 40))(s"title ${ti.x},${ti.w}x${ti.h}"),
                 Option.when(!(b(0).x == 20 && b(1).x > b(0).x && b(2).x > b(1).x && b(0).h >= 30))("columns"),
                 Option.when(b(2).x + b(2).w != ti.x + ti.w)("the OK column ends at the title's right edge")
               ).flatten
             }
      _ <- Check(bad.isEmpty, bad.mkString("; "))
    yield ()
