package harness

import fltk.*

/** Runs an example by name.
  *
  *   upstream --list              all example names
  *   upstream rs/hello_button     run one (names match case-insensitively;
  *                                a unique suffix like hello_button works too)
  *
  * Smoke mode, used by examples/upstream/smoke.sh: with FLTK_SMOKE=<seconds>
  * the example runs normally, then `selfTest()` runs once the UI is up and,
  * after <seconds> (or the example's `minSmokeSeconds`, if longer), `finalCheck()` runs and every window is hidden (again every 0.2s, so chains of
  * dialogs close too) and the event loop is told to quit. If `run()` returns
  * before the deadline, `finalCheck()` runs right after it instead. Exits 0 only if
  * nothing threw (in callbacks too: App.errorCount) and the loop returned.
  */
object Main:
  def main(args: Array[String]): Unit =
    args.toList match
      case Nil | List("--list") => Examples.all.foreach((n, _) => println(n))
      case List("--catalog", rel, disk) => print(Catalog.markdown(rel, disk))
      case List("--catalog", rel, disk, res) => print(Catalog.markdown(rel, disk, Some(res)))
      case List(name)           => runOne(name)
      case _                    => Console.err.println("usage: upstream [--list | --catalog <shots-rel> <shots-dir> [<resources.tsv>] | <example>]"); scala.sys.exit(2)

  private def find(name: String): (String, Example) =
    val q = name.toLowerCase
    Examples.all.find(_._1.toLowerCase == q).orElse {
      Examples.all.filter(_._1.toLowerCase.endsWith("/" + q)) match
        case List(one) => Some(one)
        case Nil       => None
        case many      => Console.err.println(s"ambiguous: ${many.map(_._1).mkString(", ")}"); scala.sys.exit(2)
    }.getOrElse { Console.err.println(s"no example '$name' (see --list)"); scala.sys.exit(2) }

  private def runOne(name: String): Unit =
    val (n, ex) = find(name)
    scala.sys.env.get("FLTK_SMOKE").flatMap(_.toDoubleOption) match
      case None          => ex.run()
      case Some(seconds) => Smoke.run(n, ex, seconds)

/** The smoke driver. It uses raw FLTK timers and never initialises `fltk.App`
  * itself: App.init takes FLTK's lock, and if the example (like cfltk's C
  * examples) calls `Fl_lock()` on the GUI thread too, the lock is held twice
  * and `Fl::wait` (which releases it once) never lets worker threads in.
  */
private object Smoke:
  import scala.scalanative.unsafe.*
  import fltk.sys.{fl, window => win}

  private var example: Example        = null
  private var name                    = ""
  private var seconds                 = 1.0
  private var selfTestAt              = 0.3
  private var selfTestDone            = false
  private var failure: Throwable | Null = null

  /** Waits until FLTK has had the expose of every shown top-level window,
    * and draws them: until then FLTK doesn't draw a window (src/Fl.cxx#L817),
    * and a slow X server (Linux under emulation) can take longer than
    * `selfTestAt`. `Fl::wait` may show, hide or delete windows, so no
    * window pointer is kept across a wait: the list is walked again, skipping
    * the windows already waited for. Immediate when they are exposed.
    */
  private def waitForExposes(): Unit =
    val done = scala.collection.mutable.Set.empty[Long]
    var again = true
    while again do
      again = false
      var w = fl.Fl_first_window()
      while w != null && !again do
        val p = w.asInstanceOf[Ptr[fltk.sys.Fl_Window]]
        if !done(w.toLong) && win.Fl_Window_shown(p) != 0 && win.Fl_Window_visible(p) != 0 then
          done += w.toLong
          win.Fl_Window_wait_for_expose(p)
          again = true
        else w = fl.Fl_next_window(w)
    fl.Fl_flush()

  private val selfTestCb: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    Smoke.waitForExposes()
    // The deadline counts from here, not from process start: a slow start
    // (window server busy) must not eat the time the example's checks get.
    // Armed before selfTest, which may open a dialog that closeCb closes.
    fl.Fl_add_timeout(Smoke.seconds - Smoke.selfTestAt, Smoke.closeCb, null)
    try Smoke.example.selfTest()
    catch case e: (Exception | AssertionError) => Smoke.failure = e
    finally Smoke.selfTestDone = true
  }

  private var checked = false
  // The deadline came while selfTest was still running (in one of its waits):
  // the windows it checks were closed under it.
  private var closedDuringSelfTest = false
  private val closeCb: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction { (_: Ptr[Byte]) =>
    if !Smoke.selfTestDone then Smoke.closedDuringSelfTest = true
    if !Smoke.checked then
      Smoke.checked = true
      try Smoke.example.finalCheck()
      catch case e: (Exception | AssertionError) => if Smoke.failure == null then Smoke.failure = e
      // FLTK_SCREENSHOTS=<dir>: save the windows (after the checks: this
      // initialises fltk.App, which takes FLTK's lock, see above)
      scala.sys.env.get("FLTK_SCREENSHOTS").filter(_.nonEmpty).foreach { dir =>
        try Screenshots.capture(dir, Smoke.name).foreach(f => println(s"screenshot $f"))
        catch case e: Exception => Console.err.println(s"screenshot failed: $e")
      }
    var w = fl.Fl_first_window()
    while w != null do
      win.Fl_Window_hide(w.asInstanceOf[Ptr[fltk.sys.Fl_Window]])
      w = fl.Fl_first_window()
    App.quit() // for runUntilQuit(); doesn't initialise anything
    fl.Fl_repeat_timeout(0.2, Smoke.closeCb, null) // dialogs opened later close too
  }

  def run(n: String, ex: Example, secs: Double): Unit =
    example = ex
    name = n
    seconds = math.max(secs, ex.minSmokeSeconds)
    selfTestAt = math.min(0.3, seconds / 2)
    fl.Fl_add_timeout(selfTestAt, selfTestCb, null) // which arms closeCb
    val threw =
      try { ex.run(); None }
      catch case e: (Exception | AssertionError) => Some(e)
    // run() can return before the deadline (the example closed its own
    // windows, or never started a loop). finalCheck still has to run, or its
    // checks would be skipped silently.
    if !checked && threw.isEmpty then
      checked = true
      try ex.finalCheck()
      catch case e: (Exception | AssertionError) => if failure == null then failure = e
    val problems = List(
      threw.map(e => s"run() threw $e"),
      Option(failure).map(e => s"selfTest/finalCheck threw $e"),
      Option.when(failure != null && closedDuringSelfTest)(
        s"the ${seconds} s deadline came while selfTest ran, and closed the windows: too slow here?"),
      Option.when(App.errorCount > 0)(s"${App.errorCount} exception(s) in callbacks (printed above)"),
      Option.when(!selfTestDone)("selfTest never ran (event loop not running?)")
    ).flatten
    threw.foreach(_.printStackTrace())
    Option(failure).foreach(_.printStackTrace())
    if problems.isEmpty then
      println(s"SMOKE OK $n")
      scala.sys.exit(0)
    else
      Console.err.println(s"SMOKE FAIL $n: ${problems.mkString("; ")}")
      scala.sys.exit(1)
