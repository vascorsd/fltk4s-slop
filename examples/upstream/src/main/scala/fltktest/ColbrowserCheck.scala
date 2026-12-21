package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Colbrowser]] from outside: the browser lists `rgb.txt` without
  * its comment line and without consecutive repeats of a color; picking a
  * line sets the sliders and the sample color; moving a slider selects the
  * nearest color (weighted squared distance, the first of equals) and scrolls
  * only when it is out of view; the database button loads another file (the
  * browser isn't cleared, as in the original) or alerts.
  */
object ColbrowserCheck extends harness.Example:
  def source = harness.Source.fltk("test/colbrowser.cxx")
  def run(): Unit = _root_.fltktest.Colbrowser.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.Colbrowser as P
    val browser = Find.all[HoldBrowser].head
    val Seq(rs, gs, bs) = Find.all[ValueSlider].sortBy(_.x): @unchecked
    val db      = Find.all[Button].find(_.y == 50).get
    val sample  = Color(16 + 3) // FL_FREE_COL4
    def sliders = (rs.value.toInt, gs.value.toInt, bs.value.toInt)
    def top(): Int = { App.flush(); browser.topLine } // topline() moves when drawn (FINDINGS 7.6)

    // the database, read here independently: skip the "!" line, keep the first of repeats
    val Line = raw"\s*(\d+)\s+(\d+)\s+(\d+)\s+(.*)".r
    val entries = mutable.ArrayBuffer.empty[(Int, Int, Int, String)]
    for case Line(r, g, b, name) <- java.nio.file.Files.readAllLines(java.nio.file.Paths.get(harness.Assets("rgb.txt"))).toArray.map(_.toString) do
      val e = (r.toInt, g.toInt, b.toInt, name.replace(" ", ""))
      if entries.isEmpty || entries.last.take(3) != e.take(3) then entries += e
    val expected = entries.map((r, g, b, n) => f"($r%3d $g%3d $b%3d) $n").toList
    assert(entries.size > 400 && entries.size < 700, s"${entries.size} entries")
    assert(browser.size == expected.size && (1 to browser.size).forall(i => browser.text(i).contains(expected(i - 1))),
      s"browser ${browser.size} lines, expected ${expected.size}: ${(1 to browser.size).find(i => !browser.text(i).contains(expected(i - 1)))}")
    assert(!expected.exists(_.contains("GhostWhite")) && expected.exists(_.endsWith(" ghostwhite")), "repeats dropped")

    // at the start: the first entry, its color, the file's name
    assert(browser.value == 1 && sliders == (255, 250, 250) && sample.toRgb == (255, 250, 250), s"$sliders ${sample.toRgb}")
    assert(db.label == "assets/rgb.txt", db.label)
    assert(rs.typeCode == SliderType.VerticalFill.code && rs.when == CallbackTrigger.Release && rs.maximum == 255.0)

    // picking a line
    val navy = expected.indexWhere(_.endsWith(" navy")) + 1
    browser.select(navy); browser.doCallback()
    assert(sliders == (0, 0, 128) && sample.toRgb == (0, 0, 128), s"navy: $sliders")

    // the sliders: the nearest color, scrolled to only when out of view
    def nearest(r: Int, g: Int, b: Int): Int =
      entries.indices.minBy { i =>
        val (er, eg, eb, _) = entries(i)
        (3.0 * (r - er) * (r - er) + 5.9 * (g - eg) * (g - eg) + 1.1 * (b - eb) * (b - eb)).toLong
      } // minBy keeps the first of equals, as search_entry's strict '>' does
    browser.topLine = 1
    assert(top() == 1)
    rs.value = 250; gs.value = 3; bs.value = 7; rs.doCallback()
    val red = nearest(250, 3, 7)
    assert(expected(red).endsWith(" red") && browser.value == red + 1 && browser.selected(red + 1), s"red: ${browser.value}, ${expected(red)}")
    assert(sample.toRgb == (250, 3, 7), s"sample ${sample.toRgb}")
    assert(red > 16 && top() == red - 8, s"scrolled to ${top()}, red at index $red")
    // a color a few lines below: in view, so no scrolling
    val (r2, g2, b2, _) = entries(red + 3)
    rs.value = r2; gs.value = g2; bs.value = b2; bs.doCallback()
    val near = nearest(r2, g2, b2)
    assert(near == red + 3 && browser.value == near + 1 && top() == red - 8, s"near: ${browser.value}, top ${top()}")

    // the database button: a missing file alerts; Cancel does nothing; another file is added
    val seen   = mutable.ArrayBuffer.empty[String]
    val answer = mutable.Queue.empty[WindowExt => Unit]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.children.toList.headOption.map(_.label).getOrElse("")
        if answer.isEmpty then w.hide() else answer.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def typeIn(text: String)(w: WindowExt): Unit =
      w.children.collectFirst { case i: InputExt if i.visible => i }.get.value = text
      press("OK")(w)
    try
      answer += typeIn("no-such-database.txt")
      db.doCallback()
      assert(seen.toList == List("Enter New Database Name", "Load:\nCan't open 'no-such-database.txt'"), seen.toString)
      assert(db.label == "" && P.dbname == "" && browser.size == expected.size, s"after the failure: '${db.label}'")
      seen.clear(); answer += press("Cancel")
      db.doCallback()
      assert(seen.size == 1 && browser.size == expected.size && P.dbname == "")
      seen.clear(); answer += typeIn("assets/rgb.txt")
      db.doCallback()
      // added after the first copy; the label is the name buffer (FLTK keeps the pointer)
      assert(browser.size == 2 * expected.size && browser.text(expected.size + 1).contains(expected.head), s"${browser.size}")
      assert(P.dbname == "assets/rgb.txt" && db.label == "assets/rgb.txt" && browser.value == 1, s"'${db.label}'")
      assert(App.modal.isEmpty, "a dialog is left")
    finally closer.cancel()

    // back to the start, for the screenshot
    browser.clear()
    P.loadBrowser("assets/rgb.txt")
    assert(browser.size == expected.size && browser.value == 1 && sliders == (255, 250, 250))
