// Ported from fltk-rs `fltk/examples/animations.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/animations.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.util.Using

import fltk.*

/** fltk-rs examples/animations.rs: a Pixmap label image moved by a repeating timer. */
object Animations extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/animations.rs")

  val Pxm: Seq[String] = Seq(
    "50 34 4 1",
    "  c #000000",
    "o c #ff9900",
    "@ c #ffffff",
    "# c None",
    "##################################################",
    "###      ##############################       ####",
    "### ooooo  ###########################  ooooo ####",
    "### oo  oo  #########################  oo  oo ####",
    "### oo   oo  #######################  oo   oo ####",
    "### oo    oo  #####################  oo    oo ####",
    "### oo     oo  ###################  oo     oo ####",
    "### oo      oo                     oo      oo ####",
    "### oo       oo  ooooooooooooooo  oo       oo ####",
    "### oo        ooooooooooooooooooooo        oo ####",
    "### oo     ooooooooooooooooooooooooooo    ooo ####",
    "#### oo   ooooooo ooooooooooooo ooooooo   oo #####",
    "####  oo oooooooo ooooooooooooo oooooooo oo  #####",
    "##### oo oooooooo ooooooooooooo oooooooo oo ######",
    "#####  o ooooooooooooooooooooooooooooooo o  ######",
    "###### ooooooooooooooooooooooooooooooooooo #######",
    "##### ooooooooo     ooooooooo     ooooooooo ######",
    "##### oooooooo  @@@  ooooooo  @@@  oooooooo ######",
    "##### oooooooo @@@@@ ooooooo @@@@@ oooooooo ######",
    "##### oooooooo @@@@@ ooooooo @@@@@ oooooooo ######",
    "##### oooooooo  @@@  ooooooo  @@@  oooooooo ######",
    "##### ooooooooo     ooooooooo     ooooooooo ######",
    "###### oooooooooooooo       oooooooooooooo #######",
    "###### oooooooo@@@@@@@     @@@@@@@oooooooo #######",
    "###### ooooooo@@@@@@@@@   @@@@@@@@@ooooooo #######",
    "####### ooooo@@@@@@@@@@@ @@@@@@@@@@@ooooo ########",
    "######### oo@@@@@@@@@@@@ @@@@@@@@@@@@oo ##########",
    "########## o@@@@@@ @@@@@ @@@@@ @@@@@@o ###########",
    "########### @@@@@@@     @     @@@@@@@ ############",
    "############  @@@@@@@@@@@@@@@@@@@@@  #############",
    "##############  @@@@@@@@@@@@@@@@@  ###############",
    "################    @@@@@@@@@    #################",
    "####################         #####################",
    "##################################################"
  )

  private var frame: Frame   = null
  private var moves         = 0
  private var timer: Timeout = null

  // From x = -200 in 5 px steps every 16 ms, it stops at x = 265 after 93
  // moves, about 1.5 s: give the smoke test time to see it stop.
  override def minSmokeSeconds: Double = 2.5

  private def moveImage(frm: Frame, handle: Timeout): Unit =
    frm.setPos(frm.x + 5, frm.y)
    moves += 1
    App.redraw()
    if frm.x > 260 then handle.cancel()

  def run(): Unit =
    val wind = Window().withLabel("timeout").withSize(720, 486)
    wind.centerScreen()
    frame = Frame(-200, 150, 200, 200, "")
    Using.resource(Pixmap(Pxm)) { pxm =>
      pxm.scale(200, 200, proportional = true, canExpand = true)
      frame.image = Some(pxm) // a copy
    }
    wind.color = Color.White
    wind.end()
    wind.show()
    timer = App.repeat(0.016)(t => moveImage(frame, t))
    App.run()

  override def selfTest(): Unit =
    val img = frame.image.getOrElse(throw AssertionError("no image"))
    assert(img.w == 200 && img.h == 136, s"pixmap is ${img.w}x${img.h}, expected 200x136 (50x34 scaled)")
    // a header that promises more lines than given is refused, not read past the end
    val short = scala.util.Try(Pixmap(Pxm.take(10)))
    assert(short.failed.toOption.exists(_.isInstanceOf[ImageLoadException]), s"short XPM: $short")

  override def finalCheck(): Unit =
    // it stopped right after crossing x = 260: (265 - -200) / 5 = 93 moves
    assert(frame.x == 265, s"x = ${frame.x}, expected 265")
    assert(moves == 93 && !timer.active, s"$moves moves, timer active: ${timer.active}")
