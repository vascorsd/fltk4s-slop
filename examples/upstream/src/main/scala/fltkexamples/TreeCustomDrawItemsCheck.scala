package fltkexamples

import java.time.{ZoneId, ZoneOffset, ZonedDateTime}

import fltk.*
import harness.Find

/** Checks [[TreeCustomDrawItems]] from outside: the four custom items (two
  * added, two replacing ordinary ones) sit at their paths with their labels;
  * drawn into an SVG, each shows its date and time (local or GMT, read
  * around the drawing); the colors computed for drawing follow FLTK's
  * `drawfgcolor()`/`drawbgcolor()` for selected and unselected items.
  */
object TreeCustomDrawItemsCheck extends harness.Example:
  def source = harness.Source.fltk("examples/tree-custom-draw-items.cxx")
  def run(): Unit = _root_.fltkexamples.TreeCustomDrawItems.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltkexamples.TreeCustomDrawItems as P
    val tree = P.tree
    def labels(path: String) = tree.findItem(path).get.children.map(_.label).toList
    assert(labels("Time Add Item") == List("Local", "GMT"), labels("Time Add Item").toString)
    // the replacing items keep their own labels, not the replaced ones'
    assert(labels("Time Replace Item") == List("Local", "GMT"), labels("Time Replace Item").toString)
    assert(labels("Flintstones") == List("Fred", "Wilma", "Pebbles") && tree.isClose("Superjail"))
    val custom = List("Time Add Item", "Time Replace Item").flatMap(p => tree.findItem(p).get.children)
    assert(custom.forall(_.labelSize == 20))
    assert(tree.selectBox == BoxType.ThinUpBox && tree.selectionColor == Color(0xcceeff00) && !tree.showRoot)

    // what they draw: the date and time lines of each, local, GMT, local, GMT
    def lines(z: ZoneId) = P.dateTime(ZonedDateTime.now(z))
    val before = List(ZoneId.systemDefault(), ZoneOffset.UTC).map(lines)
    val texts = Find.drawnTexts(tree)
    val after = List(ZoneId.systemDefault(), ZoneOffset.UTC).map(lines)
    val shown = texts.filter(t => t.startsWith("Date: ") || t.startsWith("Time: ")).grouped(2).toList
    assert(shown.size == 4, s"drawn: $texts")
    for (s, i) <- shown.zipWithIndex do
      val (b, a) = (before(i % 2), after(i % 2))
      assert(s == List(b._1, b._2) || s == List(a._1, a._2), s"item $i shows $s, expected ${b} or ${a}")

    // the drawing colors (src/Fl_Tree_Item.cxx:839-855)
    val it = custom.head
    assert(P.drawBgColor(tree, it) == tree.color && P.drawFgColor(tree, it) == it.labelFgColor)
    it.select()
    assert(P.drawBgColor(tree, it) == tree.selectionColor &&
      P.drawFgColor(tree, it) == it.labelFgColor.contrast(tree.selectionColor))
    it.deselect()
