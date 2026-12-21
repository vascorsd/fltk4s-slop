// Ported from FLTK `examples/howto-browser-with-icons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-browser-with-icons.cxx
//   Copyright 2009,2013 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/howto-browser-with-icons.cxx: a multi-selection browser
  * whose lines 3 to 5 show the icon picked in the choice above it (none, a
  * small arrow, a medium box, a large face); the lines grow to fit.
  *
  * Deviation: cfltk has no `Fl_Browser_::textfont` setter (FINDINGS §9), so
  * the lines are in the default font, not Courier.
  */
object HowtoBrowserWithIcons:
  //    Demonstrate creating an Fl_Browser with icons - Greg Ercolano 10/07/09 (STR#1739)
  //
  //    Shows how one can add icons to items in a browser.

  val big = Seq( // XPM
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
    "##################################################",
  )

  val med = Seq( // XPM
    "14 14 2 1",
    "# c #000000",
    "  c #ffffff",
    "##############",
    "##############",
    "##          ##",
    "##  ##  ##  ##",
    "##  ##  ##  ##",
    "##   ####   ##",
    "##    ##    ##",
    "##    ##    ##",
    "##   ####   ##",
    "##  ##  ##  ##",
    "##  ##  ##  ##",
    "##          ##",
    "##############",
    "##############",
  )

  val sml = Seq( // XPM
    "9 11 5 1",
    ".  c None",
    "@  c #000000",
    "+  c #808080",
    "r  c #802020",
    "#  c #ff8080",
    ".........",
    ".........",
    "@+.......",
    "@@@+.....",
    "@@r@@+...",
    "@@##r@@+.",
    "@@####r@@",
    "@@##r@@+.",
    "@@r@@+...",
    "@@@+.....",
    "@+.......",
  )

  // Create a custom browser
  //
  //    You don't *have* to derive a class just to control icons in a browser,
  //    but in final apps it's something you'd do to keep the implementation clean.
  //
  //    All it really comes down to is calling browser.setIcon() to define icons
  //    for the items you want.
  //
  final class MyBrowser(x: Int, y: Int, w: Int, h: Int):
    val browser = MultiBrowser(x, y, w, h) // type(FL_MULTI_BROWSER)

    // Create icons (these could also be pngs, jpegs..)
    val bigIcon = Pixmap(big)
    val medIcon = Pixmap(med)
    val smlIcon = Pixmap(sml)

    // Normal browser initialization stuff
    // browser.textfont(FL_COURIER): no cfltk setter (see above)
    browser.textSize = 14
    for s <- List("One", "Two", "Three", "Four", "Five", "Six", "Seven") do browser.add(s)

    def choiceCb(ch: Choice): Unit =
      // See which icon the user picked
      val i: Option[Image] = ch.choice match
        case Some("Small")  => Some(smlIcon)
        case Some("Medium") => Some(medIcon)
        case Some("Large")  => Some(bigIcon)
        case _              => None // "None"

      // Change the icon of three browser items to what the user picked
      //    This is all you have to do to change a browser item's icon.
      //    The browser will automatically resize the items if need be.
      browser.setIcon(3, i)
      browser.setIcon(4, i)
      browser.setIcon(5, i)

  var b: MyBrowser = null

  def main(args: Array[String]): Unit =
    val w = DoubleWindow(400, 300, "")

    // Create a browser
    b = MyBrowser(10, 40, w.w - 20, w.h - 50)

    // Create a chooser to let the user change the icons
    val choice = Choice(60, 10, 140, 25, "Icon:")
    choice.addChoice("None")
    choice.addChoice("Small")
    choice.addChoice("Medium")
    choice.addChoice("Large")
    choice.setCallback(b.choiceCb)
    choice.takeFocus()
    choice.value = 1; choice.doCallback()

    w.end()
    w.show()
    App.run()
