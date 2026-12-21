// Ported from FLTK `examples/tree-custom-draw-items.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-custom-draw-items.cxx
//   Copyright 2013 Greg Ercolano. Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import java.time.{ZoneId, ZoneOffset, ZonedDateTime}

import fltk.*

/** FLTK examples/tree-custom-draw-items.cxx: tree items that draw their own
  * content: a label, three coloured boxes and the date and time (local or
  * GMT), kept current by a timer. Two are added as custom items, two
  * replace ordinary items.
  *
  * The C++ derives from `Fl_Tree_Item` and overrides `draw_item_content`;
  * cfltk's items made with `TreeItem(tree, label)` take a callback instead,
  * which cfltk runs after FLTK's own `draw_item_content` (cfl_tree.cpp).
  * `drawfgcolor()` and `drawbgcolor()` are protected and not in cfltk: they
  * are computed here the way src/Fl_Tree_Item.cxx:839-855 does.
  * `Fl_Scheme_Choice` is rebuilt from a Choice ([[fltktest.FlSchemeChoice]]).
  */
object TreeCustomDrawItems:
  // DERIVE CUSTOM CLASS FROM Fl_Tree_Item TO IMPLEMENT SHOWING THE TIME OF DAY
  //     This demonstrates that item content can be dynamic and highly customized.
  //
  /** `Fl_Tree_Item::drawfgcolor()` (src/Fl_Tree_Item.cxx:839-843). */
  def drawFgColor(tree: Tree, it: TreeItem): Color =
    if it.isSelected then it.labelFgColor.contrast(tree.selectionColor)
    else if it.isActive && tree.activeR then it.labelFgColor
    else it.labelFgColor.inactive

  /** `Fl_Tree_Item::drawbgcolor()` (src/Fl_Tree_Item.cxx:849-855). */
  def drawBgColor(tree: Tree, it: TreeItem): Color =
    val unspecified = Color(0xffffffff)
    if it.isSelected then
      if it.isActive && tree.activeR then tree.selectionColor else tree.selectionColor.inactive
    else if it.labelBgColor == unspecified then tree.color
    else it.labelBgColor

  /** `GetTimeStruct()`: the time now, local or GMT. */
  def timeNow(timeFormat: String): ZonedDateTime =
    if timeFormat == "GMT" then ZonedDateTime.now(ZoneOffset.UTC) else ZonedDateTime.now(ZoneId.systemDefault())

  /** The two lines `draw_item_content` shows. */
  def dateTime(tm: ZonedDateTime): (String, String) =
    (f"Date: ${tm.getMonthValue}%02d/${tm.getDayOfMonth}%02d/${tm.getYear % 100}%02d",
     f"Time: ${tm.getHour}%02d:${tm.getMinute}%02d:${tm.getSecond}%02d")

  /** `new MyTimeItem(tree, time_format)`. */
  def myTimeItem(tree: Tree, timeFormat: String): TreeItem =
    val item = TreeItem(tree, timeFormat)
    // Handle custom drawing of the item
    //    Fl_Tree has already handled drawing everything to the left
    //    of the label area, including any 'user icon', collapse buttons,
    //    connector lines, etc.
    //
    //    All we're responsible for is drawing the 'label' area of the item
    //    and it's background. Fl_Tree gives us a hint as to what the
    //    foreground and background colors should be via the fg/bg parameters,
    //    and whether we're supposed to render anything or not.
    //
    //    The only other thing we must do is return the maximum X position
    //    of scrollable content, i.e. the right most X position of content
    //    that we want the user to be able to use the horizontal scrollbar
    //    to reach.
    //
    item.drawItemContent { (it, render) =>
      val fg = drawFgColor(tree, it)
      val bg = drawBgColor(tree, it)
      //    Show the date and time as two small strings
      //    one on top of the other in a single item.
      //
      // Our item's label dimensions
      var x = it.labelX
      val (y, w, h) = (it.labelY, it.labelW, it.labelH)
      // Render background
      if render then
        if it.isSelected then // Selected? Use selectbox() style
          Draw.drawBox(tree.selectBox, x, y, w, h, bg)
        else // Not Selected? use plain filled rectangle
          Draw.setDrawColor(bg); Draw.rectf(x, y, w, h)
      // Render the label
      val dx = tree.selectBox.dx + 1
      val dw = tree.selectBox.dw + 2
      val label = it.label
      if render then
        Draw.setDrawColor(fg)
        if label.nonEmpty then Draw.drawTextBox(label, x + dx, y, w - dw, h, Align.Left)
      var lw = 0
      if label.nonEmpty then lw = Draw.measure(label)._1
      x += lw + 8
      // Draw some red/grn/blu boxes
      if render then
        Draw.setDrawColor(Color.Red);   Draw.rectf(x + 0, y + 2, 10, h - 4)
        Draw.setDrawColor(Color.Green); Draw.rectf(x + 10, y + 2, 10, h - 4)
        Draw.setDrawColor(Color.Blue);  Draw.rectf(x + 20, y + 2, 10, h - 4)
      x += 35
      // Render the date and time, one over the other
      Draw.setFont(it.labelFont, 8) // small font
      Draw.setDrawColor(fg)
      val (date, time) = dateTime(timeNow(timeFormat))
      lw = Draw.measure(date)._1 // get box around text (including white space)
      if render then Draw.drawTextBox(date, x, y + 4, w, h, Align.Left | Align.Top)
      if render then Draw.drawTextBox(time, x, y + h / 2, w, h / 2, Align.Left | Align.Top)
      val lw2 = Draw.measure(time)._1
      x += math.max(lw, lw2)
      x // return right most edge of what we've rendered
    }
    item

  var tree: Tree = null

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk) // default scheme ("gtk+")
    val win = DoubleWindow(350, 450, "Tree Custom Draw Items")
    win.begin()
    locally {
      // Create the tree
      tree = Tree(0, 0, win.w, win.h - 50)
      tree.showRoot = false                // don't show root of tree
      tree.selectMode = TreeSelect.Multi   // multiselect

      // Add some items
      tree.add("Flintstones/Fred")
      tree.add("Flintstones/Wilma")
      tree.add("Flintstones/Pebbles")
      locally {
        var myitem = myTimeItem(tree, "Local") // create custom item
        myitem.labelSize = 20
        tree.addItem("Time Add Item/Local", myitem)

        myitem = myTimeItem(tree, "GMT") // create custom item
        myitem.labelSize = 20
        tree.addItem("Time Add Item/GMT", myitem)
      }
      // 'Replace' approach
      locally {
        var item = tree.add("Time Replace Item/Local Time").get
        // Replace the 'Local' item with our own
        var myitem = myTimeItem(tree, "Local") // create custom item
        myitem.labelSize = 20
        item.replace(myitem) // replace normal item with custom

        item = tree.add("Time Replace Item/GMT Time").get
        // Replace the 'GMT' item with our own
        myitem = myTimeItem(tree, "GMT") // create custom item
        myitem.labelSize = 20
        item.replace(myitem) // replace normal item with custom
      }
      tree.add("Superjail/Warden")
      tree.add("Superjail/Jared")
      tree.add("Superjail/Alice")
      tree.add("Superjail/Jailbot")

      tree.showSelf()

      // Start with some items closed
      tree.close("Superjail")

      // Optional: set a "special" selection color (light blue)
      tree.selectionColor = Color(0xcceeff00)

      // Optional: set a "special" box type for the selection box
      tree.selectBox = BoxType.ThinUpBox

      // Create the scheme choice box
      fltktest.FlSchemeChoice((win.w - 130) / 2, win.h - 40, 130, 30, "Scheme: ")

      // Set up a timer to keep time in tree updated
      App.repeat(0.2)(_ => tree.redraw()) // keeps time updated
    }
    win.end()
    win.resizable(tree)
    win.sizeRange(300, 350)
    win.show()
    App.run()
