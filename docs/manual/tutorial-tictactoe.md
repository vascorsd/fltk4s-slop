# Tic-tac-toe, from nothing to a game

This chapter builds a complete game in seven steps. Each step is a whole program that runs on its
own, so you can stop at any step and have something that works. It assumes you know some Scala and
nothing about GUIs.

The finished game has a 3×3 board, a status line, a list of moves you can click to go back in time,
a highlighted winning line, keyboard keys 1 to 9, and a computer that plays O.

Each step is a directory in `examples/learn/src/main/scala/tictactoe/` (`step1` to `step7`) with
one to three files and nothing else: no test code, no helpers from this repository. Copy a directory
into your own project and it compiles with fltk-core alone. Run a step with

```sh
examples/learn/run.sh tictactoe.step1.TicTacToe
```

The code below is copied from those files by `tools/gen-book.py`, which refuses to build the manual
if the two differ. Each step is also checked by a test in `examples/upstream/src/main/scala/learn/`
that finds its widgets, presses its buttons and checks the result:
`examples/upstream/smoke.sh learn/tictactoe`. The order of the steps follows the React tutorial's
(board, state, turns, winner, history); the code is our own.

## Step 1: a window with one button

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step1/TicTacToe.scala -->
```scala
package tictactoe.step1

import fltk.*

/** Step 1: a window with one button. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 300, "Tic-tac-toe")
    val square = Button(110, 110, 80, 80, "X")
    square.labelSize = 40
    window.end()

    window.show()
    App.run()
```

![Step 1](../screenshots/learn_tictactoe_step1.png)

Four things happen in `main`, and every FLTK program does them:

1. **Create a window.** `Window(300, 300, "Tic-tac-toe")` is 300 pixels wide and tall. Creating a
   window also makes it the *current group*: widgets created after it go inside it.
2. **Create widgets.** `Button(x, y, w, h, label)` puts a button at (110, 110), measured from the
   window's top-left corner. `labelSize` is the font size of its label.
3. **`window.end()`** closes the window: widgets created after this line don't go into it. Forgetting
   `end()` is the most common beginner mistake (see [Gotchas](gotchas.md)).
4. **`show()` and `App.run()`.** `show` asks the system to put the window on screen; `App.run()` is the
   *event loop*: it waits for clicks, keys and redraws and handles them, until the last window
   closes. All GUI code runs on this one thread, the *GUI thread*
   ([Threads and the event loop](concepts-threading.md)).

Clicking the button does nothing yet: nobody asked it to.

## Step 2: nine squares that react to clicks

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step2/TicTacToe.scala -->
```scala
package tictactoe.step2

import fltk.*

/** Step 2: nine squares in a grid; clicking one writes X in it. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 300, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)

    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3) // row, column
      square.setCallback { b => b.label = "X" }
      square
    }
    grid.end()
    window.end()

    window.show()
    App.run()
```

![Step 2](../screenshots/learn_tictactoe_step2.png)

- **Layout instead of coordinates.** A `Grid` divides its area into rows and columns and places each
  widget with `setWidget(widget, row, column)`. The buttons are created without a position; the
  grid gives them one, and resizes them if the grid changes size. Square `i` goes in row `i / 3`,
  column `i % 3`. `margin` is the space around the grid, `gap` the space between cells.
- **Widgets are made in a loop.** `Vector.tabulate(9)` makes nine buttons and keeps them in a
  `Vector`, so later code can find square `i` as `squares(i)`.
- **Callbacks.** `setCallback { b => ... }` gives the button a function to run when it is clicked.
  The function receives the button that was clicked (`b`). Here it writes "X" on it.

Every square says X, and nothing stops you clicking it twice. The program has no idea of whose turn
it is, because it remembers nothing except what's written on the buttons.

## Step 3: the board as data, taking turns

First, a file of plain Scala that describes the game, with no GUI at all:

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step3/Board.scala -->
```scala
package tictactoe.step3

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
```

Now the program keeps the state in two variables and *draws the buttons from it*:

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step3/TicTacToe.scala -->
```scala
package tictactoe.step3

import fltk.*

/** Step 3: the board lives in Scala; the buttons only show it. X and O take turns. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 300, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    window.end()

    // The state: what is in each square and whose turn it is.
    var board: Board = Board.empty
    var next         = Player.X

    // Make the buttons show the state. Called after every change.
    def render(): Unit =
      for (square, cell) <- squares.zip(board) do
        square.label = cell.fold("")(_.toString)

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if board(i).isEmpty then // a full square ignores clicks
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    render()
    window.show()
    App.run()
```

![Step 3](../screenshots/learn_tictactoe_step3.png)

This is the most important idea in the tutorial: **the data is the truth and the widgets only show
it.** A click changes the data (`board`, `next`) and then calls `render()`, which writes every label
again from the data. The program never reads a label to find out what's on the board.

Why bother? Because from now on every new feature (a winner, a new game, going back in time) is a
change to the data plus one `render()`. Nothing has to remember to update the right buttons.

`board.updated(i, Some(next))` doesn't change the old board: it makes a new one with one square
changed. `Board` is a `Vector`, which is immutable. That will make history easy in step 6.

## Step 4: winning, drawing and a status line

`Board.scala` stays as in step 3 (each step directory has its own copy).

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step4/TicTacToe.scala -->
```scala
package tictactoe.step4

import fltk.*

/** Step 4: a status line; the game ends with a winner or a draw. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status = Frame(10, 300, 280, 30)
    status.labelSize = 18
    window.end()

    var board: Board = Board.empty
    var next         = Player.X

    def render(): Unit =
      for (square, cell) <- squares.zip(board) do square.label = cell.fold("")(_.toString)
      // The status is computed from the board each time, never stored.
      status.label = Board.winner(board) match
        case Some(p)                   => s"Winner: $p"
        case None if Board.full(board) => "Draw"
        case None                      => s"Next: $next"

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        val over = Board.winner(board).isDefined || Board.full(board)
        if !over && board(i).isEmpty then
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    render()
    window.show()
    App.run()
```

![Step 4](../screenshots/learn_tictactoe_step4.png)

- `Frame` is a widget that only shows a label. It sits under the grid, at y = 300.
- `Board.winner(board)` checks the eight lines. It is a plain function of the board, so the status
  is computed in `render()` every time, never stored. Stored copies of something you can compute are
  how GUIs end up showing stale information.
- Once there is a winner or the board is full, clicks are ignored.

## Step 5: a new-game button, a question, keyboard keys

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step5/TicTacToe.scala -->
```scala
package tictactoe.step5

import fltk.*

/** Step 5: a "New game" button that asks before throwing away a game, and keys 1 to 9. */
object TicTacToe:
  def main(args: Array[String]): Unit =
    val window = Window(300, 340, "Tic-tac-toe")
    val grid   = Grid(0, 0, 300, 300)
    grid.setLayout(rows = 3, cols = 3, margin = 10, gap = 5)
    val squares = Vector.tabulate(9) { i =>
      val square = Button()
      square.labelSize = 40
      square.shortcut = Shortcut(('1' + i).toChar) // keys 1 to 9, in reading order
      grid.setWidget(square, i / 3, i % 3)
      square
    }
    grid.end()
    val status  = Frame(10, 300, 170, 30)
    status.labelSize = 18
    status.align = Align.Left | Align.Inside
    val newGame = Button(190, 302, 100, 28, "New game")
    window.end()

    var board: Board = Board.empty
    var next         = Player.X

    def over       = Board.winner(board).isDefined || Board.full(board)
    def inProgress = board.exists(_.isDefined) && !over

    def render(): Unit =
      for (square, cell) <- squares.zip(board) do square.label = cell.fold("")(_.toString)
      status.label = Board.winner(board) match
        case Some(p)                   => s"Winner: $p"
        case None if Board.full(board) => "Draw"
        case None                      => s"Next: $next"

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ =>
        if !over && board(i).isEmpty then
          board = board.updated(i, Some(next))
          next = next.other
          render()
      }

    newGame.setCallback { _ =>
      // Dialog.choice waits for an answer (the window keeps redrawing) and
      // returns the number of the button pressed.
      val sure = !inProgress ||
        Dialog.choice("This game isn't finished. Start a new one?", "Keep playing", "New game") == 1
      if sure then
        board = Board.empty
        next = Player.X
        render()
    }

    render()
    window.show()
    App.run()
```

![Step 5](../screenshots/learn_tictactoe_step5.png)

- **A question.** `Dialog.choice(text, button0, button1)` shows a small window and returns the number
  of the button pressed (0 or 1). It doesn't return until the user answers, but the program doesn't
  freeze either: FLTK runs a *nested* event loop while it waits, so windows still redraw. It only
  asks when there's a game to lose.
- **Keyboard.** `shortcut = Shortcut('5')` presses the button when 5 is typed, so the squares are keys
  1 to 9 in reading order.
- `align = Align.Left | Align.Inside` puts the status text on the left inside its frame instead of
  centred.

## Step 6: history and going back in time

Step 3 kept the board in a variable and threw the old ones away. Keep them all instead, and "going
back" becomes choosing which board to show. A new file, `Game.scala`, holds the history and the
number of the board on screen:

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step6/Game.scala -->
```scala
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
```

`play` makes a new `Game`. If you went back and play a different move, the moves after it are dropped
(`history.take(move + 1)`). All the rules are in this class; the GUI only calls `play` and `goTo`:

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step6/TicTacToe.scala -->
```scala
package tictactoe.step6

import fltk.*

/** Step 6: the whole game as one immutable value (Game), a list of moves,
  * and going back in time by clicking one.
  */
object TicTacToe:
  def main(args: Array[String]): Unit =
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
    val moves = HoldBrowser(300, 10, 150, 320) // a list where one line is selected
    window.end()

    var game = Game()

    // "3. X 5": the third move, X took square 5 (the keys 1 to 9).
    def describe(m: Int): String =
      if m == 0 then "Game start"
      else
        val square = (0 to 8).find(s => game.history(m)(s) != game.history(m - 1)(s)).fold(0)(_ + 1)
        val player = if m % 2 == 1 then Player.X else Player.O
        s"$m. $player $square"

    def render(): Unit =
      for (square, cell) <- squares.zip(game.board) do square.label = cell.fold("")(_.toString)
      status.label = game.status
      // One line per board in the history; lines are numbered from 1.
      while moves.size > game.history.size do moves.remove(moves.size)
      for m <- game.history.indices do
        val text = describe(m)
        if m >= moves.size then moves.add(text)
        else if !moves.text(m + 1).contains(text) then moves.setText(m + 1, text)
      moves.select(game.move + 1)

    for (square, i) <- squares.zipWithIndex do
      square.setCallback { _ => game = game.play(i); render() }

    moves.setCallback { m =>
      if m.value > 0 then // 0: a click below the last line selects nothing
        game = game.goTo(m.value - 1)
      render()
    }

    render()
    window.show()
    App.run()
```

![Step 6](../screenshots/learn_tictactoe_step6.png)

- `HoldBrowser` is a list where one line stays selected. Its lines are numbered from 1; `value` is the
  selected line, or 0 when none is. Its callback runs when the mouse button is released (FLTK's default for
  lists), and on each Up or Down key.
- The callback must not remove lines or rewrite them: FLTK still uses the selected line after the
  callback returns, and the library throws `IllegalStateException` if you try. `render()` only
  rewrites a line whose text changed, and going back in the list never changes any, so calling it
  from the list's callback is fine.
- `render()` makes the list as long as the history, removing or adding lines at the end, rewrites
  the text of the others (going back and playing a different move changes them), and selects the line
  of the board on screen. It doesn't clear and refill the list, which would lose the scroll position.
- `describe(m)` finds the square move `m` took by comparing the board with the one before it. Its
  number is the key that plays it.
- Clicking a line only shows that board; the moves after it stay in the list until you play a square
  from there. "Game start" followed by a square is a new game, so the "New game" button of step 5 is
  gone.
- The whole game is in one variable, `game`. Going back is `game = game.goTo(n)`; no square needs
  to be "un-played".

## Step 7: highlights, a scheme and a computer opponent

`Board.scala` and `Game.scala` stay as in step 6. The computer's strategy, `computerMove`, is a plain
function too, so it can be tested without a window.

<!-- snippet: ../../examples/learn/src/main/scala/tictactoe/step7/TicTacToe.scala -->
```scala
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
```

![Step 7](../screenshots/learn_tictactoe_step7.png)

- **Never sleep in a callback.** To make the computer "think" for half a second, the tempting code is
  `Thread.sleep(500)` before its move. That would freeze the window: while a callback runs, the event
  loop doesn't, so nothing is drawn and no click is handled. `App.addTimeout(0.5)(...)` asks the loop
  to call a function later and returns at once ([Timers and threads](tutorial-timers-threads.md)).
- The `Timeout` it returns can be cancelled. Clicking a line in the list cancels a pending computer
  move (`stopThinking`), so the computer never plays on a board you just left.
- **The list shows rounds now.** With a computer opponent, a board where it's the computer's turn is
  only a moment between your move and its answer. If the list showed it, choosing it would leave two
  bad choices: wait for you (but you can't play O) or let the computer play at once, which throws away
  every move after it, just for looking. So `shown` keeps the boards where it's your turn, plus the
  last board. Looking back never changes the game; only playing a square does. The one board in the
  list where the computer still has to answer is the last one, so answering there drops nothing.
- **Colours.** The squares of the winning line get `Color.Green`; the others go back to
  `Color.Background`, the default for buttons. `redraw()` asks FLTK to draw them again.
- **Scheme.** `App.setScheme(Scheme.Gtk)` changes how every widget is drawn (gradients, rounded
  boxes). Try `Scheme.Plastic`, `Scheme.Gleam` or `Scheme.Oxy`.

## Where to go next

- Make the computer unbeatable (minimax: it's a pure function of the board, and there are fewer than
  9! games).
- Let the window resize: `window.resizable(grid)`, and make the status and list follow (a `Flex`
  row, [Layouts](tutorial-layouts.md)).
- Write the same game with the fp layer ([The fp layer](tutorial-fp.md)): the `Game` class doesn't
  change at all, only the code around it.
