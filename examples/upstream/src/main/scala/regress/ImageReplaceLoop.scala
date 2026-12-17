package regress

import scala.scalanative.meta.LinktimeInfo
import scala.scalanative.unsafe.*

import fltk.*

@extern private object MacMalloc:
  /** macOS `malloc_zone_statistics`; fields: blocks_in_use, size_in_use, max_size_in_use, size_allocated. */
  def malloc_zone_statistics(zone: Ptr[Byte], stats: Ptr[CStruct4[CUnsignedInt, CSize, CSize, CSize]]): Unit = extern

/** Pitfall: replacing a widget's image every frame. The widget keeps a copy
  * (cfltk's `set_image` copies), so the caller's image has to be closed and
  * the widget's previous copy must be freed by FLTK/cfltk. Memory must stay
  * flat over hundreds of replacements (checked with malloc statistics on
  * macOS; elsewhere only the loop runs).
  */
object ImageReplaceLoop extends harness.Example:
  def source = harness.Source.regression(
    "image replaced every frame keeps memory flat",
    harness.Ref("MoonFLTK #23: a new PNG every frame grew memory until GC", "https://github.com/stetre/moonfltk/issues/23"),
    harness.Ref("cfltk set_image copies the image", harness.Project.Cfltk.url("include/cfltk/cfl_macros.h#L253-L255")),
    harness.Ref("cfltk image delete is release()", harness.Project.Cfltk.url("src/cfl_image.cpp#L87-L89")),
  )

  private var frame: Frame = null

  /** Bytes in use in the C heap, if this platform can tell. */
  def heapInUse(): Option[Long] =
    if LinktimeInfo.isMac then
      Zone {
        val s = alloc[CStruct4[CUnsignedInt, CSize, CSize, CSize]]()
        MacMalloc.malloc_zone_statistics(null, s)
        Some(s._2.toLong)
      }
    else None

  private def replace(i: Int): Unit =
    val px = Array.fill[Byte](200 * 200 * 4)((i & 0xff).toByte)
    val img = RgbImage(px, 200, 200, ColorDepth.Rgba8)
    frame.image = Some(img) // the frame copies...
    img.close()             // ...so ours is closed right away
    frame.redraw()
    App.flush()

  def run(): Unit =
    val win = Window().withSize(300, 300).withLabel("image replaced every frame")
    frame = Frame(50, 50, 200, 200)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    for i <- 0 until 30 do replace(i) // warm up caches and FLTK's own buffers
    System.gc()
    val before = heapInUse()
    for i <- 0 until 400 do replace(i)
    System.gc()
    val after = heapInUse()
    // a leaked copy per frame would be 400 x 160 KB = 64 MB
    for b <- before; a <- after do
      assert(a - b < 8L * 1024 * 1024, s"C heap grew by ${(a - b) / 1024} KB over 400 replacements")
    assert(frame.image.exists(i => i.w == 200 && i.h == 200), "last image missing")
