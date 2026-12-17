// Copied from examples/upstream/src/main/scala/harness/Screenshots.scala (the fp project doesn't depend on it).
package harness

import fltk.*

/** Saves every shown window of the running example as a PNG, drawn by FLTK
  * into an image surface (no screen-capture permission needed; window
  * decorations aren't included).
  */
object Screenshots:
  def fileName(example: String, i: Int): String =
    example.replace('/', '_') + (if i == 0 then "" else s"-$i") + ".png"

  def capture(dir: String, example: String): List[String] =
    java.io.File(dir).mkdirs()
    Windows.all.filter(w => w.shown && w.w > 0 && w.h > 0).zipWithIndex.map { (w, i) =>
      val path = java.io.File(dir, fileName(example, i)).getPath
      val s    = ImageSurface(w.w, w.h)
      try
        s.drawing(s.draw(w))
        val img = s.image()
        try Png.write(path, img.dataW, img.dataH, img.depth, img.toRgbData)
        finally img.close()
      finally s.close()
      path
    }
