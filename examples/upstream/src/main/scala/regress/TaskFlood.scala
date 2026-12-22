package regress

import fltk.*

import java.util.concurrent.atomic.{AtomicBoolean, AtomicInteger}

/** A thread that queues GUI tasks faster than they run (each task posting
  * the next, like `fltktest/threads`' panes) kept the event loop from ever
  * getting past `App.execute`'s drain: FLTK calls awake callbacks until its
  * ring is empty, and the drain ran until the queue was. Nothing drew, no
  * timer ran, `App.waitFor` didn't return (`fltktest/threads` on Linux under
  * emulation, where the GUI thread is slow). A drain now stops after 20 ms
  * and goes on from a zero timeout. Here a thread floods the queue for 3 s
  * while a 10 ms timer must fire.
  */
object TaskFlood extends harness.Example:
  def source = harness.Source.regression(
    "Queued GUI tasks arriving faster than they run don't keep timers from firing",
    harness.Ref("FLTK runs awake callbacks until its ring is empty", harness.Project.Fltk.url("src/drivers/Posix/Fl_Posix_System_Driver.cxx#L388-L392")),
  )
  override def minSmokeSeconds: Double = 5

  def run(): Unit =
    val w = Window(200, 80, "task flood")
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val stop   = AtomicBoolean(false)
    val posted = AtomicBoolean(false)
    val ran    = AtomicInteger(0)
    // a task that lets the next one be queued, then works for 2 ms
    def task(): Unit =
      posted.set(false)
      val t = System.nanoTime()
      while System.nanoTime() - t < 2_000_000L do ()
      val _ = ran.incrementAndGet()
    // the producer runs first, and the first task is queued here: the flood
    // is on before the wait (`posted` keeps the producer back until then)
    posted.set(true)
    val started = AtomicBoolean(false)
    val producer = Thread(() =>
      started.set(true)
      val end = System.nanoTime() + 3_000_000_000L
      while !stop.get && System.nanoTime() < end do
        if posted.compareAndSet(false, true) then App.execute(() => task())
    )
    producer.start()
    while !started.get do Thread.onSpinWait()
    App.execute(() => task())
    var fired = false
    val _ = App.addTimeout(0.01)(_ => fired = true)
    try
      val t0 = System.nanoTime()
      while !fired && System.nanoTime() - t0 < 2_000_000_000L do App.waitFor(0.05)
      val took = (System.nanoTime() - t0) / 1_000_000
      assert(fired && took < 500, s"a 10 ms timer fired after $took ms (fired: $fired), ${ran.get} tasks ran")
      assert(producer.isAlive, "the flood ended before the timer fired: nothing was tested")
    finally
      stop.set(true)
      producer.join()
      App.waitFor(0.05)
