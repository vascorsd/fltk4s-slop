package fltk

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import scala.concurrent.ExecutionContext
import scala.util.control.NonFatal

import fltk.sys.fl

/** The FLTK event loop, owning the process' main thread, exposed as an
  * `ExecutionContext` so cats-effect can shift work onto it with `evalOn`.
  *
  * Why: Cocoa (macOS) only allows UI work on the main thread, and FLTK is not
  * designed for concurrent use. So every FLTK call is made from here.
  *
  * How: other threads `execute` a task -> it goes into a lock-free queue ->
  * `Fl_awake()` interrupts `Fl_wait()` -> the loop drains the queue -> waits
  * again. FLTK callbacks (clicks, ...) fire from inside `Fl_wait()`, on this
  * same thread.
  */
private[fltk] final class GuiLoop extends ExecutionContext:
  private val tasks       = ConcurrentLinkedQueue[Runnable]()
  private val wakePending = AtomicBoolean(false)
  @volatile private var started = false
  @volatile private var running = true

  def execute(task: Runnable): Unit =
    tasks.add(task)
    wake()

  def reportFailure(t: Throwable): Unit = t.printStackTrace()

  /** Thread-safe. Makes `run()` return after finishing queued tasks. */
  def stop(): Unit =
    running = false
    wake()

  // One Fl_awake per batch is enough; coalesce bursts of `execute`s. If FLTK
  // isn't initialised yet we skip it: run() drains the queue before waiting.
  private def wake(): Unit =
    if started && wakePending.compareAndSet(false, true) then fl.Fl_awake()

  private def drain(): Unit =
    var task = tasks.poll()
    while task != null do
      try task.run()
      catch case NonFatal(t) => reportFailure(t)
      task = tasks.poll()

  /** Initialises FLTK and runs the event loop. Blocks the calling thread (must
    * be the process' main thread) until `stop()`.
    */
  def run(): Unit =
    fl.Fl_init_all()
    fl.Fl_register_images()
    fl.Fl_lock() // turns on FLTK's multithreading support (needed for Fl_awake)
    fl.Fl_open_display()
    started = true
    while running do
      wakePending.set(false) // before drain: a task added after this wakes us
      drain()
      if running then fl.Fl_wait()
    drain()
