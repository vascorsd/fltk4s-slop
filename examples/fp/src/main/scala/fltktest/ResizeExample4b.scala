// Ported from FLTK `test/resize-example4b.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4b.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample4b.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.harrow

/** FLTK test/resize-example4b.cxx, from the "How does resizing work?"
  * article: the row of resize-example4a split into two groups, each with
  * its input as resizable. The outer group's resizable is left at FLTK's
  * default, the group itself, so its two halves scale in proportion and
  * each gives its share to its input: both inputs grow.
  */
object ResizeExample4b extends harness.FpExample:
  def name    = "fltktest/resize_example4b"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample4b.scala")

  // window, complex and arrow dimensions
  val (tlx, trx, tlw, ww)            = (35, 320, 260, 620)
  val (tly, lgy, tlh, lgh, lah, wh) = (35, 100, 65, 80, 35, 200)

  final class Complex(val group: Group, val left: Group, val right: Group, val button1: Frame, val input1: Frame, val button2: Frame, val input2: Frame)

  private var resizables = Map.empty[Widget, Option[Widget]]

  def complex(x: Int, y: Int, w: Int, h: Int, t: String): Complex =
    val c = Group(x, y, w, h, t)
    c.box = BoxType.UpBox
    def box(bx: Int, bw: Int, l: String): Frame =
      val b = Frame(x + bx, y + 20, bw, 25, l)
      b.box = BoxType.UpBox
      b
    val lg = Group(x + 10, y + 10, 120, 45)
    lg.box = BoxType.UpBox
    val button1 = box(20, 40, "btn")
    val input1  = box(70, 50, "input")
    input1.color = Color.Yellow
    lg.resizable(input1)
    resizables += lg -> Some(input1)
    lg.end()

    val rg = Group(x + 130, y + 10, 120, 45)
    rg.box = BoxType.UpBox
    val button2 = box(140, 40, "btn")
    val input2  = box(190, 50, "input")
    input2.color = Color.Yellow
    rg.resizable(input2)
    resizables += rg -> Some(input2)
    rg.end()
    c.end()
    Complex(c, lg, rg, button1, input1, button2, input2)

  var window: DoubleWindow = null
  var tl, tr: Complex      = null
  var la, ra: Frame        = null
  private var layout: ResizeRule.Node = null

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    tl = complex(x + tlx, y + tly, tlw, tlh, "Original")
    tl.group.align = Align.TopLeft

    tr = complex(x + trx, y + tly, tlw, tlh, "Horizonally Resized") // sic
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

    val rg0 = Group(x + trx, y + lgy, tlw / 2, lgh)
    rg0.box = BoxType.NoBox
    rg0.color = Color.White
    rg0.end()

    val rg1 = Group(x + trx + tlw / 2, y + lgy, tlw / 2, lgh)
    rg1.box = BoxType.NoBox
    rg1.color = Color.White
    ra = harrow(tr.input2.x, rg1.y, tr.input2.w, lah, "Resized\nwidth")
    rg1.resizable(ra)
    resizables += rg1 -> Some(ra)
    rg1.end()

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
      window = DoubleWindow(ww, wh, "resize-example4b")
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
      // the outer group is its own resizable (FLTK's default): its two halves scale in proportion
      // (330..450 -> 333..495, 450..570 -> 495..656), and each half gives its
      // share to its input
      assert(rectOf(tr.left) == Rect(333, 45, 162, 45) && rectOf(tr.right) == Rect(495, 45, 161, 45),
        s"halves ${rectOf(tr.left)} ${rectOf(tr.right)}")
      assert(rectOf(tr.button1) == Rect(343, 55, 40, 25) && rectOf(tr.input1) == Rect(393, 55, 92, 25),
        s"first pair ${rectOf(tr.button1)} ${rectOf(tr.input1)}")
      assert(rectOf(tr.button2) == Rect(505, 55, 40, 25) && rectOf(tr.input2) == Rect(555, 55, 91, 25),
        s"second pair ${rectOf(tr.button2)} ${rectOf(tr.input2)}")
      // the arrow is in the right half of its own two-part group: it ends up
      // over the second input, near but not exactly its size
      assert(rectOf(ra) == Rect(555, 100, 95, 35), s"arrow ${rectOf(ra)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(tr.input2) == Rect(510, 55, 50, 25), "not back to the original layout")
    }
