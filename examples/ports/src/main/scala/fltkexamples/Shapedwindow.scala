// Ported from FLTK `examples/shapedwindow.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/shapedwindow.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.util.Using

import fltk.*

/** FLTK examples/shapedwindow.cxx: a borderless window shaped like a disc
  * with a hole, filled with a tiled pixmap, dragged with the mouse, with
  * Close, Shrink and Enlarge buttons (the shape scales with the window).
  *
  * The tile is FLTK's test/pixmaps/tile.xpm (the C++ #includes it), loaded
  * from the file. The C++ dragbox subclasses Fl_Box; here a Frame gets a
  * handle hook. Core's `image =` and `shape =` keep copies, so the images
  * are closed after use where the C++ deletes them at exit.
  */
object Shapedwindow:

  private def cb(w: Widget): Unit = w.window.foreach(_.hide())

  /** dragbox: a box that moves its window when dragged. */
  private def dragbox(x: Int, y: Int, w: Int, h: Int): Frame =
    val b = Frame(x, y, w, h)
    var (fromx, fromy, winx, winy) = (0, 0, 0, 0)
    b.handle { (b, event) =>
      event match
        case Event.Push =>
          fromx = App.eventXRoot
          fromy = App.eventYRoot
          winx = b.window.get.xRoot
          winy = b.window.get.yRoot
          true
        case Event.Drag =>
          val deltax = App.eventXRoot - fromx
          val deltay = App.eventYRoot - fromy
          b.window.get.setPos(winx + deltax, winy + deltay)
          true
        case _ => false
    }
    b

  private val factor = 1.3f

  private def shrink(wdgt: Widget, dim: Int): Unit =
    val win = wdgt.window.get
    val old = win.w
    win.setSize((old / factor).toInt, (old / factor).toInt)
    if win.w <= dim then wdgt.deactivate()

  private def enlarge(wdgt: Widget, data: Widget): Unit =
    val win = wdgt.window.get
    val old = win.w
    win.setSize((old * factor).toInt, (old * factor).toInt)
    data.activate()

  def prepareShape(w: Int): RgbImage =
    // draw a white circle with a hole in it on black background
    Using.resource(ImageSurface(w, w)) { surf =>
      surf.drawing {
        Draw.setDrawColor(Color.Black)
        Draw.rectf(-1, -1, w + 2, w + 2)
        Draw.setDrawColor(Color.White)
        Draw.pie(2, 2, w - 4, w - 4, 0, 360)
        Draw.setDrawColor(Color.Black)
        Draw.pie((0.7 * w).toInt, w / 2, w / 4, w / 4, 0, 360)
      }
      surf.image() // return white image on black background
    }

  def main(args: Array[String]): Unit =
    val dim = 200
    val win = DoubleWindow(100, 100, dim, dim, "Testing1")
    Using.resource(prepareShape(dim))(img => win.shape = Some(img))
    val box = dragbox(0, 0, win.w, win.h)
    Using.resource(XpmImage.load("assets/tile.xpm")) { pxm =>
      Using.resource(TiledImage(pxm))(t => box.image = Some(t))
    }
    var g = Group(10, 20, 80, 20)
    g.box = BoxType.NoBox
    val close = Button(10, 20, 80, 20, "Close")
    close.setCallback(cb)
    g.end()
    g.makeResizable(false)
    g = Group(60, 70, 80, 40, "Drag me")
    g.box = BoxType.NoBox
    g.align = Align.Top
    val bs = Button(60, 70, 80, 20, "Shrink")
    bs.setCallback(shrink(_, dim))
    bs.deactivate()
    val be = Button(60, 90, 80, 20, "Enlarge")
    be.setCallback(enlarge(_, bs))
    g.end()
    g.makeResizable(false)
    win.end()
    win.resizable(win)
    win.show()
    App.run()
