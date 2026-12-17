// Ported from FLTK `test/resize-example3c.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example3c.cxx
//   Copyright 1998-2020 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/ResizeExample3c.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.*
import fltk.effect.{Gui, closeRequested}

import ResizeArrows.{harrow, varrow}

/** FLTK test/resize-example3c.cxx, from the "How does resizing work?"
  * article: an "Out of Memory" dialog (icon, message, button) four times,
  * at its original size and resized three ways. The message is the
  * resizable, and the button now sits in an invisible group under the
  * message whose resizable is an "R" box left of the button: the "R" box
  * stretches, the button keeps its size.
  */
object ResizeExample3c extends harness.FpExample:
  def name    = "fltktest/resize_example3c"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/ResizeExample3c.scala")

  // resize dialog and arrow dimensions
  val (tlx, trx, tgx, tlw, tgw, taw) = (35, 270, 470, 200, 120, 35)
  val (tly, bly, lgy, tlh, lgh, lah) = (35, 160, 250, 90, 90, 35)
  // window dimensions
  val (ww, wh) = (590, 340)

  final class ResizeDialog(val group: Group, val icon: Frame, val message: Frame, val r: Frame, val button: Button)

  private var resizables = Map.empty[Widget, Option[Widget]]

  def resizeDialog(x: Int, y: Int, w: Int, h: Int, t: String): ResizeDialog =
    val g = Group(x, y, w, h, t)
    g.align = Align.TopLeft
    g.box = BoxType.UpBox
    val icon = Frame(x + 10, y + 10, 30, 30, "!")
    icon.box = BoxType.DownBox
    val message = Frame(x + 50, y + 10, 140, 30, "Out of Memory")
    message.box = BoxType.DownBox
    message.color = Color.Yellow

    val group = Group(x + 50, y + 50, 140, 30)
    val b     = Frame(x + 50, y + 50, 90, 30, "R")
    b.box = BoxType.UpBox
    // b.color = Color.Yellow
    val button = Button(x + 140, y + 50, 50, 30, "Darn!")
    group.resizable(b)
    resizables += group -> Some(b)
    group.end()

    g.end()
    g.resizable(message)
    resizables += g -> Some(message)
    ResizeDialog(g, icon, message, b, button)

  var window: DoubleWindow = null
  var tl, tr, bl, br: ResizeDialog = null
  var la, ra, ta, ba: Frame        = null
  private var layout: ResizeRule.Node = null

  def resizablesGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    g.box = BoxType.UpBox
    g.color = Color.White

    tl = resizeDialog(x + tlx, y + tly, tlw, tlh, "Original Size")
    tl.group.makeResizable(false)
    resizables += tl.group -> None
    tr = resizeDialog(x + trx, y + tly, tlw, tlh, "Horizontally Resized")
    bl = resizeDialog(x + tlx, y + bly, tlw, tlh, "Vertically Resized")
    br = resizeDialog(x + trx, y + bly, tlw, tlh, "Horizontally and Vertically Resized")

    def arrowGroup(gx: Int, gy: Int, gw: Int, gh: Int)(arrow: Group => Frame): Frame =
      val ag = Group(gx, gy, gw, gh)
      ag.box = BoxType.NoBox
      ag.color = Color.White
      val a = arrow(ag)
      ag.resizable(a)
      resizables += ag -> Some(a)
      ag.end()
      a
    var lgY = 0
    la = arrowGroup(x + tlx, y + lgy, tlw, lgh) { lg => lgY = lg.y; harrow(bl.message.x, lg.y, bl.message.w, lah, "Initial\nwidth") }
    ra = arrowGroup(x + trx, y + lgy, tlw, lgh)(_ => harrow(br.message.x, lgY, bl.message.w, lah, "Resized\nwidth"))
    ta = arrowGroup(x + tgx, y + tly, tgw, tlh)(tg => varrow(tg.x, tr.message.y, taw, tr.message.h, "Initial\nheight"))
    ba = arrowGroup(x + tgx, y + bly, tgw, tlh)(bg => varrow(bg.x, br.message.y, taw, br.message.h, "Resized\nheight"))

    g.resizable(br.group)
    resizables += g -> Some(br.group)
    g.end()
    g

  type Ui = fltk.effect.Widget[DoubleWindow]

  /** The layout is built by core code (the article's nested groups), the
    * window is a resource; there is no program logic.
    */
  def ui(gui: Gui): Resource[IO, Ui] =
    Support.window(gui) {
      resizables = Map.empty
      window = DoubleWindow(ww, wh, "resize-example3c")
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
        window.setSize(ww + 50, wh + 35)
        App.visibleFocus = false // suppress focus box
      }
    }

  def awaitDone(ui: Ui): IO[Unit] = ui.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ResizeRule.{Rect, rectOf}
    Support.resizeWindow(ui, ww + 50, wh + 35) >>
    gui.exec {
      assert(rectOf(tr.group) == Rect(270, 35, 250, 90), s"TR ${rectOf(tr.group)}")
      assert(rectOf(br.group) == Rect(270, 160, 250, 125), s"BR ${rectOf(br.group)}")
      // the message takes the extra 50 pixels, and so does the group under it,
      // where the "R" box is the resizable: the button right of it moves.
      assert(rectOf(tr.icon) == Rect(280, 45, 30, 30), s"icon ${rectOf(tr.icon)}")
      assert(rectOf(tr.message) == Rect(320, 45, 190, 30), s"message ${rectOf(tr.message)}")
      assert(rectOf(tr.r) == Rect(320, 85, 140, 30), s"R ${rectOf(tr.r)}")
      assert(rectOf(tr.button) == Rect(460, 85, 50, 30), s"button ${rectOf(tr.button)}")
      assert(ra.w == br.message.w && ba.h == br.message.h, s"arrows ${rectOf(ra)} ${rectOf(ba)}")
    } >>
    Support.checkSizes(ui, layout, (ww + 300, wh + 120), (ww, wh)) >>
    gui.exec {
      assert(rectOf(br.message) == Rect(320, 170, 140, 30) && rectOf(br.button) == Rect(410, 210, 50, 30), "not back to the original layout")
    }
