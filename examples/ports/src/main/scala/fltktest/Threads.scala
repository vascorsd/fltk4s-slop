// Ported from FLTK `test/threads.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/threads.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.util.concurrent.{ArrayBlockingQueue, TimeUnit}
import java.util.concurrent.atomic.{AtomicBoolean, AtomicInteger}

import fltk.*

/** FLTK test/threads.cxx: one thread finds prime numbers and lists them in
  * the "Single Thread" window; six threads do the same, together, in the
  * "Six Threads" window. Each window shows the largest prime found so far,
  * whose label turns red once it is past 2,000,000. They run until a
  * window is closed, which closes both and prints the two maxima.
  *
  * The threading differs, as this library's widgets belong to the GUI
  * thread (docs/manual/tutorial-timers-threads.md): the original's threads
  * take FLTK's lock and print into the terminal for each prime (its comment
  * says this isn't recommended and that FLTK 1.5 does better). Here they put
  * each line in their window's queue, and the GUI thread empties it into the
  * terminal (`App.execute`, posted once per batch). The queue is bounded, so
  * threads wait while the GUI catches up, as the original's wait for the
  * lock. The threads are stopped when the program ends; the original's end
  * with its process.
  */
object Threads:
  /** One window: its terminal and largest-prime output, and the lines its threads found. */
  final class Pane(val tty: Terminal, val value: Output):
    private val lines   = ArrayBlockingQueue[(Long, String)](10_000)
    private val posted  = AtomicBoolean(false)
    var maxValue        = 0L // GUI thread only

    /** Thread-safe: queues a prime for the terminal (waiting if the queue is full). */
    def add(n: Long): Unit =
      while running.get && !lines.offer((n, f"prime: $n%10d\n"), 50, TimeUnit.MILLISECONDS) do ()
      if posted.compareAndSet(false, true) then App.execute(() => drain())

    // On the GUI thread: the queued lines into the terminal, and the largest prime into the output.
    private def drain(): Unit =
      posted.set(false)
      val sb = StringBuilder()
      var next = lines.poll()
      while next != null do
        val (n, line) = next
        sb ++= line
        if n > maxValue then
          maxValue = n
          value.value = f"$maxValue%9d"
        next = lines.poll()
      if sb.nonEmpty then tty.append(sb.toString)

  val running = AtomicBoolean(true)
  var pane1: Pane = null
  var pane2: Pane = null
  private val start2 = AtomicInteger(3) // the original locks to prevent a race condition on `start2`

  def magicNumberCb(w: Output): Unit =
    w.labelColor = Color.Red
    w.redrawLabel()

  def primeFunc(pane: Pane): Unit =
    // initialize thread variables
    val (start, step) =
      if pane eq pane2 then (start2.getAndAdd(2).toLong, 12) // multiple threads
      else (3L, 2)                                            // single thread
    var n     = start
    var proud = false

    // very simple prime number calculator !
    while running.get do
      val hn = math.sqrt(n.toDouble).toInt
      var pp = 3
      while pp <= hn && n % pp != 0 do pp += 2
      if pp > hn then // n is a prime
        pane.add(n)
        n += step
        if n > 2 * 1000 * 1000 && !proud then
          proud = true
          App.execute(() => magicNumberCb(pane.value))
      else n += step

  // close all windows when the user closes one of the windows
  def closeCb(): Unit =
    App.windows.foreach(_.hide()) // Fl::hide_all_windows()
    println(s"Max prime number with 1 thread : ${pane1.value.value}")
    println(s"Max prime number with 6 threads: ${pane2.value.value}")

  private def window(title: String): Pane =
    val w = DoubleWindow(200, 200, title)
    val tty = Terminal(0, 0, 200, 175, "")
    tty.color = Color.Background2
    tty.setTextColor(Color.Foreground)
    w.resizable(tty)
    val value = Output(100, 175, 98, 23, "Max Prime:")
    value.textFont = Font.Courier
    w.setCallback(_ => closeCb())
    w.end()
    w.show()
    Pane(tty, value)

  def main(args: Array[String]): Unit =
    running.set(true)
    start2.set(3)
    // First window: single thread
    pane1 = window("Single Thread")
    // Second window: multiple threads
    pane2 = window("Six Threads")

    pane1.tty.append("Prime numbers:\n")
    pane2.tty.append("Prime numbers:\n")

    // Start threads... One thread displaying in one terminal, six in another.
    val threads = (pane1 +: Seq.fill(6)(pane2)).zipWithIndex.map { (pane, i) =>
      val t = Thread(() => primeFunc(pane), s"primes-$i")
      t.setDaemon(true)
      t.start()
      t
    }

    try App.run()
    finally
      running.set(false)
      threads.foreach(_.join(1000))
