// Ported from cfltk `examples/cthreads.cpp`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/cthreads.cpp
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/ports/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** cfltk examples/cthreads.cpp (and its C++ twin threads.cpp): worker
  * threads change a label under FLTK's lock, then wake the GUI.
  *
  * Scala Native note: `Fl_lock` is bound `@blocking`, so a worker waiting for
  * the lock doesn't stall the GC. Always take it explicitly around FLTK calls
  * on other threads: cfltk functions also lock internally, without that
  * annotation (the lock is recursive, so with it held they never wait).
  */
object CThreads:
  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
    val bx = data.asInstanceOf[Ptr[Fl_Box]]
    val writer = Thread(() =>
      for i <- 0 until 1000 do
        Thread.sleep(10)
        fl.Fl_lock()
        Zone(frame.Fl_Box_set_label(bx, toCString(s"Hello $i")))
        fl.Fl_awake()
        fl.Fl_unlock()
    )
    writer.setDaemon(true)
    writer.start()
    val reader = Thread(() =>
      while true do
        Thread.sleep(1000)
        fl.Fl_lock()
        println(fromCString(frame.Fl_Box_label(bx)))
        fl.Fl_awake()
        fl.Fl_unlock()
    )
    reader.setDaemon(true)
    reader.start()
  }

  def main(args: Array[String]): Unit =
    fl.Fl_lock()
    val win = window.Fl_Window_new(100, 100, 400, 300, c"")
    val box = frame.Fl_Box_new(0, 0, 400, 200, c"Hello")
    val but = button.Fl_Button_new(160, 210, 80, 40, c"Click")
    window.Fl_Window_end(win)
    window.Fl_Window_show(win)
    button.Fl_Button_set_callback(but, cb, box.asInstanceOf[Ptr[Byte]])
    fl.Fl_run()
