package fltkexamples

import scala.collection.mutable.ListBuffer

import fltk.*
import harness.Find

/** Checks [[HowtoMenuWithImages]] from outside: the menu bar, the popup and
  * the choice hold the same items: File's with an icon and a text (multi
  * labels), Edit's with a text, Images' with an icon only (image labels).
  * Each item's callback shows its message (read and closed by a timer);
  * Quit hides the window.
  *
  * Items are reached by index, not by path: an image or multi label's
  * `text` is the label object, not a string, and FLTK's `find_index` would
  * read it as one (src/Fl_Menu_.cxx, `find_index`).
  */
object HowtoMenuWithImagesCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-menu-with-images.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoMenuWithImages.main(Array.empty)

  override def selfTest(): Unit =
    val win = Find.window
    val menus: List[MenuExt] = List(Find.all[MenuBar].head, Find.all[MenuButton].head, Find.all[Choice].head)
    // File, New, Open, Quit, end, Edit, Copy, Paste, end, Images, One, Two, Three, end, end
    val (multi, text, image) = (List(1, 2, 3), List(6, 7), List(10, 11, 12))
    for menu <- menus do
      assert(menu.size == 15, s"${menu.size} items")
      def item(i: Int) = menu.at(i).get
      assert(List(0, 5, 9).map(item(_).label) == List(Some("File"), Some("Edit"), Some("Images")))
      assert(multi.forall(item(_).labelType == LabelType.Multi), multi.map(item(_).labelType.name).toString)
      assert(text.map(item(_).label) == List(Some("Copy"), Some("Paste")) && text.forall(item(_).labelType == LabelType.Normal))
      assert(image.forall(item(_).labelType == LabelType.Image), image.map(item(_).labelType.name).toString)
      assert(menu.mode(2).has(MenuFlag.MenuDivider), "no divider after Open")
    // an image label measures as its image: 13x11, and 40x30 after
    // MenuItem.setImage with a bigger one
    val two = menus(2).at(11).get
    assert(two.measure._1 >= 13 && two.measure._1 < 40, two.measure.toString)
    scala.util.Using.resource(Pixmap(Seq("40 30 1 1", ". c #ff0000") ++ Seq.fill(30)("." * 40)))(two.setImage)
    assert(two.measure._1 >= 40 && two.measure._2 >= 30, two.measure.toString)
    assert(Find.all[MenuButton].head.popupType == MenuButtonType.Popup3)
    assert(Find.all[Choice].head.value == 1)

    // the callbacks: a message for each, read and closed by a timer
    val seen = ListBuffer.empty[String]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.child(0).map(_.label).getOrElse("")
        w.hide()
      }
    }
    try
      val bar = menus.head
      for i <- List(1, 2, 6, 7, 10, 11, 12) do bar.at(i).get.doCallback(bar)
      assert(seen.toList == List("New", "Open", "Copy", "Paste", "One", "Two", "Three").map(n => s"'$n' would happen here"),
        seen.toString)
    finally closer.cancel()
    val popup = menus(1)
    popup.at(3).get.doCallback(popup) // Quit
    assert(!win.shown, "Quit left the window shown")
    win.show() // for the screenshot
