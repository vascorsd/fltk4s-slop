package regress

import fltk.*

/** Pitfall: `Fl_Anim_GIF_Image` and its canvas widget point at each other
  * with raw pointers (the canvas shows the image, the image's timer redraws
  * the canvas). Closing the image must take it off the canvas; deleting the
  * canvas must stop the image.
  */
object AnimGifCanvas extends harness.Example:
  def source = harness.Source.regression(
    "animated GIF canvas lifecycle",
    harness.Ref("FLTK Fl_Anim_GIF_Image: decouple the canvas before deleting it", harness.Project.Fltk.url("src/Fl_Anim_GIF_Image.cxx#L519-L520")),
    harness.Ref("FLTK Fl_Anim_GIF_Image::canvas() keeps a raw widget pointer", harness.Project.Fltk.url("src/Fl_Anim_GIF_Image.cxx#L639-L646")),
    harness.Ref("our AnimGifImage keeps both pointers valid", "modules/fltk-core/src/main/scala/fltk/ImageTypes.scala"),
  )

  private var win: Window = null
  private var canvas: Frame = null
  private var gif: AnimGifImage = null

  def run(): Unit =
    win = Window().withSize(200, 200).withLabel("animated GIF")
    canvas = Frame(10, 10, 100, 100)
    win.end()
    gif = AnimGifImage.load(harness.Assets("fluid.animated.gif"), Some(canvas))
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(gif.isAnimated && gif.playing, s"animated ${gif.isAnimated}, playing ${gif.playing}")
    assert(canvas.image.exists(_.raw == gif.raw), "the canvas doesn't show the animation")
    assert(canvas.w == 96 && canvas.h == 96, s"canvas not resized to the animation: ${canvas.w}x${canvas.h}")
    assert(gif.delay(0) > 0, s"delay ${gif.delay(0)}")

    // closing the image takes it off the canvas
    gif.close()
    assert(canvas.image.isEmpty, "the canvas still shows a closed animation")
    canvas.redraw(); App.flush()

    // deleting the canvas stops the image, which then refuses to play
    val c2  = Frame(110, 110, 80, 80)
    win.add(c2)
    val g2  = AnimGifImage.load(harness.Assets("fluid.animated.gif"), Some(c2), AnimGifFlags.DontResizeCanvas)
    assert(c2.w == 80, "resized despite DontResizeCanvas")
    c2.delete()
    assert(!g2.playing, "still playing after the canvas was deleted")
    assert(scala.util.Try(g2.start()).isFailure, "started without a canvas")
    App.waitFor(0.2) // its timer would have fired by now
    g2.close()

    // without a canvas: frames step by hand
    val g3 = AnimGifImage.load(harness.Assets("fluid.animated.gif"), None, AnimGifFlags.DontStart)
    try
      assert(!g3.playing, "DontStart ignored")
      assert(g3.nextFrame(), "no second frame")
    finally g3.close()
