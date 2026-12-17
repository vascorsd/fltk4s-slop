// Ported from FLTK `test/resize-example5a.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5a.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample5a.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.harrow

/** FLTK test/resize-example5a.cxx, from the "How does resizing work?"
  * article: three boxes A, B, C in a group with no resizable of its own
  * (so it is its own), original and resized horizontally: all three scale in
  * proportion, B as well, which you may not want.
  */
object ResizeExample5a extends harness.FpExample:
  def name    = "fltktest/resize_example5a"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample5a.scala")

  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 70, 35, 175)

  final class Simplex(val simplex: Group, val group: Group, val boxA: Frame, val boxB: Frame, val boxC: Frame)

  private var resizables = Map.empty[Widget, Option[Widget]]

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 45)
    group.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val boxA = box(20, 80, "A")
    val boxB = box(110, 40, "B")
    val boxC = box(160, 80, "C")
    group.color = Color.Yellow
    group.end()
    s.resizable(group)
    resizables += s -> Some(group)
    s.end()
    Simplex(s, group, boxA, boxB, boxC)

  var window: DoubleWindow = null
  var tl, tr: Simplex      = null
  var la, ra: Frame        = null
  private var layout: ResizeRule.Node = null

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    tl = simplex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.simplex.align = Align.TopLeft

    tr = simplex(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    tr.simplex.align = Align.TopLeft

    val lg = Group(x + tlx, y + lgy, tlw, lgh)
    lg.box = BoxType.NoBox
    lg.color = Color.White
    la = harrow(tl.group.x, lg.y, tl.group.w, lah, "Initial\nwidth")
    lg.resizable(la)
    resizables += lg -> Some(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    ra = harrow(tr.group.x, rg.y, tr.group.w, lah, "Resized\nwidth")
    rg.resizable(ra)
    resizables += rg -> Some(ra)
    rg.end()

    g.resizable(tr.simplex)
    resizables += g -> Some(tr.simplex)
    g.end()
    g

  type Ui = fltk.effect.Widget[DoubleWindow]

  /** The layout is built by core code (the article's nested groups), the
    * window is a resource; there is no program logic.
    */
  def ui(gui: Gui): Resource[IO, Ui] =
    Support.window(gui) {
      resizables = Map.empty
      window = DoubleWindow(ww, wh, "resize-example5a")
      window.color = Color.White
      val rs = resizablesGroup(0, 0, ww, wh)
      window.end()
      window.resizable(rs)
      resizables += window -> Some(rs)
      window.sizeRange(ww, wh)
      layout = ResizeRule.snapshot(window, resizables)
      window
    }.evalTap { _ =>
      gui.exec {
        window.show()
        window.setSize(ww + 90, wh)
      }
    }

  def awaitDone(ui: Ui): IO[Unit] = ui.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ResizeRule.{Rect, rectOf}
    Support.resizeWindow(ui, ww + 90, wh) >>
    gui.exec {
      assert(rectOf(tr.simplex) == Rect(320, 35, 350, 65), s"TR ${rectOf(tr.simplex)}")
      assert(rectOf(tr.group) == Rect(330, 45, 330, 45), s"group ${rectOf(tr.group)}")
      // 240 -> 330 wide: every box scales by 1.375 (rounded down at each edge)
      assert(rectOf(tr.boxA) == Rect(343, 55, 110, 25), s"A ${rectOf(tr.boxA)}")
      assert(rectOf(tr.boxB) == Rect(467, 55, 55, 25), s"B ${rectOf(tr.boxB)}")
      assert(rectOf(tr.boxC) == Rect(536, 55, 110, 25), s"C ${rectOf(tr.boxC)}")
      assert(rectOf(ra) == Rect(330, 100, 330, 35), s"arrow ${rectOf(ra)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(tr.boxB) == Rect(430, 55, 40, 25), "not back to the original layout")
    }
