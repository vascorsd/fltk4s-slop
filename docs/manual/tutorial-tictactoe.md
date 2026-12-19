# Tic-tac-toe, from nothing to a game

This chapter builds a complete game in seven steps. Each step is a whole program that runs on its
own, so you can stop at any step and have something that works. It assumes you know some Scala and
nothing about GUIs.

The finished game has a 3×3 board, a status line, a list of moves you can click to go back in time,
a highlighted winning line, keyboard keys 1 to 9, and a computer that plays O.

Every program is in `examples/upstream/src/main/scala/tictactoe/`. Run one with

```sh
sbt "upstream/run tictactoe/step1"
```

The code below is copied from those files by `tools/gen-book.py`, which refuses to build the manual
if the two differ. Each program also has a `selfTest` that presses its buttons and checks the
result; `examples/upstream/smoke.sh tictactoe` runs them all. The order of the steps follows the
React tutorial's (board, state, turns, winner, history); the code is our own.

## Step 1: a window with one button

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Step1.scala#main -->
```scala
val window = Window(300, 300, "Tic-tac-toe")
val square = Button(110, 110, 80, 80, "X")
square.labelSize = 40
window.end()

window.show()
App.run()
```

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

First, a few lines of plain Scala that describe the game, with no GUI at all. They live in
`Board.scala` and the next steps use them:

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Board.scala#player -->
```scala
enum Player:
  case X, O
  def other: Player = if this == X then O else X
```

Now the program keeps the state in two variables and *draws the buttons from it*:

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Step3.scala#main -->
```scala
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

- `Frame` is a widget that only shows a label. It sits under the grid, at y = 300.
- `Board.winner(board)` (from `Board.scala`) checks the eight lines. It is a plain function of the
  board, so the status is computed in `render()` every time, never stored. Stored copies of
  something you can compute are how GUIs end up showing stale information.
- Once there is a winner or the board is full, clicks are ignored.

## Step 5: a new-game button, a question, keyboard keys

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Step5.scala#main -->
```scala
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
  // Dialog.choice waits for an answer (the window stays responsive) and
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

`play` makes a new `Game`. If you went back and play a different move, the moves after it are dropped
(`history.take(move + 1)`). All the rules are in this class; the GUI below only calls `play` and
`goTo`:

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Step6.scala#main -->
```scala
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

def render(): Unit =
  for (square, cell) <- squares.zip(game.board) do square.label = cell.fold("")(_.toString)
  status.label = game.status
  // One line per board in the history; lines are numbered from 1.
  while moves.size > game.history.size do moves.remove(moves.size)
  while moves.size < game.history.size do
    moves.add(if moves.size == 0 then "Game start" else s"Move #${moves.size}")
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

<!-- snippet: ../../examples/upstream/src/main/scala/tictactoe/Step7.scala#main -->
```scala
```

- **Never sleep in a callback.** To make the computer "think" for half a second, the tempting code is
  `Thread.sleep(500)` before its move. That would freeze the window: while a callback runs, the event
  loop doesn't, so nothing is drawn and no click is handled. `App.addTimeout(0.5)(...)` asks the loop
  to call a function later and returns at once ([Timers and threads](tutorial-timers-threads.md)).
- The `Timeout` it returns can be cancelled. Clicking a move in the list cancels a pending computer
  move (`stopThinking`), so the computer never plays on a board you just left.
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
