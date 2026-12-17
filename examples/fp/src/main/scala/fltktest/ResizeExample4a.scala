// Ported from FLTK `test/resize-example4a.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4a.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample4a.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.harrow

/** FLTK test/resize-example4a.cxx, from the "How does resizing work?"
  * article: a row of "btn", "input", "btn", "input" boxes, original and
  * resized horizontally. Only the last input is resizable, so the first
  * input can't grow.
  */
object ResizeExample4a extends harness.FpExample:
  def name    = "fltktest/resize_example4a"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample4a.scala")

  // window, simplex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 70, 35, 200)

  final class Simplex(val group: Group, val button1: Frame, val input1: Frame, val button2: Frame, val input2: Frame)

  private var resizables = Map.empty[Widget, Option[Widget]]

  def simplex(x: Int, y: Int, w: Int, h: Int, t: String): Simplex =
    val s = Group(x, y, w, h, t)
    s.box = BoxType.UpBox
    val group = Group(x + 10, y + 10, 240, 45)
    group.box = BoxType.NoBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val button1 = box(20, 40, "btn")
    val input1  = box(70, 50, "input")
    val button2 = box(140, 40, "btn")
    val input2  = box(190, 50, "input")
    input2.color = Color.Yellow
    group.resizable(input2)
    resizables += group -> Some(input2)
    group.end()
    s.resizable(group)
    resizables += s -> Some(group)
    s.end()
    Simplex(s, button1, input1, button2, input2)

  var window: DoubleWindow = null
  var tl, tr: Simplex      = null
  var la, ra: Frame        = null
  private var layout: ResizeRule.Node = null

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    tl = simplex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.group.align = Align.TopLeft

    tr = simplex(x + trx, y + tly, tlw, tlh, "Horizonally Resized") // sic
    tr.group.align = Align.TopLeft

    val lg = Group(x + tlx, y + lgy, tlw, lgh)
    lg.box = BoxType.NoBox
    lg.color = Color.White
    la = harrow(tl.input2.x, lg.y, tl.input2.w, lah, "Initial\nwidth")
    lg.resizable(la)
    resizables += lg -> Some(la)
    lg.end()

    val rg = Group(x + trx, y + lgy, tlw, lgh)
    rg.box = BoxType.NoBox
    rg.color = Color.White
    ra = harrow(tr.input2.x, rg.y, tr.input2.w, lah, "Resized\nwidth")
    rg.resizable(ra)
    resizables += rg -> Some(ra)
    rg.end()

    g.resizable(tr.group)
    resizables += g -> Some(tr.group)
    g.end()
    g

  type Ui = fltk.effect.Widget[DoubleWindow]

  /** The layout is built by core code (the article's nested groups), the
    * window is a resource; there is no program logic.
    */
  def ui(gui: Gui): Resource[IO, Ui] =
    Support.window(gui) {
      resizables = Map.empty
      window = DoubleWindow(ww, wh, "resize-example4a")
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
      assert(rectOf(tr.group) == Rect(320, 35, 350, 65), s"TR ${rectOf(tr.group)}")
      // only the second input takes the extra 90 pixels
      assert(rectOf(tr.button1) == Rect(340, 55, 40, 25) && rectOf(tr.input1) == Rect(390, 55, 50, 25), s"first pair ${rectOf(tr.button1)} ${rectOf(tr.input1)}")
      assert(rectOf(tr.button2) == Rect(460, 55, 40, 25), s"button2 ${rectOf(tr.button2)}")
      assert(rectOf(tr.input2) == Rect(510, 55, 140, 25), s"input2 ${rectOf(tr.input2)}")
      assert(rectOf(ra) == Rect(510, 100, 140, 35), s"arrow ${rectOf(ra)}")
      assert(rectOf(tl.input2) == Rect(225, 55, 50, 25), s"original ${rectOf(tl.input2)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(tr.input2) == Rect(510, 55, 50, 25), "not back to the original layout")
    }
