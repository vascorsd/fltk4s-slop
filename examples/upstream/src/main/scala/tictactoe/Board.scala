// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

// ANCHOR: player
enum Player:
  case X, O
  def other: Player = if this == X then O else X
// ANCHOR_END: player

// ANCHOR: board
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
// ANCHOR_END: board

// ANCHOR: game
/** A whole game: every board since the start (`history(0)` is empty) and
  * which of them is on screen. Going back and playing drops the later moves.
  */
final case class Game(history: Vector[Board] = Vector(Board.empty), move: Int = 0):
  def board: Board  = history(move)
  def next: Player  = if move % 2 == 0 then Player.X else Player.O
  def over: Boolean = Board.winner(board).isDefined || Board.full(board)

  /** Plays square `i` (0 to 8). An illegal move gives back the same game. */
  def play(i: Int): Game =
    if over || board(i).isDefined then this
    else Game(history.take(move + 1) :+ board.updated(i, Some(next)), move + 1)

  def goTo(m: Int): Game = copy(move = m)

  def status: String = Board.winner(board) match
    case Some(p)                   => s"Winner: $p"
    case None if Board.full(board) => "Draw"
    case None                      => s"Next: $next"
// ANCHOR_END: game
