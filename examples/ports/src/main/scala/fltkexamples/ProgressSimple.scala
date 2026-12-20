// Ported from FLTK `examples/progress-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/progress-simple.cxx
//   Copyright 2005,2012 Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/progress-simple.cxx: pressing the button runs a "long
  * computation" inside its callback, keeping the UI alive with `App.check()`
  * while a progress bar, added to the window for the duration, counts to
  * 100%; then the bar is removed and deleted.
  *
  * `App.check()` inside a callback handles other events, so the button's
  * callback could run again inside itself: that is safe here only because
  * the button is deactivated first. For real work, compute on a worker thread
  * and send the progress to the GUI with `App.execute` (docs/manual/
  * tutorial-timers-threads.md, "Doing work on another thread").
  */
object ProgressSimple:
  // Button callback
  private def buttCb(butt: Button, w: Window): Unit =
    // Deactivate the button
    butt.deactivate()                       // prevent button from being pressed again
    App.check()                             // give fltk some cpu to gray out button
    // Make the progress bar
    w.begin()                               // add progress bar to it..
    val progress = Progress(10, 50, 200, 30)
    progress.minimum = 0                    // set progress range to be 0.0 ~ 1.0
    progress.maximum = 1
    progress.color = Color(0x88888800)      // background color
    progress.selectionColor = Color(0x4444ff00) // progress bar color
    progress.labelColor = Color.White       // percent text color
    w.end()                                 // end adding to window
    // Computation loop..
    for t <- 1 to 500 do
      progress.value = t / 500.0            // update progress bar with 0.0 ~ 1.0 value
      val percent = s"${((t / 500.0) * 100.0).toInt}%"
      progress.label = percent              // update progress bar's label
      App.check()                           // give fltk some cpu to update the screen
      Thread.sleep(1)                       // 'your stuff' that's compute intensive
    // Cleanup
    w.remove(progress)                      // remove progress bar from window
    progress.delete()                       // deallocate it
    butt.activate()                         // reactivate button
    w.redraw()                              // tell window to redraw now that progress removed

  def main(args: Array[String]): Unit =
    val win = Window(220, 90, "")
    val butt = Button(10, 10, 100, 25, "Press")
    butt.setCallback(b => buttCb(b, win))
    win.end()
    win.resizable(win)
    win.show()
    App.run()
