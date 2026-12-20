package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find
import _root_.recipes.BarChart.weeks

/** A widget that draws itself: a bar chart drawn in a draw hook from Scala
  * data. The check renders the widget into an image and measures the bars,
  * and reads back the texts it draws, before and after "Next week".
  */
object BarChart extends harness.Example:
  def source = harness.Source.recipe("recipes/BarChart.scala", "I want a widget that draws a chart of my numbers")
  def run(): Unit = _root_.recipes.BarChart.main(Array.empty)

  override def selfTest(): Unit =
    val chart = Find.all[CustomWidget].head
    val title = Find.all[Frame].head
    val next  = Find.labelled[Button]("Next week")

    def check(week: Int): Unit =
      val data  = weeks(week)
      val texts = Find.drawnTexts(chart)
      assert(texts == data.toList.flatMap((day, n) => List(n.toString, day)), s"week ${week + 1} draws $texts")
      val heights = barHeights(chart)
      assert(heights.size == data.size, s"${heights.size} bars for ${data.size} days: $heights")
      val (most, tallest) = (data.map(_._2).max, heights.max)
      for ((_, n), h) <- data.zip(heights) do
        assert((h - n.toDouble * tallest / most).abs <= 1.5, s"week ${week + 1}: $n is $h px high, $most is $tallest px")
      assert(tallest > chart.h / 2, s"the tallest bar is $tallest px in a ${chart.h} px chart")

    check(0)
    next.doCallback()
    assert(title.label == "Visitors per day, week 2", title.label)
    check(1)
    next.doCallback() // wraps around; week 1 for the screenshot
    assert(title.label == "Visitors per day, week 1", title.label)
    check(0)

  /** The height of each bar, left to right: the chart drawn into an image,
    * then runs of columns holding bar-blue pixels.
    */
  private def barHeights(w: Widget): List[Int] =
    Using.resource(ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val (iw, ih, d) = (img.dataW, img.dataH, img.depth)
        val px          = img.toRgbData
        def blue(x: Int, y: Int) = // the bars' colour, 0x4070c0, give or take colour management
          val i = (y * iw + x) * d
          ((px(i) & 0xff) - 0x40).abs < 25 && ((px(i + 1) & 0xff) - 0x70).abs < 25 && ((px(i + 2) & 0xff) - 0xc0).abs < 25
        val columns = (0 until iw).map(x => (0 until ih).count(blue(x, _)))
        // consecutive columns with blue in them make one bar
        columns.foldLeft(List.empty[List[Int]]) { (bars, n) =>
          if n == 0 then (if bars.headOption.exists(_.nonEmpty) then Nil :: bars else bars)
          else bars match
            case cur :: rest => (n :: cur) :: rest
            case Nil         => List(List(n))
        }.filter(_.nonEmpty).reverse.map(_.max)
      }
    }
