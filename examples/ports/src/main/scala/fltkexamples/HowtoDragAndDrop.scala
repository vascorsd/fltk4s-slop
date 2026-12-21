// Ported from FLTK `examples/howto-drag-and-drop.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-drag-and-drop.cxx
//   Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/howto-drag-and-drop.cxx: drag from the red box in the
  * "Sender" window to the green box in the "Receiver" window; the receiver
  * shows each drag-and-drop event in its label, takes the dropped text as
  * its label and shows it in a message. Text dragged from other programs
  * works too.
  *
  * Pressing the sender puts "It works!" in FLTK's selection buffer
  * (`Fl::copy(..., 0)`; the X11 or Wayland primary selection on Linux, not
  * the system clipboard on macOS) and starts the drag.
  */
object HowtoDragAndDrop:
  // SIMPLE SENDER CLASS
  final class Sender(x: Int, y: Int, w: Int, h: Int):
    val box = Frame(x, y, w, h, "")
    box.box = BoxType.FlatBox
    box.color = Color(9)
    box.label = "Drag\nfrom\nhere.."
    // Sender event handler (the base Fl_Box::handle runs first; the results are OR-ed)
    box.handle { (_, event) =>
      event match
        case Event.Push => // do 'copy/dnd' when someone clicks on box
          val msg = "It works!"
          App.copy2(msg) // Fl::copy(msg, len, 0)
          App.dnd()
          true
        case _ => false
    }

  // SIMPLE RECEIVER CLASS
  final class Receiver(x: Int, y: Int, w: Int, h: Int):
    val box = Frame(x, y, w, h, "")
    box.box = BoxType.FlatBox
    box.color = Color(10)
    box.label = "..to\nhere"
    private var dndInside = false
    private var dndText: Option[String] = None

    // Receiver event handler
    box.handle { (_, event) =>
      event match
        case Event.DndEnter => // return(1) for this event to 'accept' dnd
          box.label = "ENTER"  // visible only if you stop the mouse at the widget's border
          System.err.println("FL_DND_ENTER")
          dndInside = true     // status: inside the widget, accept drop
          true
        case Event.DndDrag =>  // return(1) for this event to 'accept' dnd
          box.label = "drop\nhere"
          System.err.println("FL_DND_DRAG")
          true
        case Event.DndRelease => // return(1) for this event to 'accept' the payload (drop)
          System.err.println("FL_DND_RELEASE")
          if dndInside then
            box.label = "RELEASE"
            true               // return(1) and expect FL_PASTE event to follow
          else
            box.label = "DND\nREJECTED!"
            false              // return(0) to reject the DND payload (drop)
        case Event.Paste =>    // handle actual drop (paste) operation
          pasted(App.eventText)
          true
        case Event.DndLeave => // not strictly necessary to return(1) for this event
          box.label = "..to\nhere" // reset label
          System.err.println("FL_DND_LEAVE")
          dndInside = false    // status: mouse is outside, don't accept drop
          true                 // return(1) anyway..
        case _ => false
    }

    /** The FL_PASTE case, given `Fl::event_text()`. */
    def pasted(text: String): Unit =
      System.err.println("FL_PASTE")
      box.label = text
      System.err.println(s"Pasted '$text'")

      // Don't pop up dialog windows in FL_DND_* or FL_PASTE event handling
      // resulting from DND operations. This may hang or even crash the
      // application on *some* platforms. Use a short timer to delay the
      // message display after the event processing is completed.
      dndText = Option.when(text.nonEmpty)(text)
      if dndText.isDefined then
        val _ = App.addTimeout(0.001)(_ => dndCb()) // delay message popup

    // dnd (FL_PASTE) popup method
    private def dndCb(): Unit =
      dndText.foreach { t =>
        Dialog.message(t)
        dndText = None
      }

  var sender: Sender     = null
  var receiver: Receiver = null

  def main(args: Array[String]): Unit =
    // Create sender window and widget
    val winA = Window(0, 0, 200, 100, "Sender")
    sender = Sender(0, 0, 100, 100)
    winA.end()
    winA.show()
    // Create receiver window and widget
    val winB = Window(400, 0, 200, 100, "Receiver")
    receiver = Receiver(100, 0, 100, 100)
    winB.end()
    winB.show()
    App.run()
