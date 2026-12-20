package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Symbols]] from outside: 38 symbol boxes with their legends,
  * and the sliders rewrite every label to turn and resize the symbols, as
  * the arrow's drawn pixels show.
  */
object SymbolsCheck extends harness.Example:
  def source = harness.Source.fltk("test/symbols.cxx")
  def run(): Unit = _root_.fltktest.Symbols.main(Array.empty)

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
    // each symbol is a legend (no box, its name as text) then a box drawing it
    val frames      = Find.all[Frame]
    val boxes       = frames.filter(_.box == BoxType.UpBox)
    val legends     = frames.filter(_.box == BoxType.NoBox)
    val orientation = Find.labelled[ValueSlider]("Orientation")
    val size        = Find.labelled[ValueSlider]("Size")
    assert(boxes.size == 38 && legends.size == 38 && frames.size == 76, s"${boxes.size} boxes, ${legends.size} legends")
    assert(boxes.map(_.label) == legends.map(_.label.drop(1)), "legends don't name their boxes' symbols")
    val (arrow, legend) = (boxes.head, legends.head)
    assert(arrow.label == "@->" && legend.label == "@@->", s"labels '${arrow.label}' '${legend.label}'")

    val img0 = pixels(arrow)
    assert(pointsRight(img0), "@-> doesn't point right")

    // orientation 4 turns every symbol by 180 degrees
    orientation.value = 4; orientation.doCallback()
    assert(arrow.label == "@4->" && legend.label == "@@4->", s"labels '${arrow.label}' '${legend.label}'")
    assert(boxes.forall(_.label.startsWith("@4")), s"not all turned: ${boxes.map(_.label).filterNot(_.startsWith("@4"))}")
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
