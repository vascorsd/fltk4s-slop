// Ported from FLTK `test/symbols.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/symbols.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/symbols.cxx: every built-in `@` label symbol in a grid, each
  * drawn in a box with its name below, and sliders that rotate and resize
  * all of them by rewriting the labels (`@4->` points left, `@+3->` is
  * bigger).
  */
object Symbols:
  var n          = 0
  val W          = 70
  val H          = 70
  val Rows       = 6
  val Cols       = 7

  private var window: DoubleWindow     = null
  private var orientation: ValueSlider = null
  private var size: ValueSlider        = null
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

  def main(args: Array[String]): Unit =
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
