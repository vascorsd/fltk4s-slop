package regress

import fltk.*
import java.util.concurrent.atomic.AtomicInteger

/** Regression: FLTK's `Fl::awake(cb, data)` ring holds 1024 entries; when it
  * is full the item is dropped. A burst of work from worker threads must all
  * arrive anyway (App.execute queues on our side and coalesces wake-ups).
  */
object AwakeBurst extends harness.Example:
  def source = "regression: Fl_lock.cxx awake ring (1024), research report 'more than 1024 awakes'"

  private val Threads = 8
  private val PerThread = 1000
  private var ran = 0 // GUI thread only
  private val sent = AtomicInteger()
  private val lastSeen = Array.fill(Threads)(-1)
  private var outOfOrder = 0
  private var offThread = 0
  private var guiThread: Thread = null

  def run(): Unit =
    guiThread = Thread.currentThread()
    val win = Window(300, 100, "awake burst")
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    val ts = (0 until Threads).map { t =>
      Thread { () =>
        for i <- 0 until PerThread do
          sent.incrementAndGet()
          if i % 2 == 0 then App.execute(() => record(t, i))
          else App.awakeCallback(record(t, i))
      }
    }
    ts.foreach(_.start())
    ts.foreach(_.join()) // all 8000 queued before the GUI gets to run any

  private def record(t: Int, i: Int): Unit =
    if Thread.currentThread() ne guiThread then offThread += 1
    ran += 1
    if i <= lastSeen(t) then outOfOrder += 1
    lastSeen(t) = i

  override def finalCheck(): Unit =
    assert(sent.get == Threads * PerThread)
    assert(ran == Threads * PerThread, s"only $ran of ${Threads * PerThread} tasks ran")
    assert(outOfOrder == 0, s"$outOfOrder tasks ran out of order")
    assert(offThread == 0, s"$offThread tasks ran off the GUI thread")
