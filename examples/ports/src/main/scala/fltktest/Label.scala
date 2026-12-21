// Ported from FLTK `test/label.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/label.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/label.cxx: a framed box whose label you edit, with toggle
  * buttons for its alignment flags and image, sliders for its font and size,
  * and a choice of label type.
  *
  * The three margin sliders (Hor, Vert, Image) are there but do nothing:
  * `horizontal_label_margin`, `vertical_label_margin` and
  * `label_image_spacing` aren't in cfltk (docs/FINDINGS.md section 9).
  */
object Label:
  def main(args: Array[String]): Unit =
    // Like the original's, never freed: the box's image copy is FLTK's.
    val img = XpmImage.load("assets/blast.xpm")

    val window = DoubleWindow(440, 495, "")

    val input = Input(70, 435, 350, 25, "Label:")
    input.value = "The quick brown fox jumped over the lazy dog." // static_value(): cfltk has value() only
    input.when = CallbackTrigger.Changed
    input.tooltip = "label text"

    def slider(x: Int, y: Int, w: Int, label: String, lo: Int, hi: Int, v: Int) =
      val s = HorValueSlider(x, y, w, 25, label)
      s.align = Align.Left
      s.setBounds(lo, hi)
      s.setStep(1)
      s.value = v
      s
    val sizes = slider(70, 350, 350, "Size:", 1, 64, 14)
    val fonts = slider(70, 325, 350, "Font:", 0, 15, 0)

    val margin = Frame(0, 380, 70, 25, "Margins")
    margin.box = BoxType.FlatBox
    margin.align = Align.Right | Align.Inside

    // No callbacks: cfltk has no setter for what they change (see above).
    slider(70 + 50, 380, 125, "Hor:", -25, 25, 0).tooltip = "horizontal_label_margin: not in cfltk"
    slider(70 + 175 + 50, 380, 125, "Vert:", -25, 25, 0).tooltip = "vertical_label_margin: not in cfltk"
    slider(70 + 50, 405, 125, "Image:", 0, 50, 0).tooltip = "label_image_spacing: not in cfltk"

    val g = Group(70, 275, 350, 50, "")
    def toggle(x: Int, y: Int, label: String, tip: String) =
      val t = ToggleButton(x, y, 50, 25, label)
      t.tooltip = tip
      t
    val imageb           = toggle(70, 275, "image", "show image")
    val imageovertextb   = toggle(120, 275, "T o I", "FL_ALIGN_TEXT_OVER_IMAGE")
    val imagenexttotextb = toggle(170, 275, "I | T", "FL_ALIGN_IMAGE_NEXT_TO_TEXT")
    val imagebackdropb   = toggle(220, 275, "back", "FL_ALIGN_IMAGE_BACKDROP")
    val leftb            = toggle(70, 300, "left", "FL_ALIGN_LEFT")
    val rightb           = toggle(120, 300, "right", "FL_ALIGN_RIGHT")
    val topb             = toggle(170, 300, "top", "FL_ALIGN_TOP")
    val bottomb          = toggle(220, 300, "bottom", "FL_ALIGN_BOTTOM")
    val insideb          = toggle(270, 300, "inside", "FL_ALIGN_INSIDE")
    val wrapb            = toggle(320, 300, "wrap", "FL_ALIGN_WRAP")
    val clipb            = toggle(370, 300, "clip", "FL_ALIGN_CLIP")
    g.resizable(insideb)
    g.end()

    val c = Choice(70, 250, 200, 25, "")

    val text = Frame(120, 75, 200, 100, input.value)
    text.box = BoxType.EngravedBox // FL_FRAME_BOX is FL_ENGRAVED_BOX
    text.align = Align.Center

    def buttonCb(): Unit =
      var i = Align.Center
      if leftb.value then i = i | Align.Left
      if rightb.value then i = i | Align.Right
      if topb.value then i = i | Align.Top
      if bottomb.value then i = i | Align.Bottom
      if insideb.value then i = i | Align.Inside
      if clipb.value then i = i | Align.Clip
      if wrapb.value then i = i | Align.Wrap
      if imageovertextb.value then i = i | Align.TextOverImage
      if imagenexttotextb.value then i = i | Align.ImageNextToText
      if imagebackdropb.value then i = i | Align.ImageBackdrop
      text.align = i
      window.redraw()
    for t <- Seq(imageovertextb, imagenexttotextb, imagebackdropb, leftb, rightb, topb, bottomb, insideb, wrapb, clipb)
    do t.setCallback(_ => buttonCb())

    imageb.setCallback { _ =>
      text.image = if imageb.value then Some(img) else None
      window.redraw()
    }
    fonts.setCallback { _ =>
      text.labelFont = Font(fonts.value.toInt)
      window.redraw()
    }
    sizes.setCallback { _ =>
      text.labelSize = sizes.value.toInt
      window.redraw()
    }
    input.setCallback { _ =>
      text.label = input.value
      window.redraw()
    }

    def labelType(t: LabelType): Unit =
      text.labelType = t
      window.redraw()
    c.add("FL_NORMAL_LABEL")(_ => labelType(LabelType.Normal))
    c.add("FL_SYMBOL_LABEL") { _ =>
      text.labelType = LabelType.Normal // FL_SYMBOL_LABEL is FL_NORMAL_LABEL
      if !input.value.startsWith("@") then
        input.value = "@->"
        text.label = "@->"
      window.redraw()
    }
    c.add("FL_SHADOW_LABEL")(_ => labelType(LabelType.Shadow))
    c.add("FL_ENGRAVED_LABEL")(_ => labelType(LabelType.Engraved))
    c.add("FL_EMBOSSED_LABEL")(_ => labelType(LabelType.Embossed))
    c.value = 0 // c->menu(choices) shows the first item

    window.resizable(text)
    window.end()
    window.show()
    App.run()
