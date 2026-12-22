package regress

import fltk.*

import java.util.concurrent.atomic.{AtomicBoolean, AtomicInteger}

/** A thread that queues GUI tasks faster than they run (each task posting
  * the next, like `fltktest/threads`' panes) kept the event loop from ever
  * getting past `App.execute`'s drain: FLTK calls awake callbacks until its
  * ring is empty, and the drain ran until the queue was. Nothing drew, no
  * timer ran, `App.waitFor` didn't return (`fltktest/threads` on Linux under
  * emulation, where the GUI thread is slow). A drain now stops after 20 ms
  * and goes on from a zero timeout. The drain at the end of a loop did the
  * same: `App.run` didn't return while the threads went on (they stop after
  * it returns). Here a thread floods the queue for 3 s while a 10 ms timer
  * must fire, and then while a nested loop must end; after each, a task
  * queued must still run.
  */
object TaskFlood extends harness.Example:
  def source = harness.Source.regression(
    "Queued GUI tasks arriving faster than they run don't keep timers from firing or loops from ending",
    harness.Ref("FLTK runs awake callbacks until its ring is empty", harness.Project.Fltk.url("src/drivers/Posix/Fl_Posix_System_Driver.cxx#L388-L392")),
  )
  override def minSmokeSeconds: Double = 9

  def run(): Unit =
    val w = Window(200, 80, "task flood")
    w.end()
    w.show()
    App.run()

  /** Floods the queue from a thread for 3 s while `body` runs; the flood is
    * on before `body` starts. Gives `body`'s result and whether the flood
    * still went on when it returned.
    */
  private def flooding[A](body: => A): (A, Boolean, Int) =
    val stop   = AtomicBoolean(false)
    val posted = AtomicBoolean(true) // keeps the producer back until the first task runs
    val ran    = AtomicInteger(0)
    // a task that lets the next one be queued, then works for 2 ms
    def task(): Unit =
      posted.set(false)
      val t = System.nanoTime()
      while System.nanoTime() - t < 2_000_000L do ()
      val _ = ran.incrementAndGet()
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
    try
      val a = body
      (a, producer.isAlive, ran.get)
    finally
      stop.set(true)
      producer.join()
      App.waitFor(0.05)

  private def ms(t0: Long) = (System.nanoTime() - t0) / 1_000_000

  /** After a flood, a task queued now runs (in ms; -1: not within 1 s). A
    * drain left "coming" after the flood would make queueing post nothing.
    */
  private def laterTaskRuns(): Long =
    var ran = false
    App.execute(() => ran = true)
    val t0 = System.nanoTime()
    while !ran && ms(t0) < 1000 do App.waitFor(0.05)
    if ran then ms(t0) else -1

  override def selfTest(): Unit =
    // a timer fires
    val ((fired, took), on, ran) = flooding {
      var fired = false
      val _ = App.addTimeout(0.01)(_ => fired = true)
      val t0 = System.nanoTime()
      while !fired && System.nanoTime() - t0 < 2_000_000_000L do App.waitFor(0.05)
      (fired, ms(t0))
    }
    assert(fired && took < 500, s"a 10 ms timer fired after $took ms (fired: $fired), $ran tasks ran")
    assert(on, "the flood ended before the timer fired: nothing was tested")
    val later = laterTaskRuns()
    assert(later >= 0, "after the flood, a task queued didn't run within 1 s")

    // a loop ends: quit from a timer after 100 ms
    val (took2, on2, ran2) = flooding {
      val _ = App.addTimeout(0.1)(_ => App.quit())
      val t0 = System.nanoTime()
      App.runUntilQuit()
      ms(t0)
    }
    assert(took2 < 600, s"a loop quit after 100 ms returned after $took2 ms, $ran2 tasks ran")
    assert(on2, "the flood ended before the loop returned: nothing was tested")
    val later2 = laterTaskRuns()
    assert(later2 >= 0, "after the second flood, a task queued didn't run within 1 s")
