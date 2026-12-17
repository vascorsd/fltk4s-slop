package regress

import fltk.*

/** Browser per-line data: values live in a per-browser registry keyed by an
  * id stored in the line, not by line number (go-fltk's icon map, keyed by
  * line, goes stale on insert/remove). Removing a line, `clear()` and `load()`
  * must drop the values (or they leak), and the values must follow their
  * lines when lines move. FileBrowser keeps file icons in the line data, so
  * using it there must be refused rather than corrupt FLTK's pointer.
  */
object BrowserData extends harness.Example:
  def source = harness.Source.regression(
    "browser data registry freed on remove/clear/load",
    harness.Ref("go-fltk Browser: icons map keyed by line number", harness.Project.GoFltk.url("browser.go#L15")),
    harness.Ref("go-fltk Browser.SetIcon: line-keyed map goes stale on insert/remove", harness.Project.GoFltk.url("browser.go#L153-L165")),
    harness.Ref("our per-browser data registry", "modules/fltk-core/src/main/scala/fltk/Browser.scala"),
  )

  private var b: MultiBrowser = null
  private var fb: FileBrowser = null

  def run(): Unit =
    val win = Window(100, 100, 300, 300, "browser data")
    b = MultiBrowser(10, 10, 280, 130)
    fb = FileBrowser(10, 150, 280, 130)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    for i <- 1 to 5 do b.addWithData(s"line $i", i * 10)
    assert(b.dataCount == 5)
    b.insertWithData(1, "top", "T")
    assert(b.data(1).contains("T") && b.data(2).contains(10), s"${b.data(1)} ${b.data(2)}")
    b.swap(1, 6) // data follows the lines
    assert(b.text(1).contains("line 5") && b.data(1).contains(50) && b.data(6).contains("T"))
    b.moveItem(1, 6)
    assert(b.data(1).contains("T") && b.dataAs[Int](2).contains(50) && b.dataAs[String](2).isEmpty)
    b.setData(1, "T2") // replacing drops the old value
    assert(b.dataCount == 6, s"after replace ${b.dataCount}")
    b.remove(1)
    assert(b.dataCount == 5 && b.data(1).contains(50), s"after remove ${b.dataCount}")
    b.clear()
    assert(b.size == 0 && b.dataCount == 0, s"after clear ${b.dataCount}")

    val f = java.io.File.createTempFile("browserdata", ".txt")
    try
      java.nio.file.Files.writeString(f.toPath, "a\nb\nc\n")
      b.addWithData("old", 1)
      b.load(f.getPath)
      // FLTK's load adds a line at EOF too: a final '\n' gives an empty last line.
      assert(b.size == 4 && b.text(4).contains("") && b.dataCount == 0 && b.data(1).isEmpty,
        s"after load: ${b.size} lines, ${b.dataCount} data")
    finally f.delete()
    val missing = try { b.load("/no/such/file"); false } catch case _: java.io.FileNotFoundException => true
    assert(missing, "load of a missing file must throw")

    fb.load(System.getProperty("java.io.tmpdir", "/tmp"))
    val refused = try { fb.setData(1, "x"); false } catch case _: UnsupportedOperationException => true
    assert(refused, "FileBrowser.setData must be refused")
    fb.clear()
