package fltktest

import fltk.*
import harness.Find

/** Checks [[Threads]] from outside: the single thread lists the primes in
  * order, none missing (as far back as the terminal keeps); the six threads
  * list only primes; each window's output shows the largest listed; the
  * labels turn red past 2,000,000; closing one window closes both, prints
  * the two maxima and stops the threads.
  */
object ThreadsCheck extends harness.Example:
  def source = harness.Source.fltk("test/threads.cxx")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Threads.main(Array.empty))
  override def minSmokeSeconds: Double = 30 // under smoke.sh's 60 s kill, so a failure is reported

  private def isPrime(n: Long): Boolean =
    n >= 2 && (n == 2 || (n % 2 != 0 && (3L to math.sqrt(n.toDouble).toLong by 2).forall(n % _ != 0)))
  private def listed(tty: Terminal): List[Long] =
    tty.text().linesIterator.collect { case s"prime: $n" => n.trim.toLong }.toList

  private var max1, max2 = ""

  override def selfTest(): Unit =
    import _root_.fltktest.Threads as P
    assert(App.windows.map(_.label).toSet == Set("Single Thread", "Six Threads"), App.windows.map(_.label).toString)
    assert(P.pane1.value.label == "Max Prime:" && P.pane1.value.textFont == Font.Courier)

    // run until both are past 2,000,000 (their labels turn red)
    val deadline = System.nanoTime() + 25_000_000_000L
    def red = P.pane1.value.labelColor == Color.Red && P.pane2.value.labelColor == Color.Red
    while !red && System.nanoTime() < deadline do App.waitFor(0.05)
    assert(red, s"not past 2,000,000 in time: ${P.pane1.value.value.trim}, ${P.pane2.value.value.trim}")

    // one thread: consecutive primes, increasing; the output shows the last
    val one = listed(P.pane1.tty)
    assert(one.size > 20, s"${one.size} lines listed")
    assert(one.forall(isPrime), s"not prime: ${one.filterNot(isPrime).take(3)}")
    assert(one.zip(one.tail).forall { (a, b) => b > a && ((a + 2) until b by 2).forall(!isPrime(_)) },
      s"a prime missing or out of order in ${one.take(5)}...")
    assert(P.pane1.value.value.trim.toLongOption.contains(one.last), s"output ${P.pane1.value.value.trim}, last listed ${one.last}")
    assert(one.last > 2_000_000)
    // six threads: primes, in whatever order; the output shows the largest
    val six = listed(P.pane2.tty)
    assert(six.size > 20 && six.forall(isPrime), s"not prime: ${six.filterNot(isPrime).take(3)}")
    assert(P.pane2.value.value.trim.toLongOption.exists(_ >= six.max), s"output ${P.pane2.value.value.trim}, max listed ${six.max}")

    // closing a window closes both and prints the maxima
    val first = App.windows.find(_.label == "Single Thread").get
    first.doCallback()
    max1 = P.pane1.value.value
    max2 = P.pane2.value.value
    assert(App.windows.forall(!_.shown), "a window is still shown")

  override def finalCheck(): Unit =
    import _root_.fltktest.Threads as P
    val out = Find.printed
    assert(out.contains(s"Max prime number with 1 thread : $max1") && out.contains(s"Max prime number with 6 threads: $max2"),
      out.takeRight(3).toString)
    assert(!P.running.get, "the threads weren't stopped")
