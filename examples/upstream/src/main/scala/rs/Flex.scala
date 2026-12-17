// Ported from fltk-rs `fltk/examples/flex.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/flex.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/flex.rs: a login form built from nested Flex rows and
  * columns, centered by flexible spacer frames.
  */
object Flex extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/flex.rs")

  private var mp: fltk.Flex    = null
  private var image: Frame     = null
  private var bp: fltk.Flex    = null
  private var username: Input  = null

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window().withSize(640, 480)
    val col = fltk.Flex.defaultFill().column()
    mainPanel(col)
    col.end()
    win.resizable(col)
    win.color = Color.rgb(250, 250, 250)
    win.end()
    win.show()
    win.sizeRange(600, 400, 0, 0)
    App.run()

  private def buttonsPanel(parent: fltk.Flex): Unit =
    Frame()
    val w = Frame().withLabel("Welcome to Flex Login")

    val urow = fltk.Flex().row()
    Frame().withLabel("Username:").withAlign(Align.Inside | Align.Right)
    username = Input()
    urow.fixed(username, 180)
    urow.end()

    val prow = fltk.Flex().row()
    Frame().withLabel("Password:").withAlign(Align.Inside | Align.Right)
    val password = Input()
    prow.fixed(password, 180)
    prow.end()

    val pad = Frame()

    val brow = fltk.Flex().row()
    Frame()
    val reg   = createButton("Register")
    val login = createButton("Login")
    brow.fixed(reg, 80)
    brow.fixed(login, 80)
    brow.end()

    val b = Frame()
    Frame()

    parent.fixed(w, 60)
    parent.fixed(urow, 30)
    parent.fixed(prow, 30)
    parent.fixed(pad, 1)
    parent.fixed(brow, 30)
    parent.fixed(b, 30)

  private def middlePanel(parent: fltk.Flex): Unit =
    Frame()
    image = Frame().withLabel("Image")
    image.box = BoxType.BorderBox
    image.color = Color.rgb(0, 200, 0)
    val spacer = Frame()

    bp = fltk.Flex().column()
    buttonsPanel(bp)
    bp.end()

    Frame()
    parent.fixed(image, 200)
    parent.fixed(spacer, 10)
    parent.fixed(bp, 300)

  private def mainPanel(parent: fltk.Flex): Unit =
    Frame()
    mp = fltk.Flex().row()
    middlePanel(mp)
    mp.end()
    Frame()
    parent.fixed(mp, 200)

  private def createButton(caption: String): Button =
    val btn = Button().withLabel(caption)
    btn.color = Color.rgb(225, 225, 225)
    btn

  // Checked after the first draw, when Flex has laid everything out.
  override def selfTest(): Unit =
    assert(mp.h == 200 && mp.w == 640 && mp.y == 140, s"main row ${mp.x},${mp.y},${mp.w},${mp.h}")
    assert(image.w == 200 && bp.w == 300, s"image w=${image.w}, panel w=${bp.w}")
    assert(bp.x == image.x + 200 + 5 + 10 + 5, s"panel x=${bp.x} image x=${image.x}")
    assert(username.w == 180 && username.h == 30, s"username ${username.w}x${username.h}")
