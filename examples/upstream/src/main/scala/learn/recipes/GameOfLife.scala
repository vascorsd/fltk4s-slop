package learn.recipes

import scala.util.Using

import fltk.*
import harness.Find

/** The Game of Life: the rule (a glider moves one cell diagonally every four
  * generations, a blinker flips), Step, Start/Stop (one timer while
  * running, none after), Clear, and the cells drawn where the board says.
  */
object GameOfLife extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/GameOfLife.scala",
    "I want a grid simulation: Conway's Game of Life",
    harness.Ref("Rosetta Code: Conway's Game of Life", "https://rosettacode.org/wiki/Conway%27s_Game_of_Life"),
  )
  def run(): Unit = _root_.recipes.GameOfLife.main(Array.empty)

  import _root_.recipes.GameOfLife as P

  private def status = Find.all[Frame].head.label

  /** The colour of the middle of cell (col, row) as drawn. */
  private def cellColor(canvas: Widget, col: Int, row: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(canvas.w, canvas.h)) { surf =>
      surf.draw(canvas)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = ((row * P.Size + P.Size / 2) * img.w + col * P.Size + P.Size / 2) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    val moved = Iterator.iterate(P.glider)(P.step).drop(4).next()
    assert(moved == P.glider.map((c, r) => (c + 1, r + 1)), s"a glider after 4 steps: $moved")
    val blinker = Set((5, 5), (6, 5), (7, 5))
    assert(P.step(blinker) == Set((6, 4), (6, 5), (6, 6)) && P.step(P.step(blinker)) == blinker, "a blinker")
    assert(P.step(Set((0, 0), (P.Cols - 1, 0), (1, 0))) == Set((0, P.Rows - 1), (0, 0), (0, 1)), "the edges wrap")

    val canvas = Find.all[CustomWidget].head
    assert(status == "Gen. 0, 10 alive", status)
    for _ <- 1 to 4 do Find.labelled[Button]("Step").doCallback()
    assert(status == "Gen. 4, 10 alive", status)
    assert(cellColor(canvas, 2, 1) == (30, 30, 30) && cellColor(canvas, 0, 0) == (255, 255, 255), "cells drawn")
    val run = Find.labelled[Button]("Start")
    run.doCallback()
    assert(run.label == "Stop" && App.pendingTimeouts == 1, s"running: ${run.label}, ${App.pendingTimeouts} timers")
    run.doCallback()
    assert(run.label == "Start" && App.pendingTimeouts == 0, s"stopped: ${run.label}, ${App.pendingTimeouts} timers")
    Find.labelled[Button]("Clear").doCallback()
    assert(status == "Gen. 0, 0 alive" && cellColor(canvas, 2, 1) == (255, 255, 255), s"after Clear: $status")
    Find.labelled[Button]("Gliders").doCallback()
    for _ <- 1 to 6 do Find.labelled[Button]("Step").doCallback()
