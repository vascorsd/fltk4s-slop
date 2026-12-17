package harness

/** Example assets (images, text files) from `examples/upstream/assets`, found
  * like the core examples find them (plus from `examples/fp`, where fp's
  * smoke.sh runs).
  */
object Assets:
  private val dir: java.io.File =
    sys.env.get("FLTK_EXAMPLES_ASSETS").map(java.io.File(_))
      .orElse(List("assets", "examples/upstream/assets", "../upstream/assets").map(java.io.File(_)).find(_.isDirectory))
      .getOrElse(java.io.File("assets"))

  /** Absolute path of `assets/<name>`. */
  def apply(name: String): String = java.io.File(dir, name).getAbsolutePath
