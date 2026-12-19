// Tic-tac-toe, step 6 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step6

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
