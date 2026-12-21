// The 7GUIs Cells, for the scala-native-fltk tutorial (docs/manual/tutorial-7guis.md).
// Written from the task's description (https://eugenkiss.github.io/7guis/tasks/). CC0-1.0: copy freely.

package cells

import fltk.*

/** The 7GUIs Cells: a spreadsheet of columns A-Z and rows 0-99. A double
  * click on a cell puts an input field over it, holding what was typed there;
  * Enter (or a click on another cell) stores it, and every cell that depends
  * on it is recomputed. Escape gives up.
  */
final class Cells:
  var sheet = Sheet()
  private var editing: Option[Cell] = None

  val window = Window(640, 400, "Cells")
  val table  = Table(0, 0, 640, 400)
  table.rows = Cell.Rows
  table.cols = Cell.Cols
  table.rowHeader = true
  table.rowHeaderWidth = 40
  table.colHeader = true
  table.setColWidthAll(90)
  table.setRowHeightAll(24)
  // Made inside the table, so it scrolls with the cells.
  val input = Input()
  input.hide()
  input.when = CallbackTrigger.EnterKeyAlways
  input.setCallback(_ => commit())
  input.handle { (_, event) =>
    event == Event.KeyDown && App.eventKey == Key.Escape && { cancel(); true }
  }
  table.end()
  window.resizable(table)
  window.end()

  table.drawCell { (t, context, row, col, x, y, w, h) =>
    context match
      case TableContext.StartPage => Draw.setFont(Font.Helvetica, 14)
      case TableContext.ColHeader => header(s"${('A' + col).toChar}", x, y, w, h)
      case TableContext.RowHeader => header(row.toString, x, y, w, h)
      case TableContext.Cell      =>
        val value = sheet.value(Cell(col, row))
        Draw.clipped(x, y, w, h) {
          Draw.setDrawColor(if t.isSelected(row, col) then Color.Light2 else Color.White)
          Draw.rectf(x, y, w, h)
          Draw.setDrawColor(Color.Light1)
          Draw.rect(x, y, w, h)
          value match
            case Value.Number(_) => Draw.setDrawColor(Color.Black); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Right)
            case Value.Error(_)  => Draw.setDrawColor(Color.Red); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Left)
            case _               => Draw.setDrawColor(Color.Black); Draw.drawTextBox(value.show, x + 4, y, w - 8, h, Align.Left)
        }
      case _ => ()
  }

  // The table's callback runs on every click on it. The second click of a
  // double click has `eventClicks` 1.
  table.setCallback { t =>
    if t.callbackContext == TableContext.Cell && App.event == Event.Push then
      commit()
      if App.eventClicks > 0 then edit(Cell(t.callbackCol, t.callbackRow))
  }

  private def header(s: String, x: Int, y: Int, w: Int, h: Int): Unit =
    Draw.drawBox(BoxType.ThinUpBox, x, y, w, h, table.colHeaderColor)
    Draw.setDrawColor(Color.Black)
    Draw.drawTextBox(s, x, y, w, h, Align.Center)

  /** Shows the input field over `cell`, holding what was typed there. */
  def edit(cell: Cell): Unit =
    for (x, y, w, h) <- table.findCell(TableContext.Cell, cell.row, cell.col) do
      editing = Some(cell)
      input.resize(x, y, w, h)
      input.value = sheet.text(cell)
      input.show()
      input.takeFocus()

  /** Stores what the input field holds, if a cell is being edited. */
  def commit(): Unit =
    for cell <- editing do
      sheet = sheet.set(cell, input.value)
      cancel()

  /** Hides the input field; the cell keeps what it had. */
  def cancel(): Unit =
    editing = None
    input.hide()
    table.redraw()

object Cells:
  def main(args: Array[String]): Unit =
    Cells().window.show()
    App.run()
