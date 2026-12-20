package rs

import fltk.*
import harness.Find

/** Checks [[Flex]] from outside: the nested rows and columns place the
  * main row, the image, the form panel and its fixed-size inputs.
  */
object FlexCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/flex.rs")
  def run(): Unit = _root_.rs.Flex.main(Array.empty)

  // Checked after the first draw, when Flex has laid everything out.
  override def selfTest(): Unit =
    val image = Find.labelled[Frame]("Image")
    val mp    = image.parent.getOrElse(throw AssertionError("image has no parent"))
    val bp    = Find.labelled[Frame]("Welcome to Flex Login").parent.getOrElse(throw AssertionError("no form panel"))
    assert(mp.isInstanceOf[fltk.Flex] && bp.isInstanceOf[fltk.Flex] && bp.parent.contains(mp), "not nested Flexes")
    val username = Find.all[Input].head
    assert(mp.h == 200 && mp.w == 640 && mp.y == 140, s"main row ${mp.x},${mp.y},${mp.w},${mp.h}")
    assert(image.w == 200 && bp.w == 300, s"image w=${image.w}, panel w=${bp.w}")
    assert(bp.x == image.x + 200 + 5 + 10 + 5, s"panel x=${bp.x} image x=${image.x}")
    assert(username.w == 180 && username.h == 30, s"username ${username.w}x${username.h}")
