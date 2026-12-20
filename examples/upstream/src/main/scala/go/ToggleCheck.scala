package go

import fltk.*
import harness.Find

/** Checks [[Toggle]] from outside: turning the toggle on and off moves its
  * knob (the label) right and back left; its colour is go-fltk's gray.
  */
object ToggleCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/toggle/main.go")
  def run(): Unit = _root_.go.Toggle.main(Array.empty)

  override def selfTest(): Unit =
    val btn = Find.all[ToggleButton].head
    btn.value = true
    btn.doCallback()
    assert(btn.align == (Align.Inside | Align.Right), s"align ${btn.align.code}")
    btn.value = false
    btn.doCallback()
    assert(btn.align == (Align.Inside | Align.Left))
    assert(btn.color.toRgb == (0x58, 0x58, 0x58), btn.color.toHexString)
