package learn.sevenguis

import scala.util.Using

import fltk.*
import harness.Find
import _root_.circledrawer.{Circle, Circles, CircleDrawer => Program}

/** The 7GUIs Circle Drawer. A check can't move the mouse or click (cfltk
  * can't set event data), so it calls what the canvas's event handler calls
  * (`click`, `hover`, `adjust`) and reads the canvas back from an offscreen
  * drawing. The right-click menu itself isn't checked.
  */
object CircleDrawer extends harness.Example:
  def source = harness.Source.tutorial("circledrawer", "7GUIs task 6: Circle Drawer",
    harness.Ref("7GUIs: Circle Drawer", "https://eugenkiss.github.io/7guis/tasks/"))

  private var app: Program = null
  def run(): Unit =
    app = Program()
    app.window.show()
    App.run()

  /** The colour at (x, y) of the canvas, as drawn now. */
  private def pixel(x: Int, y: Int): (Int, Int, Int) =
    val c = app.canvas
    Using.resource(ImageSurface(c.w, c.h)) { surf =>
      surf.draw(c)
      Using.resource(surf.image()) { img =>
        val d = img.toRgbData
        val i = (y * c.w + x) * img.depth
        (d(i) & 0xff, d(i + 1) & 0xff, d(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    // The model alone.
    val two = Circles().add(Circle(50, 50, 30)).add(Circle(60, 50, 30))
    assert(two.at(58, 50).contains(1) && two.at(52, 50).contains(0) && two.at(200, 200).isEmpty, "at")
    val bigger = two.resize(0, 80)
    assert(bigger.undos == two.undos && bigger.commit(bigger.all) == bigger, "resize made history")
    val committed = bigger.commit(two.all)
    assert(committed.undo.all == two.all && committed.undo.redo == committed, "commit/undo/redo")
    assert(committed.undo.add(Circle(1, 1, 30)).canRedo == false, "a change kept the redo history")
    assert(Circles().undo == Circles() && Circles().redo == Circles(), "undo with no history")

    // The window.
    val (undo, redo) = (app.undo, app.redo)
    assert(!undo.active && !redo.active, "Undo or Redo active with nothing to do")
    app.click(100, 100)
    app.click(200, 100)
    app.click(105, 100) // inside the first: no new circle
    assert(app.circles.all == Vector(Circle(100, 100, 30), Circle(200, 100, 30)), s"circles ${app.circles.all}")
    assert(undo.active && !redo.active, "after two circles")

    app.hover(198, 102)
    assert(app.selected.contains(1), s"selected ${app.selected}")
    val white = (255, 255, 255)
    assert(pixel(200, 100) != white, s"the circle under the mouse isn't filled: ${pixel(200, 100)}")
    assert(pixel(100, 100) == white, s"the other circle is filled: ${pixel(100, 100)}")
    assert(pixel(100, 85) != white, "no outline at the top of the first circle")

    // The slider changes the circle at once; closing the window makes it one step.
    val dialog = app.adjust(1)
    val slider = Find.all[HorValueSlider].head
    slider.value = 60; slider.doCallback()
    slider.value = 80; slider.doCallback()
    assert(app.circles.all(1).diameter == 80 && app.circles.undos.size == 2, "the slider made history")
    assert(pixel(200, 100 - 35) != white, "the circle didn't grow")
    dialog.doCallback() // the close button
    assert(app.circles.undos.size == 3 && !Find.all[HorValueSlider].exists(_.visible), "closing didn't commit")

    undo.doCallback()
    assert(app.circles.all(1).diameter == 30, s"undo: ${app.circles.all}")
    undo.doCallback()
    assert(app.circles.all.size == 1 && redo.active, s"undo: ${app.circles.all}")
    redo.doCallback(); redo.doCallback()
    assert(app.circles.all(1).diameter == 80 && !redo.active, s"redo: ${app.circles.all}")
    undo.doCallback()
    app.click(300, 200)
    assert(!redo.active && app.circles.all.size == 3, "a new circle didn't clear Redo")

    // Closing without moving the slider adds nothing.
    val steps = app.circles.undos.size
    app.adjust(0).doCallback()
    assert(app.circles.undos.size == steps, "an unchanged diameter became a step")
