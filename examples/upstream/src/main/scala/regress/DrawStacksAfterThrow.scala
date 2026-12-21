package regress

import fltk.*

/** FLTK needs the clip and matrix stacks balanced when a draw returns
  * (FINDINGS 4.6). A draw hook that throws between a push and its pop used
  * to leave them pushed for every later draw: the trampoline caught the
  * exception, but the stacks stayed as the hook left them. Now the guard
  * pops what the hook pushed through `Draw`.
  *
  * Both widgets are drawn into one image surface, one after the other, so
  * they share its drawing state: the first pushes a 1x1 clip and a 1%
  * scale and throws; the second fills itself with a polygon (scaled by the
  * matrix, clipped by the clip) and must still cover its middle.
  */
object DrawStacksAfterThrow extends harness.Example:
  def source = harness.Source.regression(
    "a throwing draw hook's clip and matrix pushes are popped",
    harness.Ref("FLTK manual: clipping", "https://www.fltk.org/doc-1.4/drawing.html#drawing_clipping"),
    harness.Ref("our trampolines' guard", "modules/fltk-core/src/main/scala/fltk/Callbacks.scala"),
  )

  private var bad: Frame  = null
  private var good: Frame = null
  private var throwing    = false

  def run(): Unit =
    val win = Window(200, 100, "draw stacks after a throw")
    bad = Frame(0, 0, 100, 100)
    good = Frame(100, 0, 100, 100)
    win.end()
    bad.draw { f =>
      if throwing then
        Draw.pushClip(f.x, f.y, 1, 1)
        Draw.pushMatrix()
        Draw.scale(0.01)
        throw IllegalStateException("boom between push and pop")
    }
    good.draw { f =>
      Draw.setDrawRgbColor(255, 0, 0)
      Draw.beginPolygon()
      Draw.vertex(f.x, f.y); Draw.vertex(f.x + f.w, f.y)
      Draw.vertex(f.x + f.w, f.y + f.h); Draw.vertex(f.x, f.y + f.h)
      Draw.endPolygon()
    }
    win.show()
    App.run()

  override def selfTest(): Unit =
    val saved = App.onError
    var seen  = 0
    App.onError = t => if t.getMessage == "boom between push and pop" then seen += 1 else saved(t)
    try
      throwing = true
      val middle = scala.util.Using.resource(ImageSurface(200, 100)) { surf =>
        surf.draw(bad)
        surf.draw(good, 100, 0)
        scala.util.Using.resource(surf.image()) { img =>
          val d = img.toRgbData
          val i = (50 * 200 + 150) * img.depth
          (d(i) & 0xff, d(i + 1) & 0xff, d(i + 2) & 0xff)
        }
      }
      throwing = false
      assert(seen == 1, s"the hook's exception was reported $seen times")
      assert(middle == (255, 0, 0), s"the next draw was clipped or scaled: its middle is $middle")
    finally
      App.errorCount -= seen // expected: doesn't fail the smoke run
      App.onError = saved
