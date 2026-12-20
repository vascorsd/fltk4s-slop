// Ported from MoonFLTK `examples/fltk/menubar-add.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/menubar-add.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/upstream/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `examples/menubar-add.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/menubar-add.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/moonfltk/MenubarAdd.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package moonfltk

import cats.effect.{Deferred, IO, Resource}

import fltk.effect.*
import fltk.{Key, MenuFlag, Shortcut}
import harness.{Check, Mvu}

/** moonfltk examples/fltk/menubar-add.lua (from FLTK's menubar-add.cxx): a
  * menu bar with shortcuts, dividers, radio and toggle items. Every item
  * emits a snapshot of the pick (label, path, flags, value: only valid
  * while the callback runs); the model is the list of picks, the view
  * prints them. Picking Quit ends the program.
  */
object MenubarAdd extends harness.FpExample:
  def name    = "moonfltk/menubar_add"
  def mirrors = Some("examples/upstream/src/main/scala/moonfltk/MenubarAdd.scala")

  final case class Pick(label: String, path: String, flags: MenuFlag, value: Option[Boolean])

  // This snapshot is taken whenever the user clicks an item in the menu bar
  private def snapshot(bar: fltk.MenuBar): Pick =
    val ipath = bar.itemPathname().getOrElse("") // the pathname of the menu item that was picked
    val item  = bar.mvalue.get
    val label = item.label.getOrElse("") // its label
    val flags = bar.mode(bar.findIndex(ipath))
    Pick(label, ipath, flags, Option.when(flags.has(MenuFlag.Radio) || flags.has(MenuFlag.Toggle))(item.value)) // Toggle or radio item?

  private def report(p: Pick): IO[Unit] = IO {
    println(s"You picked '${p.label}'")
    println(s"- item pathname is: ${p.path}")
    println(s"- item flags are: ${p.flags.code} ${p.flags.name}")
    p.value.foreach(v => println(s"- item value is: $v"))
    if p.label == "Google" then println("(would open http://google.com/)")
  }

  final case class Ui(win: Window, menu: Widget[fltk.MenuBar], mvu: Mvu[Vector[Pick]], quit: Deferred[IO, Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gtk))
      picks <- Emitter[Pick]
      quit  <- Resource.eval(Deferred[IO, Unit])
      win   <- gui.window(400, 200, "menubar-simple") // Create window
      menu  <- win.child(fltk.MenuBar(0, 0, 400, 25)) // Create menubar, items..
      _     <- Resource.eval(menu.exec { menu =>
                 def ctrl(c: Char) = Shortcut.Ctrl + Key.fromChar(c)
                 def add(path: String, sc: Shortcut = Shortcut.None, flags: MenuFlag = MenuFlag.Normal) =
                   menu.add(path, sc, flags)(m => picks.emit(snapshot(m)))
                 //  pathname,        shortcut,   flags
                 add("&File/&Open", ctrl('o'))
                 add("&File/&Save", ctrl('s'), MenuFlag.MenuDivider)
                 add("&File/&Quit", ctrl('q'))
                 add("&Edit/&Copy", ctrl('c'))
                 add("&Edit/&Paste", ctrl('v'), MenuFlag.MenuDivider)
                 add("&Edit/Radio 1", Shortcut.None, MenuFlag.Radio)
                 add("&Edit/Radio 2", Shortcut.None, MenuFlag.Radio | MenuFlag.MenuDivider)
                 add("&Edit/Toggle 1", Shortcut.None, MenuFlag.Toggle)                   // Default: off
                 add("&Edit/Toggle 2", Shortcut.None, MenuFlag.Toggle)                   // Default: off
                 add("&Edit/Toggle 3", Shortcut.None, MenuFlag.Toggle | MenuFlag.Value)  // Default: on
                 add("&Help/Google")
                 // Example: show how we can dynamically change the state of item Toggle #2 (turn it 'on')
                 menu.findItem("&Edit/Toggle 2").foreach(_.set()) // Turn it on
               })
      _     <- Resource.eval(win.show)
      mvu   <- Mvu(Vector.empty[Pick], picks.stream)(_ :+ _) {
                 case (Some(_), log) =>
                   report(log.last) >> IO.whenA(log.last.label == "&Quit")(quit.complete(()).void)
                 case (None, _)      => IO.unit
               }
    yield Ui(win, menu, mvu, quit)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.win.closeRequested, ui.quit.get), ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    // What a click does (Fl_Menu_::picked): a toggle item flips, the item
    // becomes the menu's value, then its callback runs. (No radio item is
    // picked here: those would be turned on, their siblings off.)
    def pick(path: String) = mvu.after(menu.exec { m =>
      val item = m.findItem(path).get
      if item.isCheckbox then (if item.value then item.clear() else item.set())
      m.setItem(item)
      item.doCallback(m)
    })
    for
      _     <- menu.exec { menu =>
                 assert(!menu.findItem("&Edit/Toggle 1").get.value)
                 assert(menu.findItem("&Edit/Toggle 2").get.value, "turned on by set()")
                 assert(menu.findItem("&Edit/Toggle 3").get.value, "Value flag: on")
               }
      _     <- pick("&File/&Open")
      _     <- pick("&Edit/Toggle 3")
      picks <- pick("&Help/Google")
      _     <- Check(picks.map(_.path).toList == List("&File/&Open", "&Edit/Toggle 3", "&Help/Google"), picks.toString)
      // the click turned Toggle 3 off before the callback read it
      _     <- Check(picks(1).value == Some(false) && picks(0).value.isEmpty, picks.toString)
      on    <- menu.exec(_.findItem("&Edit/Toggle 3").get.value)
      _     <- Check(!on, "Toggle 3 still on")
      _     <- menu.exec(m => assert(m.mode(m.findIndex("&Edit/Radio 2")).has(MenuFlag.Radio | MenuFlag.MenuDivider)))
    yield ()
