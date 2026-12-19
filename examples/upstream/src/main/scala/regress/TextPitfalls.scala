package regress

import scala.scalanative.unsafe.*

import fltk.*

/** Undo/redo on a fresh editor and buffer: nothing to undo. (cfltk passes a
  * null cursor pointer to `Fl_Text_Buffer::undo`; FLTK must cope.)
  */
object UndoFreshEditor extends harness.Example:
  def source = harness.Source.regression(
    "undo on a fresh editor",
    harness.Ref("go-fltk #92: Ctrl+Z on a fresh editor crashed", "https://github.com/pwiecz/go-fltk/issues/92"),
    harness.Ref("cfltk Fl_Text_Buffer_undo passes a null cursor", harness.Project.Cfltk.url("src/cfl_text.cpp#L397-L401")),
  )

  private var ed: TextEditor = null
  private var buf: TextBuffer = null

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "undo")
    ed = TextEditor(0, 0, 300, 200)
    buf = TextBuffer()
    ed.setBuffer(buf)
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    assert(!buf.canUndo, "a fresh buffer has something to undo")
    assert(!buf.undo(), "nothing to undo")
    ed.undo()
    ed.redo()
    assert(buf.text == "")
    // and once there is something
    buf.text = "abc"
    buf.append("def")
    buf.undo()
    assert(buf.text == "abc", s"after undo: '${buf.text}'")
    // an editor without a buffer: our kf_* require one instead of crashing
    val bare = TextEditor(0, 0, 10, 10)
    try { bare.undo(); throw AssertionError("undo without a buffer didn't throw") }
    catch case _: IllegalStateException => ()
    bare.delete()

@extern private object Rusage:
  def getrusage(who: CInt, r: Ptr[Byte]): CInt = extern

/** `Fl_Text_Buffer::text()` returns a malloc'd copy each call: we copy it
  * into a String and free it. Without the free, 400 reads (`text` and
  * `textRange`) of a 1 MB buffer leak 400 MB, which the max RSS check catches. Also: the String stays
  * valid after the buffer changes (it isn't a view).
  */
object TextBufferTextFreed extends harness.Example:
  def source = harness.Source.regression(
    "text buffer text() copied and freed",
    harness.Ref("FLTK Fl_Text_Buffer::text() returns a malloc'd copy", harness.Project.Fltk.url("src/Fl_Text_Buffer.cxx#L261-L262")),
    harness.Ref("cfltk Fl_Text_Buffer_text passes it through", harness.Project.Cfltk.url("src/cfl_text.cpp#L345-L348")),
    harness.Ref("cfltk Fl_free_str", harness.Project.Cfltk.url("src/cfl_term.cpp#L922-L924")),
    harness.Ref("zfltk text(): never freed", harness.Project.Zfltk.url("src/text.zig#L57-L59")),
    harness.Ref("go-fltk Text(): copied and freed", harness.Project.GoFltk.url("text.go#L167-L178")),
    harness.Ref("our owned-string helper", "modules/fltk-core/src/main/scala/fltk/NativeStrings.scala"),
  )

  private var buf: TextBuffer = null

  private def maxRssMb: Long = Zone {
    val ru = alloc[Byte](256) // struct rusage: 2 timevals, then long ru_maxrss
    Rusage.getrusage(0, ru) // RUSAGE_SELF
    val v = (ru + 32).asInstanceOf[Ptr[Long]](0) // bytes on macOS, KiB on Linux
    if scala.util.Properties.isMac then v >> 20 else v >> 10
  }

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "text freed")
    val d = TextDisplay(0, 0, 300, 200)
    buf = TextBuffer("x" * (1 << 20))
    d.setBuffer(buf)
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val first = buf.text
    val before = maxRssMb
    var total = 0L
    for _ <- 1 to 200 do total += buf.text.length + buf.textRange(0, 1 << 20).get.length
    val grown = maxRssMb - before
    assert(total == 400L * (1 << 20))
    assert(grown < 150, s"max RSS grew by $grown MB: text() copies leak")
    buf.text = "changed"
    assert(first.length == (1 << 20) && first.forall(_ == 'x'), "the copy is independent of the buffer")

/** A buffer must outlive the displays using it (as in fltk-rs): closing one
  * that's still shown throws, instead of leaving the display with a dangling
  * pointer. Once detached (or the display is gone) it can be closed.
  */
object CloseAttachedBuffer extends harness.Example:
  def source = harness.Source.regression(
    "closing a text buffer still used by a display",
    harness.Ref("fltk-rs TextBuffer::delete: must not be deleted while a display needs it", harness.Project.FltkRs.url("fltk/src/text.rs#L96-L111")),
    harness.Ref("go-fltk SetBuffer keeps no reference to the buffer", harness.Project.GoFltk.url("text.go#L298-L300")),
    harness.Ref("our TextBuffer ownership check", "modules/fltk-core/src/main/scala/fltk/TextBuffer.scala"),
  )

  private var d: TextDisplay = null

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "buffer ownership")
    d = TextDisplay(0, 0, 300, 200)
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val b = TextBuffer("hello")
    val reg = b.addModifyCallback((_, _, _, _, _) => ())
    d.setBuffer(b)
    try { b.close(); throw AssertionError("close of an attached buffer didn't throw") }
    catch case _: IllegalStateException => ()
    assert(d.buffer.map(_.text).contains("hello"))
    d.setBuffer(None)
    val cbs = TextBuffer.liveCallbacks
    b.close()
    assert(TextBuffer.liveCallbacks == cbs - 1, "its callbacks are freed")
    val _ = reg
    // deleting the display also releases it
    val b2 = TextBuffer("x")
    d.setBuffer(b2)
    d.parent.foreach(_.remove(d))
    d.delete()
    b2.close()
