package regress

import scala.scalanative.meta.LinktimeInfo

import fltk.*

/** Typed wrappers for FLTK globals that the examples used to call raw:
  *
  *  - `App.setFrameTypeCb`, `Fl::set_boxtype` with a Scala function. FLTK
  *    passes the C function no data and not the box type, so each box type
  *    gets one of a fixed set of C functions; two box types must draw with
  *    their own functions, and setting one again must replace its function.
  *  - `App.clearFocus` / `App.clearBelowMouse` (`Fl::focus(NULL)`,
  *    `Fl::belowmouse(NULL)`).
  *  - `App.setSystemScheme` (`Fl::scheme(NULL)`), which reads
  *    `$FLTK_SCHEME`, which FLTK itself writes on every scheme change.
  *  - `App.setVisual` and `Screen.scalingPerScreen`.
  */
object AppGlobals extends harness.Example:
  def source = harness.Source.regression(
    "App.setFrameTypeCb, clearFocus, clearBelowMouse, setSystemScheme, setVisual, Screen.scalingPerScreen",
    harness.Ref("Fl::set_boxtype and the box table", harness.Project.Fltk.url("src/fl_boxtype.cxx")),
    harness.Ref("Fl::scheme(const char*)", harness.Project.Fltk.url("src/Fl_get_system_colors.cxx")),
  )

  private val BoxA = BoxType(BoxType.FreeBoxType.code + 1)
  private val BoxB = BoxType(BoxType.FreeBoxType.code + 2)

  private var input: Input = null
  private var a: Frame     = null
  private var b: Frame     = null

  def run(): Unit =
    val win = Window(240, 120, "app globals")
    input = Input(10, 10, 220, 25)
    a = Frame(10, 50, 100, 60)
    b = Frame(130, 50, 100, 60)
    win.end()
    win.show()
    App.run()

  /** The colour in the middle of `f`, drawn off screen. */
  private def centre(f: Frame): (Int, Int, Int) =
    scala.util.Using.resource(ImageSurface(f.w, f.h)) { surf =>
      surf.draw(f)
      scala.util.Using.resource(surf.image()) { img =>
        val d = img.toRgbData
        val i = ((f.h / 2) * f.w + f.w / 2) * img.depth
        (d(i) & 0xff, d(i + 1) & 0xff, d(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    // two custom box types, each drawing with its own function
    App.setFrameTypeCb(BoxA, 3, 4, 6, 8)((x, y, w, h, _) => Draw.rectfWithRgb(x, y, w, h, 255, 0, 0))
    App.setFrameTypeCb(BoxB, 1, 1, 2, 2)((x, y, w, h, _) => Draw.rectfWithRgb(x, y, w, h, 0, 0, 255))
    a.box = BoxA
    b.box = BoxB
    assert(centre(a) == (255, 0, 0), s"box A drew ${centre(a)}")
    assert(centre(b) == (0, 0, 255), s"box B drew ${centre(b)}")
    assert((BoxA.dx, BoxA.dy, BoxA.dw, BoxA.dh) == (3, 4, 6, 8), s"border ${(BoxA.dx, BoxA.dy, BoxA.dw, BoxA.dh)}")
    // setting A again replaces its function, and B keeps its own
    var color = Color.Black
    App.setFrameTypeCb(BoxA, 3, 4, 6, 8)((x, y, w, h, c) => { color = c; Draw.rectfWithRgb(x, y, w, h, 0, 255, 0) })
    a.color = Color.Yellow
    assert(centre(a) == (0, 255, 0), s"box A redefined drew ${centre(a)}")
    assert(color == Color.Yellow, s"box A was given colour $color")
    assert(centre(b) == (0, 0, 255), s"box B drew ${centre(b)} after A was redefined")
    // an exception in the function goes to onError, and drawing goes on
    val errors = List.newBuilder[Throwable]
    val saved  = App.onError
    App.onError = errors += _
    try
      App.setFrameTypeCb(BoxA, 3, 4, 6, 8)((_, _, _, _, _) => throw RuntimeException("box drawing failed"))
      centre(a)
    finally
      App.setFrameTypeCb(BoxA, 3, 4, 6, 8)((x, y, w, h, _) => Draw.rectfWithRgb(x, y, w, h, 0, 255, 0))
      App.errorCount -= errors.result().length // expected: they don't fail the smoke run
      App.onError = saved
    assert(errors.result().map(_.getMessage) == List("box drawing failed"), s"errors ${errors.result()}")
    val bad = scala.util.Try(App.setFrameTypeCb(BoxA, 0, 0, -8, -8)((_, _, _, _, _) => ()))
    assert(bad.failed.toOption.exists(_.isInstanceOf[IllegalArgumentException]), s"a negative border was accepted: $bad")

    // focus and the widget under the mouse can be cleared
    val _ = input.takeFocus()
    assert(App.focus.contains(input), s"focus ${App.focus}")
    App.clearFocus()
    assert(App.focus.isEmpty, s"focus after clearFocus ${App.focus}")
    App.setBelowMouse(b)
    assert(App.belowMouse.contains(b), s"below mouse ${App.belowMouse}")
    App.clearBelowMouse()
    assert(App.belowMouse.isEmpty, s"below mouse after clearBelowMouse ${App.belowMouse}")

    // Fl::scheme(NULL) reads $FLTK_SCHEME, which setScheme has just written
    val before = App.scheme
    App.setScheme(Scheme.Gleam)
    App.setSystemScheme()
    assert(App.scheme == Scheme.Gleam, s"scheme after setSystemScheme ${App.scheme}")
    App.setScheme(before)

    // FLTK's default screen driver accepts any visual (only X11 checks)
    if !LinktimeInfo.isLinux then assert(App.setVisual(Mode.Rgb), "Fl::visual(FL_RGB) refused")
    assert(!Screen.scalingPerScreen || Screen.scalingSupported, "per-screen scaling without scaling")
