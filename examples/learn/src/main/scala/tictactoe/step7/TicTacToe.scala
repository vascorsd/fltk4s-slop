// Tic-tac-toe, step 7 of the scala-native-fltk tutorial (docs/manual/tutorial-tictactoe.md). CC0-1.0: copy freely.

package tictactoe.step7

import fltk.*

/** Step 7: the finished game. The winning line turns green, a nicer scheme,
  * and the computer plays O half a second after you play, using a timer so
  * the window never freezes.
  */
object TicTacToe:
  /** The computer's move: win if it can, else block X, else the centre,
    * a corner, a side.
    */
  def computerMove(board: Board, me: Player): Option[Int] =
    def winsFor(p: Player) = (0 to 8).find(i => board(i).isEmpty && Board.winner(board.updated(i, Some(p))).contains(p))
    winsFor(me)
      .orElse(winsFor(me.other))
      .orElse(List(4, 0, 2, 6, 8, 1, 3, 5, 7).find(board(_).isEmpty))

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val window = Window(460, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      square.shortcut = Shortcut(('1' + i).toChar)
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status = Frame(10, 300, 280, 30)
    status.labelSize = 18
    status.align = Align.Left | Align.Inside
    val moves = HoldBrowser(300, 10, 150, 320)
    window.end()

    var game = Game()
    var pending: Option[Timeout] = None // the computer's move, while it "thinks"

    // The list shows the start, every board where it's your turn again, and
    // the last board. Choosing a line only shows that board: nothing is lost
    // until you play a square from there.
    def shown: Vector[Int] =
      game.history.indices.filter(m => m % 2 == 0 || m == game.history.size - 1).toVector

    // "2. X 5, O 1": round 2, X took square 5 and O took square 1 (the keys 1 to 9).
    def describe(m: Int): String =
      def square(k: Int) = (0 to 8).find(s => game.history(k)(s) != game.history(k - 1)(s)).fold(0)(_ + 1)
      val round = (m + 1) / 2
      if m == 0 then "Game start"
      else if m % 2 == 1 then s"$round. X ${square(m)}"
      else s"$round. X ${square(m - 1)}, O ${square(m)}"

    def render(): Unit =
      val winning = Board.winningLine(game.board).getOrElse(Nil)
      for ((square, cell), i) <- squares.zip(game.board).zipWithIndex do
        square.label = cell.fold("")(_.toString)
        square.color = if winning.contains(i) then Color.Green else Color.Background
        square.redraw()
      status.label = game.status
      val lines = shown
      while moves.size > lines.size do moves.remove(moves.size)
      for (m, n) <- lines.zipWithIndex do
        val text = describe(m)
        if n >= moves.size then moves.add(text)
        else if !moves.text(n + 1).contains(text) then moves.setText(n + 1, text)
      moves.select(lines.indexOf(game.move) + 1)

    def stopThinking(): Unit = { pending.foreach(_.cancel()); pending = None }

    def computerPlays(): Unit =
      pending = None
      computerMove(game.board, game.next).foreach(i => game = game.play(i))
      render()

    // Never sleep in a callback: the window would freeze. Ask for a call
    // later instead; the event loop keeps running meanwhile.
    def thinkThenPlay(): Unit = pending = Some(App.addTimeout(0.5)(_ => computerPlays()))

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if pending.isEmpty && game.next == Player.X then
          val before = game
          game = game.play(i)
          render()
          if game != before && !game.over then thinkThenPlay()
      }

    moves.setCallback { m =>
      stopThinking()
      if m.value > 0 then game = game.goTo(shown(m.value - 1))
      render()
      // Only the last board can be one where the computer hasn't answered
      // yet, so its move here drops nothing.
      if !game.over && game.next == Player.O then thinkThenPlay()
    }

    render()
    window.show()
    App.run()
