package regress

import fltk.*
import java.util.concurrent.atomic.AtomicInteger

/** Regression: FLTK's `Fl::awake(cb, data)` ring holds 1023 entries (1024 slots); when it
  * is full the item is dropped. A burst of work from worker threads must all
  * arrive anyway (App.execute queues on our side and coalesces wake-ups).
  */
object AwakeBurst extends harness.Example:
  def source = harness.Source.regression(
    "more than 1023 awakes from a worker burst",
    harness.Ref("FLTK Fl_lock.cxx: awake ring of 1024 slots (1023 usable), full ring drops the item", harness.Project.Fltk.url("src/Fl_lock.cxx#L67-L99")),
    harness.Ref("MoonFLTK fl.cc: frees the message when Fl::awake fails", harness.Project.MoonFltk.url("src/fl.cc#L172-L176")),
    harness.Ref("go-fltk Awake: leaks the registry entry when the ring is full", harness.Project.GoFltk.url("fltk.go#L156-L159")),
    harness.Ref("our App.execute: own queue, coalesced Fl_awake", "modules/fltk-core/src/main/scala/fltk/App.scala"),
  )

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
