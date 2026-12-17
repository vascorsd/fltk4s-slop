// Ported from FLTK `test/hello.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/hello.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/hello.cxx: "Hello, World!" in a raised box, in a big bold
  * italic font with a shadow label.
  */
object Hello extends harness.Example:
  def source = harness.Source.fltk("test/hello.cxx")

  private var box: Frame = null

  def run(): Unit =
    val window = Window(340, 180, "hello") // show(argc, argv) titles it after the program
    box = Frame(20, 40, 300, 100, "Hello, World!")
    box.box = BoxType.UpBox
    box.labelFont = Font.HelveticaBoldItalic // FL_BOLD + FL_ITALIC
    box.labelSize = 36
    box.labelType = LabelType.Shadow
    window.end()
    window.show()
    App.run()

  override def selfTest(): Unit =
    assert(box.label == "Hello, World!" && box.labelSize == 36)
    assert(box.labelFont == Font.HelveticaBoldItalic && box.labelType == LabelType.Shadow)
    // the label is drawn twice: the text in black and its shadow (FL_SHADOW_LABEL,
    // dark gray) offset by 2 px, so both colors appear in the middle of the box
    Using.resource(ImageSurface(box.w, box.h)) { surf =>
      surf.draw(box)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val colors = (for y <- 30 until 70; x <- 20 until 280 yield
          val i = (y * img.w + x) * 3
          (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)).toSet
        assert(colors.contains((0, 0, 0)), "no black text")
        assert(colors.exists((r, g, b) => r == g && g == b && r > 40 && r < 160), s"no gray shadow in $colors")
      }
    }
