// Ported from FLTK `examples/draggable-group.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/draggable-group.cxx
//   Copyright 2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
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
  * as in the C++ override. The hook takes the event position, button and the
  * widget below the mouse as parameters, so selfTest can drag without a real
  * mouse.
  */
object DraggableGroup extends harness.Example:
  def source = harness.Source.fltk("examples/draggable-group.cxx")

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
    var xoff, yoff = 0                    // start offsets while dragging
    var dragIndex  = 0                    // index of dragged child
    var dragWidget: Widget | Null = null  // dragged child widget

    g.box = BoxType.UpBox
    g.superHandleFirst(false) // the hook first; Fl_Group::handle only if it returns false
    g.handle((_, e) => handle(e, App.eventX, App.eventY, App.eventButton, App.belowMouse))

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
    def handle(e: Event, eventX: Int, eventY: Int, button: Int, belowMouse: Option[Widget]): Boolean =
      e match
        case Event.Push =>
          if button == 3 then // FL_RIGHT_MOUSE
            belowMouse match
              case Some(bm) if bm.parent.exists(_.raw == g.raw) =>
                dragWidget = bm
                // save pointer offsets relative to drag_widget's x/y position
                xoff = eventX - bm.x
                yoff = eventY - bm.y
                topLevel(bm) // raise to top for visible feedback
                g.redraw()
                true
              case _ => false
          else false

        case Event.Drag =>
          dragWidget match
            case null => false
            case dw: Widget =>
              var nX = eventX - xoff // new x coordinate
              var nY = eventY - yoff // new y coordinate

              // left/right and top/bottom border width (Fl::box_dx/box_dy: not in fltk-core)
              val bbx = fltk.sys.fl.Fl_box_dx(g.box.code)
              val bby = fltk.sys.fl.Fl_box_dy(g.box.code)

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
            case dw: Widget if button == 3 =>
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

  // for selfTest
  private var area, dobj, dobj3, dobj4: DraggableGroup = null
  private var dobj2: Group                             = null
  private var b1, b2, b3, b5: Frame                    = null
  private var button1, button2: Button                 = null
  private var status: Frame                            = null

  // main program:

  def run(): Unit =
    val win = DoubleWindow(500, 500, "Drag children within their parent group")

    area = DraggableGroup(0, 0, 500, 400, "Use the right mouse button (MB3)\nto drag objects")
    area.widget.align = Align.Inside
    area.widget.tooltip = ttDrag

    // draggable group inside draggable area
    dobj = DraggableGroup(5, 5, 140, 140, "DraggableGroup")
    dobj.widget.align = Align.Inside
    b1 = Frame(25, 25, 20, 20)
    b1.color = Color.Red
    b1.box = BoxType.FlatBox
    b2 = Frame(105, 105, 20, 20)
    b2.color = Color.Green
    b2.box = BoxType.FlatBox
    dobj.widget.end()
    dobj.widget.tooltip = ttDrag

    // regular group inside draggable area
    dobj2 = Group(5, 280, 110, 110, "Fl_Group")
    dobj2.box = BoxType.DownBox
    dobj2.align = Align.Inside
    b3 = Frame(15, 290, 20, 20)
    b3.color = Color.Blue
    b3.box = BoxType.FlatBox
    val b4 = Frame(85, 360, 20, 20)
    b4.color = Color.Yellow
    b4.box = BoxType.FlatBox
    dobj2.end()
    dobj2.tooltip = ttGroup

    // draggable group inside draggable area
    dobj3 = DraggableGroup(245, 5, 150, 150, "DraggableGroup")
    dobj3.widget.align = Align.Inside
    dobj3.widget.tooltip = ttDrag

    // nested draggable group
    dobj4 = DraggableGroup(250, 10, 50, 50)
    b5 = Frame(255, 15, 15, 15)
    b5.color = Color.Black
    b5.box = BoxType.FlatBox
    val b6 = Frame(275, 30, 15, 15)
    b6.color = Color.White
    b6.box = BoxType.FlatBox
    dobj4.widget.end()
    dobj4.widget.tooltip = ttDrag

    dobj3.widget.end()

    button1 = Button(200, 350, 180, 40, "Fl_Button inside DraggableGroup")
    button1.align = Align.Inside | Align.Wrap
    button1.tooltip = ttButton

    area.widget.end()

    button2 = Button(200, 410, 180, 40, "Fl_Button outside DraggableGroup")
    button2.align = Align.Inside | Align.Wrap
    button2.tooltip = "This is a normal button and can't be dragged."

    status = Frame(0, 460, win.w, 40, "Messages ...")
    status.box = BoxType.DownBox

    button1.setCallback(w => buttonCb(w, status))
    button2.setCallback(w => buttonCb(w, status))

    win.end()
    win.resizable(win)
    win.show()

    App.run()

  override def selfTest(): Unit =
    def pos(w: Widget) = (w.x, w.y)
    val d   = dobj.widget
    val bbx = fltk.sys.fl.Fl_box_dx(BoxType.UpBox.code)
    val bby = fltk.sys.fl.Fl_box_dy(BoxType.UpBox.code)
    assert(d.find(b1) == 0 && d.childCount == 2)
    // right-press on the red square in dobj (offset 5,5): it's raised to the top
    assert(dobj.handle(Event.Push, 30, 30, 3, Some(b1)))
    assert(d.find(b1) == 1 && (dobj.xoff, dobj.yoff) == (5, 5) && dobj.dragIndex == 0, s"raised to ${d.find(b1)}")
    // drag it
    assert(dobj.handle(Event.Drag, 60, 70, 3, None))
    assert(pos(b1) == (55, 65), s"b1 at ${pos(b1)}")
    // dragged too far: kept inside dobj's borders
    assert(dobj.handle(Event.Drag, 1000, -50, 3, None))
    assert(pos(b1) == (5 + 140 - 20 - bbx, 5 + bby), s"b1 clamped at ${pos(b1)}")
    assert(dobj.handle(Event.Drag, -1000, 1000, 3, None))
    assert(pos(b1) == (5 + bbx, 5 + 140 - 20 - bby), s"b1 clamped at ${pos(b1)}")
    // release: the order is restored
    assert(dobj.handle(Event.Released, 0, 0, 3, None))
    assert(d.find(b1) == 0 && dobj.dragWidget == null)
    // a drag without a press isn't used
    assert(!dobj.handle(Event.Drag, 10, 10, 3, None))
    // left button, or a widget that isn't a direct child: not dragged
    assert(!dobj.handle(Event.Push, 30, 30, 1, Some(b1)))
    assert(!area.handle(Event.Push, 30, 30, 3, Some(b1)))   // b1 belongs to dobj
    assert(!area.handle(Event.Push, 20, 300, 3, Some(b3)))  // b3 belongs to the plain Fl_Group
    assert(!dobj3.handle(Event.Push, 260, 20, 3, Some(b5))) // b5 belongs to the nested dobj4
    assert(area.dragWidget == null && dobj3.dragWidget == null)
    // drag the plain group in the area: its squares move with it
    val b3At = pos(b3)
    assert(area.handle(Event.Push, 10, 285, 3, Some(dobj2)))
    assert(area.widget.find(dobj2) == area.widget.childCount - 1)
    assert(area.handle(Event.Drag, 110, 185, 3, None))
    assert(pos(dobj2) == (105, 180) && pos(b3) == (b3At._1 + 100, b3At._2 - 100), s"dobj2 at ${pos(dobj2)}, b3 at ${pos(b3)}")
    assert(area.handle(Event.Released, 110, 185, 3, None))
    assert(area.widget.find(dobj2) == 1, s"dobj2 back at ${area.widget.find(dobj2)}")
    // and back
    assert(area.handle(Event.Push, 110, 185, 3, Some(dobj2)) && area.handle(Event.Drag, 10, 285, 3, None))
    assert(area.handle(Event.Released, 10, 285, 3, None))
    assert(pos(dobj2) == (5, 280) && pos(b3) == b3At)
    // move the red square back where it was
    assert(dobj.handle(Event.Push, b1.x + 1, b1.y + 1, 3, Some(b1)) && dobj.handle(Event.Drag, 26, 26, 3, None))
    assert(dobj.handle(Event.Released, 26, 26, 3, None) && pos(b1) == (25, 25), s"b1 at ${pos(b1)}")
    // the buttons show a message, cleared by a single 2 s timeout
    button1.doCallback()
    assert(status.label == "button_cb: 'Fl_Button inside DraggableGroup'.\n", s"status '${status.label}'")
    val first = statusTimeout.nn
    button2.doCallback()
    assert(status.label == "button_cb: 'Fl_Button outside DraggableGroup'.\n", s"status '${status.label}'")
    assert(!first.active && statusTimeout.nn.active)
    assert(button1.parent.exists(_.raw == area.widget.raw) && button2.parent.exists(_.raw != area.widget.raw))
