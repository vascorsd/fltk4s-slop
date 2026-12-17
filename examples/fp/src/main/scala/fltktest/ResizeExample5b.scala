// Ported from FLTK `test/resize-example5b.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5b.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample5b.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.harrow

/** FLTK test/resize-example5b.cxx, from the "How does resizing work?"
  * article: A and B in one group, C in another, each group with its own
  * resizable (A and C), plus a small resizable box under the border between
  * the groups: resized horizontally, the two groups share the extra width
  * and A and C grow by the same amount while B keeps its size.
  */
object ResizeExample5b extends harness.FpExample:
  def name    = "fltktest/resize_example5b"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample5b.scala")

  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 125, 90, 70, 35, 200)

  final class Simplex(val simplex: Group, val group: Group, val groupL: Group, val groupR: Group,
      val boxA: Frame, val boxB: Frame, val boxC: Frame, val boxI: Frame)

  private var resizables = Map.empty[Widget, Option[Widget]]

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 70)
    group.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b

    val groupL = Group(x + 10, y + 15, 145, 35, "AB group")
    groupL.align = Align.BottomLeft
    groupL.box = BoxType.UpBox
    groupL.color = Color.Red
    groupL.labelColor = Color.Red
    val boxA = box(20, 80, "A")
    boxA.color = Color.Yellow
    val boxB = box(110, 40, "B")
    groupL.resizable(boxA)
    resizables += groupL -> Some(boxA)
    groupL.end()

    val groupR = Group(x + 155, y + 15, 95, 35, "C group")
    groupR.align = Align.BottomRight
    groupR.box = BoxType.UpBox
    groupR.color = Color.Blue
    groupR.labelColor = Color.Blue
    val boxC = box(160, 80, "C")
    boxC.color = Color.Yellow
    groupR.resizable(boxC)
    resizables += groupR -> Some(boxC)
    groupR.end()

    val d    = 20
    val boxI = Frame(x + 155 - d, y + 55, 2 * d, 10)
    boxI.box = BoxType.UpBox
    boxI.color = Color.Yellow

    group.resizable(boxI)
    resizables += group -> Some(boxI)
    group.end()

    s.resizable(group)
    resizables += s -> Some(group)
    s.end()
    Simplex(s, group, groupL, groupR, boxA, boxB, boxC, boxI)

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
    la = harrow(tl.boxI.x, lg.y, tl.boxI.w, lah, "Initial\nwidth")
    lg.resizable(la)
    resizables += lg -> Some(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    ra = harrow(tr.boxI.x, rg.y, tr.boxI.w, lah, "Resized\nwidth")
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
      window = DoubleWindow(ww, wh, "resize-example5b")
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
      assert(rectOf(tr.simplex) == Rect(320, 35, 350, 90), s"TR ${rectOf(tr.simplex)}")
      // the group's resizable is the small box I straddling the AB/C border
      // (455..495): the border moves by half the extra width (475 -> 520), so
      // each side gets 45 pixels, and each side gives them to its resizable
      // (A and C). B keeps its size.
      assert(rectOf(tr.groupL) == Rect(330, 50, 190, 35) && rectOf(tr.groupR) == Rect(520, 50, 140, 35),
        s"groups ${rectOf(tr.groupL)} ${rectOf(tr.groupR)}")
      assert(rectOf(tr.boxA) == Rect(340, 55, 125, 25), s"A ${rectOf(tr.boxA)}")
      assert(rectOf(tr.boxB) == Rect(475, 55, 40, 25), s"B ${rectOf(tr.boxB)}")
      assert(rectOf(tr.boxC) == Rect(525, 55, 125, 25), s"C ${rectOf(tr.boxC)}")
      assert(tr.boxI.x == 455 && tr.boxI.w == 130 && rectOf(ra) == Rect(455, 125, 130, 35), s"I ${rectOf(tr.boxI)}, arrow ${rectOf(ra)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(tr.boxB) == Rect(430, 55, 40, 25) && rectOf(tr.boxI).w == 40, "not back to the original layout")
    }
