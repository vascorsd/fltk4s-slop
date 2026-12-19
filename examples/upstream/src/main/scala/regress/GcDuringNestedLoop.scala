package regress

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.ConcurrentLinkedQueue

import fltk.*

/** A C function that runs a nested event loop must be `@blocking`, or a
  * garbage collection started by another thread waits for the GUI thread
  * until that loop ends (Scala Native stops every thread in managed code).
  * Calls made from Scala that start such loops weren't all marked:
  * `TextBuffer.loadFile` of a file that isn't UTF-8 shows a modal `fl_alert`
  * (FLTK's transcoding warning), and `handleEvent(Push)` on a menu runs its
  * pulldown. This loads such a file while a worker thread collects garbage
  * nonstop, and counts the collections that finish while the alert is up.
  */
object GcDuringNestedLoop extends harness.Example:
  def source = harness.Source.regression(
    "garbage collections proceed while a non-UTF-8 file load shows FLTK's alert",
    harness.Ref("Fl_Text_Buffer transcoding warning", harness.Project.Fltk.url("src/Fl_Text_Buffer.cxx")),
    harness.Ref("Scala Native: GC state only switches for @blocking calls", "docs/research/gc-cpp-interop.md"),
  )

  @volatile private var alertStart = 0L
  @volatile private var alertEnd   = 0L
  private val gcDone = ConcurrentLinkedQueue[java.lang.Long]()
  private val stop   = AtomicBoolean(false)
  private var win: Window = null

  def run(): Unit =
    win = Window(260, 60, "GC during a nested loop")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val f = java.io.File.createTempFile("not-utf8", ".txt")
    f.deleteOnExit()
    java.nio.file.Files.write(f.toPath, "caf_ au lait\n".getBytes("US-ASCII").updated(3, 0xe9.toByte))
    val worker = Thread(() =>
      while !stop.get do
        var junk = List.empty[Array[Byte]]
        for _ <- 1 to 50 do junk = new Array[Byte](4096) :: junk
        System.gc()
        gcDone.add(System.nanoTime())
    )
    worker.setDaemon(true)
    worker.start()
    // Inside the alert's loop: note the time, then close the alert.
    App.addTimeout(0.6) { _ =>
      alertEnd = System.nanoTime()
      App.windows.filterNot(_ == win).foreach(_.hide())
    }
    val buf = TextBuffer()
    alertStart = System.nanoTime()
    buf.loadFile(f.getAbsolutePath) // shows the alert until the timer closes it
    stop.set(true)
    worker.join()
    buf.close()
    import scala.jdk.CollectionConverters.*
    val during = gcDone.asScala.count(t => t > alertStart + 100_000_000L && t < alertEnd - 50_000_000L)
    println(s"collections finished while the alert was up: $during")
    assert(alertEnd > alertStart, "the alert never showed (no nested loop)")
    // Without @blocking only the alert's own redraws let a collection through
    // (2 in 0.45 s); with it, about a thousand finish.
    assert(during >= 20, s"only $during garbage collections finished while the alert was up")
