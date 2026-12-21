// Tic-tac-toe in the fp layer, step 4 of the scala-native-fltk tutorial (docs/manual/tutorial-mvu.md). CC0-1.0: copy freely.

package fptictactoe.step4

enum Player:
  case X, O
  def other: Player = if this == X then O else X

/** Nine squares, row by row; `None` is an empty square. */
type Board = Vector[Option[Player]]

object Board:
  val empty: Board = Vector.fill(9)(None)
  val lines: List[List[Int]] = List(
    List(0, 1, 2), List(3, 4, 5), List(6, 7, 8),
    List(0, 3, 6), List(1, 4, 7), List(2, 5, 8),
    List(0, 4, 8), List(2, 4, 6),
  )
  def winningLine(b: Board): Option[List[Int]] =
    lines.find(line => b(line.head).isDefined && line.forall(b(_) == b(line.head)))

/** The model: everything the window shows, as one immutable value. */
final case class Game(board: Board = Board.empty, next: Player = Player.X):
  /** Moves were made and nobody has won yet: leaving would lose something. */
  def unfinished: Boolean    = !over && board.exists(_.isDefined)
  def winner: Option[Player] = Board.winningLine(board).flatMap(line => board(line.head))
  def over: Boolean          = winner.isDefined || board.forall(_.isDefined)
  def status: String = winner match
    case Some(p)     => s"Winner: $p"
    case None if over => "Draw"
    case None        => s"Next: $next"

/** What can happen: the messages. */
enum Msg:
  case Play(square: Int)
  case NewGame
  case Computer // the computer's turn has come
  case Close    // the window's close button, or Escape

/** The update: the next model, from the model and a message. Pure: no
  * widgets, no IO, so it can be tested with plain values.
  */
def update(game: Game, msg: Msg): Game = msg match
  case Msg.Play(i) if game.next == Player.X => play(game, i) // the person is X
  case Msg.Play(_)                          => game
  case Msg.Computer if game.next == Player.O => computerMove(game.board).fold(game)(play(game, _))
  case Msg.Computer                          => game // late: a new game started meanwhile
  case Msg.NewGame                           => Game()
  case Msg.Close                             => game // the loop decides: it may ask

def play(game: Game, i: Int): Game =
  if game.over || game.board(i).isDefined then game
  else Game(game.board.updated(i, Some(game.next)), game.next.other)

/** Win if it can, else block, else the centre, a corner, a side. */
def computerMove(board: Board): Option[Int] =
  def winsFor(p: Player) =
    (0 to 8).find(i => board(i).isEmpty && Board.winningLine(board.updated(i, Some(p))).isDefined)
  winsFor(Player.O).orElse(winsFor(Player.X)).orElse(List(4, 0, 2, 6, 8, 1, 3, 5, 7).find(board(_).isEmpty))
