package regress

import scala.util.Using

import fltk.*

/** Pitfall: `widget.image = Some(img)` stores a copy (cfltk's `set_image`
  * calls `copy()`), so the widget's image must be unaffected when the
  * caller changes or closes its own, and must keep drawing afterwards.
  */
object SetImageCopies extends harness.Example:
  def source = harness.Source.regression(
    "set_image copies the image",
    harness.Ref("cfltk set_image copies the image", harness.Project.Cfltk.url("include/cfltk/cfl_macros.h#L253-L255")),
    harness.Ref("cfltk set_deimage copies too", harness.Project.Cfltk.url("include/cfltk/cfl_macros.h#L384-L387")),
    harness.Ref("go-fltk (raw FLTK) passes the caller's image", harness.Project.GoFltk.url("widget.go#L184-L189")),
  )

  private var frame: Frame = null
  private var original: PngImage = null

  def run(): Unit =
    val win = Window().withSize(300, 300).withLabel("set_image copies")
    frame = Frame(0, 0, 300, 300)
    win.end()
    original = PngImage.load(harness.Assets("img.png"))
    frame.image = Some(original)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val copy = frame.image.getOrElse(throw AssertionError("no image"))
    assert(copy.raw != original.raw, "the widget holds the caller's image, not a copy")
    val before = copy.toRgbData
    // change the caller's image: the widget's copy doesn't change
    original.colorAverage(Color.Red, 0.0f)
    assert(frame.image.get.toRgbData.sameElements(before), "changing the original changed the widget's image")
    // close it: the widget's copy still draws
    original.close()
    assert(original.isClosed && !frame.image.get.isClosed, "closing the original closed the copy")
    Using.resource(ImageSurface(300, 300)) { surf =>
      surf.draw(frame)
      Using.resource(surf.image())(img => assert(img.toRgbData.exists(_ != 0), "nothing drawn"))
    }
    // a closed image can't be set (an exception, not a dangling pointer)
    val r = scala.util.Try(frame.image = Some(original))
    assert(r.failed.toOption.exists(_.isInstanceOf[ImageClosedException]), s"setting a closed image: $r")
    // the borrowed copy can't be closed by us: the widget owns it
    val borrowed = frame.image.get
    assert(!borrowed.owned, "the widget's image claims to be owned by the caller")
