package harness

/** A runnable example, usually ported from another FLTK binding.
  *
  * `run()` is the program's `main`: it builds the UI and runs the event loop
  * (`App.run()`), like the original. Every `object X extends Example` under
  * src/main/scala is found by the build and listed by `upstream --list`.
  */
trait Example:
  /** Where it was ported from (path or URL in the upstream repo). */
  def source: Source

  def run(): Unit

  /** Called by the smoke test once the UI is up (on the GUI thread, from a
    * timer inside the event loop). Drive the UI programmatically and throw if
    * the result is wrong: e.g. click a button with `doCallback()` and check a
    * label. The default does nothing.
    */
  def selfTest(): Unit = ()

  /** Called by the smoke test at the deadline, before windows are closed, or
    * right after `run()` if it returns before the deadline:
    * check results of asynchronous work started by `selfTest` (timers,
    * threads). Throw if wrong. The default does nothing.
    */
  def finalCheck(): Unit = ()

  /** The smoke test's deadline is at least this many seconds after start, for
    * self-tests that need longer than the usual 1 second. The default is 0.
    */
  def minSmokeSeconds: Double = 0.0

/** Example assets (images, text files), from `examples/ports/assets`. */
object Assets:
  private val dir: java.io.File =
    sys.env.get("FLTK_EXAMPLES_ASSETS").map(java.io.File(_))
      .orElse(List("assets", "examples/ports/assets", "../ports/assets").map(java.io.File(_)).find(_.isDirectory))
      .getOrElse(java.io.File("assets"))

  /** Absolute path of `assets/<name>`. */
  def apply(name: String): String = java.io.File(dir, name).getAbsolutePath
