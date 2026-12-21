// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Conway's Game of Life on a grid that wraps around at the edges. The rule
  * is a pure function from one board to the next; a repeating timer runs it
  * while the game runs, and a click flips a cell.
  */
object GameOfLife:
  val Cols = 40
  val Rows = 28
  val Size = 12 // pixels per cell

  /** The live cells, as (column, row). */
  type Board = Set[(Int, Int)]

  /** The next generation: a live cell with 2 or 3 live neighbours lives, an
    * empty cell with exactly 3 comes alive.
    */
  def step(board: Board): Board =
    val neighbours = board.toList
      .flatMap((c, r) => for dc <- -1 to 1; dr <- -1 to 1 if dc != 0 || dr != 0 yield ((c + dc + Cols) % Cols, (r + dr + Rows) % Rows))
      .groupMapReduce(identity)(_ => 1)(_ + _)
    // .iterator: a Map's collect giving pairs would build a Map, one cell per column.
    neighbours.iterator.collect { case (cell, 3) => cell; case (cell, 2) if board(cell) => cell }.toSet

  val glider: Board = Set((1, 0), (2, 1), (0, 2), (1, 2), (2, 2))

  def main(args: Array[String]): Unit =
    val window = Window(Cols * Size, Rows * Size + 44, "Game of Life")
    val canvas = CustomWidget(0, 0, Cols * Size, Rows * Size)
    val run    = Button(8, Rows * Size + 8, 80, 28, "Start")
    val next   = Button(96, Rows * Size + 8, 80, 28, "Step")
    val clear  = Button(184, Rows * Size + 8, 80, 28, "Clear")
    val seed   = Button(272, Rows * Size + 8, 80, 28, "Gliders")
    val status = Frame(360, Rows * Size + 8, 115, 28)
    status.align = Align.Left | Align.Inside
    window.end()

    val gliders    = glider ++ glider.map((c, r) => (c + 10, r + 8))
    var board      = gliders
    var generation = 0
    var ticker: Option[Timeout] = None

    def show(): Unit =
      status.label = s"Gen. $generation, ${board.size} alive"
      canvas.redraw()
    def advance(): Unit =
      board = step(board)
      generation += 1
      show()

    canvas.draw({ c =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(c.x, c.y, c.w, c.h)
      Draw.setDrawColor(Color.rgb(30, 30, 30))
      for (col, row) <- board do Draw.rectf(c.x + col * Size + 1, c.y + row * Size + 1, Size - 1, Size - 1)
    }, superDraw = false)
    canvas.handle { (c, event) =>
      if event == Event.Push then
        val cell = ((App.eventX - c.x) / Size, (App.eventY - c.y) / Size)
        board = if board(cell) then board - cell else board + cell
        show()
        true
      else false
    }
    run.setCallback { b =>
      ticker match
        case None =>
          ticker = Some(App.repeat(0.1)(_ => advance()))
          b.label = "Stop"
        case Some(t) =>
          t.cancel()
          ticker = None
          b.label = "Start"
    }
    next.setCallback(_ => advance())
    clear.setCallback { _ =>
      board = Set.empty
      generation = 0
      show()
    }
    seed.setCallback { _ =>
      board ++= gliders
      show()
    }

    show()
    window.show()
    App.run()
