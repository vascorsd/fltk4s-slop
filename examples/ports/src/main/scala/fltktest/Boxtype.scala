// Ported from FLTK `test/boxtype.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/boxtype.cxx
//   Copyright 1998-2015 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/boxtype.cxx: one button per box type (the image in FLTK's
  * manual), on a light blue window, and a choice of scheme; the title
  * names the scheme. `Fl::args` isn't ported (examples don't read argv),
  * so no `-s scheme` option; `Fl_Scheme_Choice` is rebuilt from a Choice
  * ([[FlSchemeChoice]]).
  */
object Boxtype:
  var n = 0
  final val W = 200
  final val H = 50
  final val Rows = 14

  // class BoxGroup - minimal class to enable visible box size debugging
  //
  // Set the following static variables to false (default) to disable
  // or true to enable the given feature.
  //
  // If you enable the 'outline' variable, then a red frame should be drawn
  // around each box, and it should ideally be fully visible.
  //
  // The white background is optional (otherwise you see the window background).
  //
  // Set BOTH variables = false to show the default image for the FLTK manual.
  //
  // Note: As of FLTK 1.3.3 (probably since FLTK 1.0/1.1) there are some
  // shadows 'leaking' outside their widget bounding boxes (x,y,w,h).
  // Is this intentional?

  final val outline  = false // draw 1-px red frame around all boxes
  final val boxBg    = false // draw white background inside all boxes
  final val inactive = false // deactivate boxes and use green background

  def boxGroup(x: Int, y: Int, w: Int, h: Int): Group =
    val g = Group(x, y, w, h)
    g.draw({ g =>
      Draw.drawBox(g.box, g.x, g.y, g.w, g.h, g.color) // draw_box()
      if outline || boxBg then // outline or box_bg or both
        for o <- g.children do
          if outline then
            Draw.setDrawColor(Color.Red)
            Draw.rect(o.x - 1, o.y - 1, o.w + 2, o.h + 2)
          if boxBg then
            Draw.setDrawColor(Color.White)
            Draw.rectf(o.x, o.y, o.w, o.h)
          Draw.setDrawColor(Color.Black)
      g.drawChildren()
    }, superDraw = false)
    g

  var window: DoubleWindow = null

  def bt(name: String, tpe: BoxType, square: Boolean = false): Unit =
    var x = n % 4
    var y = n / 4
    n += 1
    x = x * W + 10
    y = y * H + 10
    val b = fltk.Button(x, y, if square then H - 20 else W - 20, H - 20, name)
    b.box = tpe
    b.labelSize = 11
    if inactive then
      b.color = Color.Green
      b.deactivate()
    if square then b.align = Align.Right

  def main(args: Array[String]): Unit =
    window = DoubleWindow(4 * W, Rows * H, "")
    window.box = BoxType.FlatBox
    // this code uses the nice bright blue background to show box vs. frame types
    App.getSystemColors()
    window.color = Color.rgb(51, 173, 255) // light blue (#33adff)

    // TEST: set box shadow width and max. border radius (should be commented out)
    // Fl::box_border_radius_max(5); // default: 15 (see documentation)
    // Fl::box_shadow_width(6);      // default:  3 (see documentation)

    // set window title to show active scheme
    App.setSystemScheme() // Fl::scheme(Fl::scheme()): init scheme
    // Fl::scheme() is NULL for "none" and its alias "base" (src/Fl_get_system_colors.cxx:202)
    val scheme =
      if App.scheme == Scheme.Base then "none"
      else FlSchemeChoice.schemes.find(_._2 == App.scheme).fold("none")(_._1)
    window.label = s"FLTK boxtypes: scheme = '$scheme'"

    // create special container group for box size debugging
    val bg = boxGroup(0, 0, window.w, window.h)
    bg.box = BoxType.NoBox

    // create demo boxes
    bt("FL_NO_BOX", BoxType.NoBox)
    bt("FL_FLAT_BOX", BoxType.FlatBox)
    n += 2 // go to start of next row to line up boxes & frames
    bt("FL_UP_BOX", BoxType.UpBox)
    bt("FL_DOWN_BOX", BoxType.DownBox)
    bt("FL_UP_FRAME", BoxType.UpFrame)
    bt("FL_DOWN_FRAME", BoxType.DownFrame)
    bt("FL_THIN_UP_BOX", BoxType.ThinUpBox)
    bt("FL_THIN_DOWN_BOX", BoxType.ThinDownBox)
    bt("FL_THIN_UP_FRAME", BoxType.ThinUpFrame)
    bt("FL_THIN_DOWN_FRAME", BoxType.ThinDownFrame)
    bt("FL_ENGRAVED_BOX", BoxType.EngravedBox)
    bt("FL_EMBOSSED_BOX", BoxType.EmbossedBox)
    bt("FL_ENGRAVED_FRAME", BoxType.EngravedFrame)
    bt("FL_EMBOSSED_FRAME", BoxType.EmbossedFrame)
    bt("FL_BORDER_BOX", BoxType.BorderBox)
    bt("FL_SHADOW_BOX", BoxType.ShadowBox)
    bt("FL_BORDER_FRAME", BoxType.BorderFrame)
    bt("FL_SHADOW_FRAME", BoxType.ShadowFrame)
    bt("FL_ROUNDED_BOX", BoxType.RoundedBox)
    bt("FL_RSHADOW_BOX", BoxType.RShadowBox)
    bt("FL_ROUNDED_FRAME", BoxType.RoundedFrame)
    bt("FL_RFLAT_BOX", BoxType.RFlatBox)
    bt("FL_OVAL_BOX", BoxType.OvalBox)
    bt("FL_OSHADOW_BOX", BoxType.OShadowBox)
    bt("FL_OVAL_FRAME", BoxType.OvalFrame)
    bt("FL_OFLAT_BOX", BoxType.OFlatBox)
    bt("FL_ROUND_UP_BOX", BoxType.RoundUpBox)
    bt("FL_ROUND_DOWN_BOX", BoxType.RoundDownBox)
    bt("FL_DIAMOND_UP_BOX", BoxType.DiamondUpBox)
    bt("FL_DIAMOND_DOWN_BOX", BoxType.DiamondDownBox)

    bt("FL_PLASTIC_UP_BOX", BoxType.PlasticUpBox)
    bt("FL_PLASTIC_DOWN_BOX", BoxType.PlasticDownBox)
    bt("FL_PLASTIC_UP_FRAME", BoxType.PlasticUpFrame)
    bt("FL_PLASTIC_DOWN_FRAME", BoxType.PlasticDownFrame)
    bt("FL_PLASTIC_THIN_UP_BOX", BoxType.PlasticThinUpBox)
    bt("FL_PLASTIC_THIN_DOWN_BOX", BoxType.PlasticThinDownBox)
    n += 2
    bt("FL_PLASTIC_ROUND_UP_BOX", BoxType.PlasticRoundUpBox)
    bt("FL_PLASTIC_ROUND_DOWN_BOX", BoxType.PlasticRoundDownBox)
    n += 2

    bt("FL_GTK_UP_BOX", BoxType.GtkUpBox)
    bt("FL_GTK_DOWN_BOX", BoxType.GtkDownBox)
    bt("FL_GTK_UP_FRAME", BoxType.GtkUpFrame)
    bt("FL_GTK_DOWN_FRAME", BoxType.GtkDownFrame)
    bt("FL_GTK_THIN_UP_BOX", BoxType.GtkThinUpBox)
    bt("FL_GTK_THIN_DOWN_BOX", BoxType.GtkThinDownBox)
    bt("FL_GTK_THIN_UP_FRAME", BoxType.GtkThinUpFrame)
    bt("FL_GTK_THIN_DOWN_FRAME", BoxType.GtkThinDownFrame)
    bt("FL_GTK_ROUND_UP_BOX", BoxType.GtkRoundUpBox)
    bt("FL_GTK_ROUND_DOWN_BOX", BoxType.GtkRoundDownBox)
    bg.end()
    window.resizable(window)
    FlSchemeChoice(610, 10, 150, 30, "Scheme:")
    window.end()
    window.show()
    App.run()
