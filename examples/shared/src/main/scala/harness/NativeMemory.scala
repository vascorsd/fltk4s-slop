package harness

import scala.scalanative.meta.LinktimeInfo
import scala.scalanative.unsafe.*

/** Native (C heap) memory in use, for the leak tests and the soaks.
  *
  * The one platform-specific binding in this repo, kept here on purpose: the
  * library and the example programs call only cfltk, and only test code
  * uses this. On macOS it asks `malloc_zone_statistics` (all zones), which,
  * unlike the resident size, doesn't count memory the allocator keeps
  * cached after `free`. Elsewhere it doesn't know (`None`), and the checks
  * that need it say so and skip; it is only linked into macOS builds.
  */
object NativeMemory:
  /** Bytes in use in the C heap, if this platform can tell. */
  def inUse: Option[Long] =
    if LinktimeInfo.isMac then
      val st = stackalloc[CStruct4[CUnsignedInt, CSize, CSize, CSize]]()
      MacMalloc.malloc_zone_statistics(null, st)
      Some(st._2.toLong)
    else None

  /** [[inUse]] in KB, or 0 where it isn't known. */
  def inUseKb: Long = inUse.fold(0L)(_ / 1024)

  @extern
  private object MacMalloc:
    // malloc_statistics_t: blocks_in_use, size_in_use, max_size_in_use, size_allocated
    def malloc_zone_statistics(zone: Ptr[Byte], stats: Ptr[CStruct4[CUnsignedInt, CSize, CSize, CSize]]): Unit = extern
