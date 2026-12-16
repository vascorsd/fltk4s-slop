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
  * after <seconds>, every window is hidden (again every 0.2s, so chains of
  * dialogs close too) and the event loop is told to quit. Exits 0 only if
  * nothing threw (in callbacks too: App.errorCount) and the loop returned.
  */
object Main:
  def main(args: Array[String]): Unit =
    args.toList match
      case Nil | List("--list") => Examples.all.foreach((n, _) => println(n))
      case List(name)           => runOne(name)
      case _                    => Console.err.println("usage: upstream [--list | <example>]"); scala.sys.exit(2)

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
      case None => ex.run()
      case Some(seconds) =>
        var selfTestDone = false
        App.addTimeout(math.min(0.3, seconds / 2)) { _ =>
          try ex.selfTest()
          finally selfTestDone = true
        }
        App.addTimeout(seconds) { t =>
          Windows.all.foreach(w => if w.shown then w.hide())
          App.quit()
          t.repeat(0.2)
        }
        val failure =
          try { ex.run(); None }
          catch case e: Throwable => Some(e)
        failure.foreach { e => Console.err.println(s"SMOKE $n: threw"); e.printStackTrace() }
        val errors = App.errorCount
        if failure.isEmpty && errors == 0 && selfTestDone then
          println(s"SMOKE OK $n")
          scala.sys.exit(0)
        else
          Console.err.println(s"SMOKE FAIL $n (callback errors: $errors, selfTest ran: $selfTestDone)")
          scala.sys.exit(1)
