// Ported from FLTK `test/symbols.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/symbols.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/symbols.cxx: every built-in `@` label symbol in a grid, each
  * drawn in a box with its name below, and sliders that rotate and resize
  * all of them by rewriting the labels (`@4->` points left, `@+3->` is
  * bigger).
  */
object Symbols extends harness.Example:
  def source = harness.Source.fltk("test/symbols.cxx")

  var n          = 0
  val W          = 70
  val H          = 70
  val Rows       = 6
  val Cols       = 7

  var window: DoubleWindow     = null
  var orientation: ValueSlider = null
  var size: ValueSlider        = null
  /** user_data: the symbol name of each box and legend. */
  private var userData = Map.empty[Widget, String]

  def sliderCb(): Unit =
    val v   = orientation.value.toInt
    val sze = size.value.toInt
    for i <- window.childCount - 1 to 0 by -1 do // all window children
      val wc = window.child(i).get
      userData.get(wc).filter(_.startsWith("@")).foreach { name => // all children with '@'
        val l    = name.drop(1)
        val mods =
          if v != 0 && sze != 0 then f"$sze%+d$v%d"
          else if v != 0 then s"$v"
          else if sze != 0 then f"$sze%+d"
          else ""
        // ascii legend? (the name, with "@@" for a literal "@")
        wc.label = if wc.box == BoxType.NoBox then s"@@$mods$l" else s"@$mods$l"
      }
    window.redraw()

  def bt(name: String): Unit =
    var x = n % Cols
    var y = n / Cols
    n += 1
    x = x * W + 10
    y = y * H + 10
    val a = Frame(x, y, W - 20, H - 20)
    a.box = BoxType.NoBox
    a.label = s"@$name"
    a.align = Align.Bottom
    a.labelSize = 11
    userData += a -> name
    val b = Frame(x, y, W - 20, H - 20)
    b.box = BoxType.UpBox
    b.label = name
    b.labelColor = Color.Dark3
    userData += b -> name

  def run(): Unit =
    window = DoubleWindow(Cols * W, Rows * H + 60, "")
    for s <- Seq("@->", "@>", "@>>", "@>|", "@>[]", "@|>", "@<-", "@<", "@<<", "@|<", "@[]<", "@<|",
                 "@<->", "@-->", "@+", "@->|", "@||", "@arrow", "@returnarrow", "@square", "@circle",
                 "@line", "@menu", "@UpArrow", "@DnArrow", "@search", "@FLTK", "@filenew", "@fileopen",
                 "@filesave", "@filesaveas", "@fileprint", "@refresh", "@reload", "@undo", "@redo",
                 "@import", "@export") do bt(s)

    orientation = ValueSlider((window.w * .05 + .5).toInt, window.h - 40, (window.w * .42 + .5).toInt, 16, "Orientation")
    orientation.typeCode = SliderType.Horizontal.code
    orientation.setRange(0.0, 9.0)
    orientation.value = 0.0
    orientation.setStep(1)
    orientation.setCallback(_ => sliderCb())

    size = ValueSlider((window.w * .53 + .5).toInt, window.h - 40, (window.w * .42 + .5).toInt, 16, "Size")
    size.typeCode = SliderType.Horizontal.code
    size.setRange(-3.0, 9.0)
    size.value = 0.0
    size.setStep(1)
    size.setCallback(_ => sliderCb())

    window.makeResizable(true)
    window.end()
    window.show()
    App.run()

  /** The inside of `w` (without the box's bevel), drawn offscreen, as rows of RGB. */
  private def pixels(w: Widget): IndexedSeq[IndexedSeq[Int]] =
    Using.resource(ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        for y <- 4 until img.h - 4 yield
          for x <- 4 until img.w - 4 yield
            val i = (y * img.w + x) * 3
            ((px(i) & 0xff) << 16) | ((px(i + 1) & 0xff) << 8) | (px(i + 2) & 0xff)
      }
    }
  /** Which way an arrow drawn in `img` points: its tip is the end whose
    * outermost column of ink is shorter than the other end's (the shaft).
    */
  private def pointsRight(img: IndexedSeq[IndexedSeq[Int]]): Boolean =
    val bg   = img(0)(0)
    def ink(p: Int) = Seq(16, 8, 0).map(s => math.abs(((p >> s) & 0xff) - ((bg >> s) & 0xff))).sum > 120
    val cols = img.head.indices.filter(x => img.exists(row => ink(row(x))))
    def height(x: Int) = img.count(row => ink(row(x)))
    assert(cols.nonEmpty, "nothing drawn")
    height(cols.head) > height(cols.last)

  override def selfTest(): Unit =
    val boxes   = window.children.filter(c => userData.contains(c) && c.box == BoxType.UpBox)
    val legends = window.children.filter(c => userData.contains(c) && c.box == BoxType.NoBox)
    assert(boxes.size == 38 && legends.size == 38, s"${boxes.size} boxes, ${legends.size} legends")
    val arrow  = boxes.find(b => userData(b) == "@->").get
    val legend = legends.find(b => userData(b) == "@->").get
    assert(arrow.label == "@->" && legend.label == "@@->", s"labels '${arrow.label}' '${legend.label}'")

    val img0 = pixels(arrow)
    assert(pointsRight(img0), "@-> doesn't point right")

    // orientation 4 turns every symbol by 180 degrees
    orientation.value = 4; orientation.doCallback()
    assert(arrow.label == "@4->" && legend.label == "@@4->", s"labels '${arrow.label}' '${legend.label}'")
    val img4 = pixels(arrow)
    assert(!pointsRight(img4), "@4-> doesn't point left")

    // size +2 together with the orientation, and back to plain
    size.value = 2; size.doCallback()
    assert(arrow.label == "@+24->" && legend.label == "@@+24->", s"labels '${arrow.label}' '${legend.label}'")
    def ink(img: IndexedSeq[IndexedSeq[Int]]) = img.flatten.count(_ != img(0)(0))
    assert(ink(pixels(arrow)) > ink(img4), s"bigger symbol not bigger: ${ink(pixels(arrow))} vs ${ink(img4)}")
    orientation.value = 0; orientation.doCallback()
    assert(arrow.label == "@+2->", arrow.label)
    size.value = 0; size.doCallback()
    assert(arrow.label == "@->" && legend.label == "@@->", s"labels '${arrow.label}' '${legend.label}'")
