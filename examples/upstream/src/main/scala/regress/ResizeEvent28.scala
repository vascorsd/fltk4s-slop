package regress

import fltk.*

/** Regression: cfltk sends event 28 to a top-level window whenever it is
  * resized (cfl_widget.hpp: `Fl::handle(28, top_window())`); FLTK's enum ends
  * at 27. zfltk crashed converting it. Our handlers must get it as a plain
  * `Event(28)`, and everything that names events must cope.
  */
object ResizeEvent28 extends harness.Example:
  def source = harness.Source.regression(
    "event 28 on window resize",
    harness.Ref("cfltk resize() sends Fl::handle(28, top_window())", harness.Project.Cfltk.url("include/cfltk/cfl_widget.hpp#L58-L65")),
    harness.Ref("zfltk Event.FILLER for event 28", harness.Project.Zfltk.url("src/enums.zig#L328-L330")),
  )

  private var win: Window = null
  private var seen: List[Event] = Nil
  private var handlerSeen: List[Event] = Nil
  private val handler: Event => Boolean = e => { handlerSeen ::= e; false }

  def run(): Unit =
    win = Window(300, 200, "event 28")
    win.end()
    win.handle { (_, e) => seen ::= e; false }
    win.show()
    App.addHandler(handler)
    App.run()

  override def selfTest(): Unit =
    seen = Nil
    win.resize(win.x, win.y, 320, 220)
    val e28 = seen.filter(_.code == 28)
    assert(e28.nonEmpty, s"no event 28 on resize (got ${seen.map(_.code)})")
    assert(e28.head.name.nonEmpty) // naming an unknown event must not throw
    assert(win.w == 320 && win.h == 220)
    // Unknown and custom event numbers both reach handlers unchanged.
    seen = Nil
    App.handle(Event(28), win)
    App.handle(Event(1234), win)
    assert(seen.map(_.code).reverse == List(28, 1234), s"got ${seen.map(_.code)}")
    // The window doesn't use them, so FLTK hands them to the global handlers
    // too (where zfltk crashed converting 28).
    assert(handlerSeen.map(_.code).contains(28) && handlerSeen.map(_.code).contains(1234),
      s"global handler got ${handlerSeen.map(_.code)}")
    App.removeHandler(handler)
