// Tic-tac-toe, step 5 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step5

enum Player:
  case X, O
  def other: Player = if this == X then O else X

/** Nine squares, row by row (0 1 2 / 3 4 5 / 6 7 8). `None` is an empty square. */
type Board = Vector[Option[Player]]

object Board:
  val empty: Board = Vector.fill(9)(None)

  /** The eight ways to win: three rows, three columns, two diagonals. */
  val lines: List[List[Int]] = List(
    List(0, 1, 2), List(3, 4, 5), List(6, 7, 8),
    List(0, 3, 6), List(1, 4, 7), List(2, 5, 8),
    List(0, 4, 8), List(2, 4, 6),
  )

  /** The three squares that won, if someone did. */
  def winningLine(board: Board): Option[List[Int]] =
    lines.find(line => board(line.head).isDefined && line.forall(board(_) == board(line.head)))

  def winner(board: Board): Option[Player] = winningLine(board).flatMap(line => board(line.head))

  def full(board: Board): Boolean = board.forall(_.isDefined)
