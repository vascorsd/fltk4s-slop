// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A table of a million rows that scrolls without delay: a Table holds no
  * data, it asks for the cells it shows, so its cost depends on the window's
  * size, not the data's. The cells are computed from the row number here; a
  * real program would read them from its own collection.
  */
object MillionRows:
  val Rows    = 1_000_000
  val headers = Vector("n", "n squared", "hexadecimal", "binary digits")
  def cell(row: Int, col: Int): String =
    val n = row.toLong + 1
    col match
      case 0 => n.toString
      case 1 => (n * n).toString
      case 2 => "0x" + n.toHexString
      case _ => java.lang.Long.toBinaryString(n).length.toString

  /** Cells drawn so far, to show how few they are. */
  var drawn = 0L

  def main(args: Array[String]): Unit =
    val window = Window(520, 320, "A million rows")
    val table  = Table(10, 10, 500, 260)
    // The row height first, on one row: new rows copy the last row's height
    // (Fl_Table::rows). setRowHeightAll on a million rows would take hours:
    // each row's change sums the heights of all of them.
    table.rows = 1
    table.setRowHeight(0, 22)
    table.rows = Rows
    table.cols = headers.size
    table.colHeader = true
    table.setColWidthAll(120)
    table.end()
    val jump = Button(10, 280, 160, 30, "Go to the end")
    window.end()
    window.resizable(table)

    table.drawCell { (t, ctx, row, col, x, y, w, h) =>
      ctx match
        case TableContext.ColHeader =>
          Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, t.colHeaderColor)
          Draw.setDrawColor(Color.Black)
          Draw.setFont(Font.HelveticaBold, 13)
          Draw.drawTextBox(headers(col), x, y, w, h, Align.Center)
        case TableContext.Cell =>
          drawn += 1
          Draw.clipped(x, y, w, h) {
            Draw.setDrawColor(if row % 2 == 0 then Color.White else Color.rgb(242, 245, 250))
            Draw.rectf(x, y, w, h)
            Draw.setDrawColor(Color.Black)
            Draw.setFont(Font.Helvetica, 13)
            Draw.drawTextBox(cell(row, col), x + 6, y, w - 12, h, Align.Right)
          }
        case _ => ()
    }
    jump.setCallback(_ => table.rowPosition = Rows - 1) // scrolls so the last row shows

    window.show()
    App.run()
