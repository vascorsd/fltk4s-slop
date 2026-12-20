package fltkexamples

import java.io.ByteArrayOutputStream

import scala.util.control.NonFatal

import fltk.*
import harness.Find

/** Checks [[TableWithRightClickMenu]] from outside, with real right clicks:
  * the menu opens (a nested loop, where a timer of the check reads the texts
  * the menu window draws and picks with the keys), titled with the cell or
  * column, its title inactive (the Down key skips it); what was chosen is
  * printed; a dismissed menu prints nothing; row headers and left clicks
  * open no menu.
  */
object TableWithRightClickMenuCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-with-right-click-menu.cxx")
  def run(): Unit = _root_.fltkexamples.TableWithRightClickMenu.main(Array.empty)
  // Four menus, each open 0.2 s in its own loop: the deadline (and its
  // screenshot) must not come while one is still open.
  override def minSmokeSeconds = 3.0

  /** The lines `f` prints to the console. */
  private def printed(f: => Unit): Vector[String] =
    val out = ByteArrayOutputStream()
    Console.withOut(out)(f)
    out.toString("UTF-8").split("\n", -1).toVector.dropRight(1)

  override def selfTest(): Unit =
    val main  = Find.window
    val table = Find.all[fltk.Table].head
    assert(table.rows == 30 && table.cols == 26 && table.colWidth(25) == 80 && table.rowHeight(29) == 20)
    assert(table.colResize && !table.rowResize)

    /** Right-clicks the middle of (r, c) in `ctx`. If a menu opens, `inMenu`
      * gets the texts it draws and returns the keys that close it (Escape if
      * it throws). What was printed, and the menu's texts if one opened.
      */
    def rightClick(r: Int, c: Int, ctx: TableContext)(inMenu: List[String] => Seq[Key]): (Vector[String], Option[List[String]]) =
      val (x, y, w, h) = table.findCell(ctx, r, c).getOrElse(throw AssertionError(s"no $ctx $r,$c"))
      val (mx, my)     = (x + w / 2, y + h / 2)
      var shown        = Option.empty[List[String]]
      var problem      = Option.empty[Throwable]
      val inside = App.addTimeout(0.2) { _ =>
        App.windows.filterNot(_.raw == main.raw) match
          case List(menu) =>
            // the right button goes up over the open menu, as after a click
            Find.mouse(Event.Released, table, mx, my, button = 3)
            val texts = Find.drawnTexts(menu)
            shown = Some(texts)
            val keys = try inMenu(texts) catch case NonFatal(e) => { problem = Some(e); Seq(Key.Escape) }
            keys.foreach(k => Find.key(k, to = menu))
            // The menu's loop looks at its state only when `Fl::wait` returns,
            // and on macOS a timer doesn't end that wait: without this the menu
            // stays open until the next real event (FINDINGS §11, nested loops).
            App.awake()
          case other => problem = Some(AssertionError(s"${other.size} windows besides the main one"))
      }
      val out = printed(Find.mouse(Event.Push, table, mx, my, button = 3))
      inside.cancel()
      if shown.isEmpty then Find.mouse(Event.Released, table, mx, my, button = 3) // no menu: it goes up over the table
      problem.foreach(e => throw e)
      (out, shown)

    // a cell: its menu, from which Down, Down, Enter picks "Item 2" (the title is skipped)
    val (out1, menu1) = rightClick(5, 2, TableContext.Cell) { texts =>
      assert(texts.take(3) == List("Cell C5", "Item 1", "Item 2"), s"cell menu $texts")
      Seq(Key.Down, Key.Down, Key.Enter)
    }
    assert(menu1.isDefined, "no menu on a cell")
    assert(out1 == Vector("You chose 'Item 2'"), out1.mkString("|"))
    // a column header: Down, Enter picks "Item 1"
    val (out2, menu2) = rightClick(0, 3, TableContext.ColHeader) { texts =>
      assert(texts.headOption.contains("Column D"), s"header menu $texts")
      Seq(Key.Down, Key.Enter)
    }
    assert(menu2.isDefined, "no menu on a column header")
    assert(out2 == Vector("You chose 'Item 1'"), out2.mkString("|"))
    // dismissed: nothing chosen
    val (out3, menu3) = rightClick(0, 0, TableContext.Cell)(_ => Seq(Key.Escape))
    assert(menu3.isDefined && out3.isEmpty, s"dismissed: ${out3.mkString("|")}")
    // no menu on row headers
    val (out4, menu4) = rightClick(3, 0, TableContext.RowHeader)(_ => Seq(Key.Escape))
    assert(menu4.isEmpty && out4.isEmpty, s"a menu on a row header: $menu4")
    // a left click posts nothing
    val (x, y, w, h) = table.findCell(TableContext.Cell, 2, 2).get
    val out5 = printed(Find.click(table, x + w / 2, y + h / 2))
    assert(out5.isEmpty && App.windows.size == 1, s"left click: ${out5.mkString("|")}, ${App.windows.size} windows")
