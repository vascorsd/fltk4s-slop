// Written for this repository's manual (docs/manual/tutorial-tictactoe.md). CC0-1.0 (LICENSE). See NOTICE.md.

package tictactoe

import fltk.*

/** Step 7: the finished game. The winning line turns green, a nicer scheme,
  * and the computer plays O half a second after you play, using a timer so
  * the window never freezes.
  */
object Step7 extends harness.Example:
  def source = harness.Source.tutorial("Tic-tac-toe, step 7: highlights, a scheme and a computer opponent")

  // ANCHOR: computer
  /** The computer's move: win if it can, else block X, else the centre,
    * a corner, a side.
    */
  def computerMove(board: Board, me: Player): Option[Int] =
    def winsFor(p: Player) = (0 to 8).find(i => board(i).isEmpty && Board.winner(board.updated(i, Some(p))).contains(p))
    winsFor(me)
      .orElse(winsFor(me.other))
      .orElse(List(4, 0, 2, 6, 8, 1, 3, 5, 7).find(board(_).isEmpty))
  // ANCHOR_END: computer

  private var squares = Vector.empty[Button] // test-only
  private var status: Frame = null          // test-only
  private var playO: () => Unit = null      // test-only
  private var thinking = () => false        // test-only

  def run(): Unit =
    // ANCHOR: main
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

    def render(): Unit =
      val winning = Board.winningLine(game.board).getOrElse(Nil)
      for ((square, cell), i) <- squares.zip(game.board).zipWithIndex do
        square.label = cell.fold("")(_.toString)
        square.color = if winning.contains(i) then Color.Green else Color.Background
        square.redraw()
      status.label = game.status
      while moves.size > game.history.size do moves.remove(moves.size)
      while moves.size < game.history.size do
        moves.add(if moves.size == 0 then "Game start" else s"Move #${moves.size}")
      moves.select(game.move + 1)

    def stopThinking(): Unit = { pending.foreach(_.cancel()); pending = None }

    def computerPlays(): Unit =
      pending = None
      computerMove(game.board, game.next).foreach(i => game = game.play(i))
      render()

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if pending.isEmpty && game.next == Player.X then
          val before = game
          game = game.play(i)
          render()
          if game != before && !game.over then
            // Never sleep in a callback: the window would freeze. Ask for a
            // call later instead; the event loop keeps running meanwhile.
            pending = Some(App.addTimeout(0.5)(_ => computerPlays()))
      }

    moves.setCallback { m =>
      stopThinking()
      if m.value > 0 then game = game.goTo(m.value - 1)
      render()
      if !game.over && game.next == Player.O then computerPlays()
    }

    render()
    this.squares = squares; this.status = status // test-only
    playO = () => { stopThinking(); computerPlays() }; thinking = () => pending.isDefined // test-only
    window.show()
    App.run()
    // ANCHOR_END: main

  override def selfTest(): Unit =
    import Player.*
    val b: Board = Vector(Some(X), Some(X), None, Some(O), Some(O), None, None, None, None)
    assert(computerMove(b, O).contains(5), "O wins first")
    assert(computerMove(b, X).contains(2), "X wins first")
    assert(computerMove(Board.empty.updated(4, Some(X)), O).contains(0), "a corner")
    squares(0).doCallback()
    assert(thinking(), "the computer's move is scheduled")
    squares(1).doCallback() // not X's turn yet: ignored
    assert(squares(1).label == "", "played during the computer's turn")
    playO()
    assert(squares(4).label == "O", "the computer took the centre")
    squares(1).doCallback(); playO()
    assert(squares(2).label == "O", "blocked the top row")
    assert(Board.winningLine(Vector(Some(X), Some(X), Some(X), None, None, None, None, None, None)).contains(List(0, 1, 2)))
