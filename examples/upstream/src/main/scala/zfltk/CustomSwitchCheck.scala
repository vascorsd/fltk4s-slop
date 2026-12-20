package zfltk

import fltk.*
import harness.Find

/** Checks [[CustomSwitch]] from outside, with pushes: switch 1 flips the
  * label at once and slides its knob on a timer; switch 2 recolours switch 1
  * and turns its animation off, so its knob then jumps; the custom box type
  * draws through its C callback.
  */
object CustomSwitchCheck extends harness.Example:
  def source = harness.Source.zfltk("examples/customwidget.zig")
  def run(): Unit = _root_.zfltk.CustomSwitch.main(Array.empty)

  /** A switch's frames, created in this order: track, knob, label. */
  private final case class Parts(track: Frame, knob: Frame, label: Frame):
    /** A push on the label part: its Push handler reads no event data (not
      * the mouse position or button), so the event can be sent as is.
      */
    def click(): Unit = { val _ = label.handleEvent(Event.Push) }

  private def switch(label: String): Parts =
    val frames = Find.all[Frame]
    val i      = frames.indexWhere(_.label == label)
    assert(i >= 2, s"no switch labelled '$label'")
    Parts(frames(i - 2), frames(i - 1), frames(i))

  private def sw1 = switch("Very important feature")
  private def sw2 = switch("Enable animation for the first switch")

  override def selfTest(): Unit =
    val box = Find.labelled[Frame]("Off")
    // with animation: the label flips at once, the knob slides on a timer
    sw1.click()
    assert(box.label == "On", s"label '${box.label}'")
    assert(sw1.knob.x == 10, s"knob jumped to ${sw1.knob.x}")
    // switch 2's callback recolours switch 1 and turns its animation off
    sw2.click()
    assert(sw1.knob.color == Color.Background, "switch 2 callback didn't recolour switch 1")
    sw1.click()
    assert(box.label == "Off" && sw1.knob.x == 10, s"'${box.label}', knob at ${sw1.knob.x}")
    sw1.click()
    assert(box.label == "On" && sw1.knob.x == 10 + 32, s"animated after switch 2: '${box.label}', knob at ${sw1.knob.x}")
    // the custom box type draws through our C callback
    scala.util.Using.resource(ImageSurface(68, 32)) { surf =>
      surf.draw(sw1.track)
      scala.util.Using.resource(surf.image())(img => assert(img.toRgbData.distinct.length > 2, "free box type drew nothing"))
    }

  // switch 2's knob slid back to off on its timer
  override def finalCheck(): Unit =
    assert(sw1.knob.x == 10 + 32, s"switch 1's knob at ${sw1.knob.x}, expected 42")
    assert(sw2.knob.x == 10, s"switch 2's knob stopped at ${sw2.knob.x}, expected 10")
