// Ported from zfltk `examples/customwidget.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/customwidget.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/ports/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package zfltk

import scala.scalanative.unsafe.*

import fltk.*

/** zfltk examples/customwidget.zig (MIT, (c) 2021 Mohammed Alyousef): a
  * sliding switch built from boxes, one of them using a custom box type
  * registered with `Fl::set_boxtype` (raw `fltk.sys` call with a static C
  * callback). (Named CustomSwitch: `CustomWidget` is the fltk type.)
  *
  * The Zig original animates by sleeping and calling `app.check()` inside the
  * event handler; here a 16 ms timer moves the knob, so the UI isn't blocked.
  */
object CustomSwitch:
  // the custom box type: a down box inset into the free box area
  private val drawBox: CFuncPtr5[CInt, CInt, CInt, CInt, CUnsignedInt, Unit] =
    CFuncPtr5.fromScalaFunction { (x1: CInt, y1: CInt, x2: CInt, y2: CInt, col: CUnsignedInt) =>
      Draw.drawBox(BoxType.DownBox, x1 + 4, y1 + 4, x2 - 12, y2 - 8, Color(col.toInt))
    }
  private var boxTypeSet = false

  final class Switch(x: Int, y: Int, w: Int = 64, h: Int = 32, label: String = "") extends WidgetWrapper[Frame]:
    if !boxTypeSet then
      fltk.sys.fl.Fl_set_box_type_cb(BoxType.FreeBoxType.code, drawBox, 4, 4, -8, -8)
      boxTypeSet = true
    val box2 = Frame(x, y, h * 2 + 4, h)
    box2.box = BoxType.FreeBoxType
    val box1 = Frame(x, y, h, h)
    box1.box = BoxType.UpBox
    val labelBox = Frame(x + h * 2 + 4, y, w - h * 2, h, label)
    labelBox.align = Align.Left | Align.Inside
    def widget: Frame = box1

    private var on       = false
    var animated         = true
    var callback: Switch => Unit = _ => ()
    private var anim: Option[Timeout] = None

    private def moveTo(target: Int): Unit =
      anim.foreach(_.cancel())
      if !animated then { box1.setPos(target, y); box1.parent.foreach(_.redraw()) }
      else
        anim = Some(App.repeat(1.0 / 60) { t =>
          val step = math.max(1, h / 6)
          val nx   = if box1.x < target then math.min(target, box1.x + step) else math.max(target, box1.x - step)
          box1.setPos(nx, y)
          box1.parent.foreach(_.redraw())
          if nx == target then { t.cancel(); anim = None }
        })

    private def click(): Boolean =
      on = !on
      callback(this)
      moveTo(if on then x + h else x)
      true

    for b <- Seq(box1, box2, labelBox) do
      b.handle { (_, ev) => if ev == Event.Push then click() else false }

    def value: Boolean = on
    def setValue(v: Boolean): Unit =
      on = v
      box1.setPos(if on then x + h else x, y)
      box1.parent.foreach(_.redraw())

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Oxy)
    App.visibleFocus = false
    val win = Window(0, 0, 400, 284, "Custom widget example")
    val sw1 = Switch(10, 200, 380, label = "Very important feature")
    val sw2 = Switch(10, 242, 380, 32, "Enable animation for the first switch")
    val box = Frame(10, 10, 380, 180, "Off")
    box.box = BoxType.UpBox
    box.labelFont = Font.Courier
    box.labelSize = 24

    sw1.callback = s => box.label = if s.value then "On" else "Off"
    sw1.widget.color = Color.Cyan
    sw2.setValue(true)
    sw2.callback = s =>
      sw1.widget.color = if s.value then Color.Cyan else Color.Background
      sw1.animated = s.value
    win.end()
    win.show()
    App.run()
