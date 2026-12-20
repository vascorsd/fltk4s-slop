package regress

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** macOS malloc statistics: bytes of native memory in use (not RSS, which
  * also counts what the allocator keeps cached).
  */
@extern
private object WindowShowDeleteMalloc:
  // malloc_statistics_t: blocks_in_use, size_in_use, max_size_in_use, size_allocated
  def malloc_zone_statistics(zone: Ptr[Byte], stats: Ptr[CStruct4[CUnsignedInt, CSize, CSize, CSize]]): Unit = extern

/** Windows shown and deleted by tasks queued with `App.execute` (which is how
  * the cats-effect layer runs all GUI work) leaked about 0.5 MB of native
  * memory each on macOS: tasks ran outside the autorelease pool FLTK keeps
  * around event handling, so the Cocoa objects they autoreleased were never
  * freed. `App` now runs tasks from an FLTK awake callback, inside the wait
  * and its pool. This shows and deletes 100
  * windows from tasks and checks native memory in use (macOS
  * `malloc_zone_statistics`) after a warm-up of 10.
  */
object WindowShowDeleteInTask extends harness.Example:
  def source = harness.Source.regression(
    "windows shown and deleted from App.execute tasks don't leak native memory",
    harness.Ref("docs/FINDINGS.md 1.11", "docs/FINDINGS.md"),
    harness.Ref("our task queue (App.drain)", "modules/fltk-core/src/main/scala/fltk/App.scala"),
    harness.Ref("found by the fp soak test", "examples/fp/src/main/scala/harness/FpSoak.scala"),
  )

  private val warmup = 10
  private val total  = 110
  private var main: Window = null
  private var done         = 0
  private var before       = 0L
  private var after        = 0L

  private def mallocKb(): Long =
    val st = stackalloc[CStruct4[CUnsignedInt, CSize, CSize, CSize]]()
    WindowShowDeleteMalloc.malloc_zone_statistics(null, st)
    st._2.toLong / 1024

  private def step(): Unit =
    val w = Window(200, 100, s"task window $done")
    w.end()
    w.show()
    w.delete()
    done += 1
    if done == warmup then before = mallocKb()
    if done == total then
      after = mallocKb()
      main.hide() // App.run returns: done early
    // The next one from its own task, queued by a timer so the event loop
    // runs in between (chained App.execute tasks would run back to back in
    // one drain, and Cocoa finishes some work only when the loop runs).
    else App.addTimeout(0.005)(_ => App.execute(() => step()))

  def run(): Unit =
    main = Window(320, 120, "window show/delete in task")
    main.end()
    main.show()
    App.run()

  // ~22 ms per window, the event loop running in between
  override def minSmokeSeconds = 5.0

  override def selfTest(): Unit = App.execute(() => step())

  override def finalCheck(): Unit =
    if done < total then throw AssertionError(s"only $done of $total windows shown and deleted")
    val grown = after - before
    println(s"native memory in use: ${before / 1024} MB after $warmup windows, ${after / 1024} MB after $total")
    // Leaking, 100 windows grew it by about 48 MB (0.48 MB each); fixed, by
    // about 1 MB.
    if grown > 10 * 1024 then
      throw AssertionError(s"native memory in use grew by ${grown / 1024} MB over ${total - warmup} windows")
