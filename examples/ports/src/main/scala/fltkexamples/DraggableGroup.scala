// Ported from FLTK `examples/draggable-group.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/draggable-group.cxx
//   Copyright 2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/draggable-group.cxx: a group whose direct children can be
  * dragged inside its borders with the right mouse button. Draggable groups
  * are nested (a draggable square group inside a draggable group inside the
  * draggable area); a plain Fl_Group, its squares and a button can be dragged
  * too, and clicking a button shows a status message for two seconds.
  *
  * The C++ DraggableGroup subclasses Fl_Group and overrides `handle`; here it
  * is a wrapper around a Group with a `handle` hook that runs before
  * Fl_Group's own handling, which only runs if the hook didn't use the event,
  * as in the C++ override.
  */
object DraggableGroup:
  /** Class with draggable children, derived from Fl_Group.
    *
    * Use this class if you want the user to be able to drag the children
    * of a group inside the borders of the group. DraggableGroup widgets
    * can be nested, but only direct children of the DraggableGroup widget
    * can be dragged.
    *
    * Design decisions:
    *   - Widgets can be dragged with the right mouse button. This was chosen
    *     to avoid conflicts with other mouse button events such as clicking a button.
    *   - The dragged widget is raised to the top within its group for better
    *     visual feedback while dragging by making it the last child of the group.
    *   - The order of widgets is restored when the mouse button is released.
    *     This can result in hiding the widget behind another widget, but this
    *     was chosen to keep the order given by the programmer. If this
    *     is not desired it can be changed easily.
    */
  final class DraggableGroup(x: Int, y: Int, w: Int, h: Int, l: String = "") extends WidgetWrapper[Group]:
    val widget: Group = Group(x, y, w, h, l)
    private val g = widget
    private var xoff, yoff = 0                    // start offsets while dragging
    private var dragIndex  = 0                    // index of dragged child
    private var dragWidget: Widget | Null = null  // dragged child widget

    g.box = BoxType.UpBox
    g.superHandleFirst(false) // the hook first; Fl_Group::handle only if it returns false
    g.handle((_, e) => handle(e))

    /** Raise the dragged widget to the top (last child) of its group.
      *
      * This ensures that the widget is always visible while it is dragged.
      * The original index is saved in 'dragIndex' and restored when the
      * mouse button is released.
      *
      * Since we allow only direct children of the DraggableGroup widget
      * to be dragged the argument 'q' is always a child of 'this'.
      * Note: add(q) first removes the widget from its parent group ('this')
      * and then adds it again as its last child.
      */
    def topLevel(q: Widget): Unit =
      dragIndex = g.find(q) // save the widget's current index
      g.add(q)              // raise to top (make it the last child)

    /** Handle Push, Drag, and Released events.
      *
      * All other events (and these when false is returned) are handled in
      * Fl_Group::handle(). Dragged widgets are limited inside the borders of
      * their parent group.
      */
    def handle(e: Event): Boolean =
      e match
        case Event.Push =>
          if App.eventButton == 3 then // FL_RIGHT_MOUSE
            App.belowMouse match
              case Some(bm) if bm.parent.exists(_.raw == g.raw) =>
                dragWidget = bm
                // save pointer offsets relative to drag_widget's x/y position
                xoff = App.eventX - bm.x
                yoff = App.eventY - bm.y
                topLevel(bm) // raise to top for visible feedback
                g.redraw()
                true
              case _ => false
          else false

        case Event.Drag =>
          dragWidget match
            case null => false
            case dw: Widget =>
              var nX = App.eventX - xoff // new x coordinate
              var nY = App.eventY - yoff // new y coordinate

              // left/right and top/bottom border width (Fl::box_dx/box_dy)
              val bbx = g.box.dx
              val bby = g.box.dy

              // keep the widget inside its parent's borders

              if nX < g.x + bbx then nX = g.x + bbx
              else if nX + dw.w > g.x + g.w - bbx then nX = g.x + g.w - dw.w - bbx

              if nY < g.y + bby then nY = g.y + bby
              else if nY + dw.h > g.y + g.h - bby then nY = g.y + g.h - dw.h - bby

              dw.setPos(nX, nY) // set the new position
              g.redraw()
              true

        case Event.Released =>
          dragWidget match
            case dw: Widget if App.eventButton == 3 =>
              // Optional: restore the original widget order in the group.
              // Remove the next statement (or comment it out) if not desired.
              g.insert(dw, dragIndex)

              g.initSizes() // save widget positions for later resizing
              dragWidget = null
              g.redraw()
              g.parent.foreach(_.redraw())
              true
            case _ => false

        case _ => false

  // clear status message box after timeout
  private def clearStatus(status: Frame): Unit =
    status.label = ""
    status.redraw()

  private var statusTimeout: Timeout | Null = null

  // button callback: display status message for two seconds
  private def buttonCb(w: Widget, status: Frame): Unit =
    status.label = s"button_cb: '${w.label}'.\n"
    status.redraw()
    statusTimeout match // remove any pending timeout
      case t: Timeout => t.cancel()
      case null       => ()
    statusTimeout = App.addTimeout(2.0)(_ => clearStatus(status))

  // tooltips:

  private val ttDrag   = "Drag this DraggableGroup and/or its child groups and squares. " +
                         "Use the right mouse button (MB3) to drag objects."
  private val ttGroup  = "You can drag this Fl_Group, but not its children (squares)."
  private val ttButton = "You can drag this button with the right mouse button " +
                         "and you can click it with the left mouse button."

  // main program:

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(500, 500, "Drag children within their parent group")

    val area = DraggableGroup(0, 0, 500, 400, "Use the right mouse button (MB3)\nto drag objects")
    area.widget.align = Align.Inside
    area.widget.tooltip = ttDrag

    // draggable group inside draggable area
    val dobj = DraggableGroup(5, 5, 140, 140, "DraggableGroup")
    dobj.widget.align = Align.Inside
    val b1 = Frame(25, 25, 20, 20)
    b1.color = Color.Red
    b1.box = BoxType.FlatBox
    val b2 = Frame(105, 105, 20, 20)
    b2.color = Color.Green
    b2.box = BoxType.FlatBox
    dobj.widget.end()
    dobj.widget.tooltip = ttDrag

    // regular group inside draggable area
    val dobj2 = Group(5, 280, 110, 110, "Fl_Group")
    dobj2.box = BoxType.DownBox
    dobj2.align = Align.Inside
    val b3 = Frame(15, 290, 20, 20)
    b3.color = Color.Blue
    b3.box = BoxType.FlatBox
    val b4 = Frame(85, 360, 20, 20)
    b4.color = Color.Yellow
    b4.box = BoxType.FlatBox
    dobj2.end()
    dobj2.tooltip = ttGroup

    // draggable group inside draggable area
    val dobj3 = DraggableGroup(245, 5, 150, 150, "DraggableGroup")
    dobj3.widget.align = Align.Inside
    dobj3.widget.tooltip = ttDrag

    // nested draggable group
    val dobj4 = DraggableGroup(250, 10, 50, 50)
    val b5 = Frame(255, 15, 15, 15)
    b5.color = Color.Black
    b5.box = BoxType.FlatBox
    val b6 = Frame(275, 30, 15, 15)
    b6.color = Color.White
    b6.box = BoxType.FlatBox
    dobj4.widget.end()
    dobj4.widget.tooltip = ttDrag

    dobj3.widget.end()

    val button1 = Button(200, 350, 180, 40, "Fl_Button inside DraggableGroup")
    button1.align = Align.Inside | Align.Wrap
    button1.tooltip = ttButton

    area.widget.end()

    val button2 = Button(200, 410, 180, 40, "Fl_Button outside DraggableGroup")
    button2.align = Align.Inside | Align.Wrap
    button2.tooltip = "This is a normal button and can't be dragged."

    val status = Frame(0, 460, win.w, 40, "Messages ...")
    status.box = BoxType.DownBox

    button1.setCallback(w => buttonCb(w, status))
    button2.setCallback(w => buttonCb(w, status))

    win.end()
    win.resizable(win)
    win.show()

    App.run()
