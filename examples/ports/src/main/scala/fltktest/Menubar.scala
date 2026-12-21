// Ported from FLTK `test/menubar.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/menubar.cxx
//   Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.collection.mutable

import fltk.*

/** FLTK test/menubar.cxx: a menu bar with every kind of item (shortcuts,
  * submenus, toggles, radio buttons, fonts and label types, international
  * text, empty, inactive and invisible submenus, a huge submenu), the same
  * menu as a right-click popup without "File", a menu button and a choice;
  * each pick is listed in the terminal with its shortcut. A slider sets the
  * line spacing of menus. On macOS a choice moves the menu bar to the
  * system menu bar (where it starts).
  *
  * Differences:
  *  - cfltk has no menu item shortcut getter (docs/FINDINGS.md section 9),
  *    so the port remembers each item's shortcut by its index when it adds
  *    it, for the terminal lines.
  *  - The items are added with `add()` rather than set as a static array;
  *    `add()` replaces an item with the same name (src/Fl_Menu_add.cxx), so
  *    repeated names ("shortcut") are added under other names and renamed.
  *    The "Huge" submenu is an ordinary submenu, not a submenu pointer.
  *  - Quit ends the event loop instead of calling exit(0).
  *  - macOS's custom application menu items are left out: nothing can pick
  *    them in a check.
  */
object Menubar:
  val TerminalHeight = 120
  val Width          = 700
  var gTty: Terminal = null

  /** One menu entry: the `add()` name, its shortcut and flags, the label to
    * give it afterwards (for repeated names) and other item settings.
    */
  final case class Entry(path: String, sc: Shortcut = Shortcut.None, flags: MenuFlag = MenuFlag.Normal,
                         rename: Option[String] = None, setup: MenuItem => Unit = _ => (), quit: Boolean = false)

  private def F(n: Int): Shortcut = Shortcut.key(Key.F(n))
  private val Enter = Shortcut.key(Key.Enter)
  import Shortcut.{Alt, Ctrl, Shift}
  import MenuFlag.{Inactive, Invisible, MenuDivider, Radio, Submenu, Toggle, Value}

  private def font(f: Int, size: Int)(m: MenuItem): Unit = { m.labelFont = Font(f); m.labelSize = size }

  val menutable: Seq[Entry] =
    val shortcuts = Seq[(Shortcut, MenuFlag)](
      (Shortcut('a'), MenuFlag.Normal), (Shift | 'a', MenuFlag.Normal), (Ctrl | 'a', MenuFlag.Normal),
      (Ctrl | Shift | 'a', MenuFlag.Normal), (Alt | 'a', MenuFlag.Normal), (Alt | Shift | 'a', MenuFlag.Normal),
      (Alt | Ctrl | 'a', MenuFlag.Normal), (Alt | Shift | Ctrl | 'a', MenuDivider),
      (Shortcut('\r'), MenuFlag.Normal), (Ctrl | Enter, MenuDivider),
      (F(1), MenuFlag.Normal), (Shift | F(1), MenuFlag.Normal), (Ctrl | F(1), MenuFlag.Normal),
      (Shift | Ctrl | F(1), MenuFlag.Normal), (Alt | F(1), MenuFlag.Normal), (Alt | Shift | F(1), MenuFlag.Normal),
      (Alt | Ctrl | F(1), MenuFlag.Normal), (Alt | Shift | Ctrl | F(1), MenuDivider))
    def toggles(menu: String, kind: MenuFlag) = Seq(
      Entry(s"$menu/&Alpha", if kind == Toggle then F(2) else Shortcut.None, kind),
      Entry(s"$menu/&Beta", flags = kind), Entry(s"$menu/&Gamma", flags = kind),
      Entry(s"$menu/&Delta", flags = kind | Value), Entry(s"$menu/&Epsilon", flags = kind),
      Entry(s"$menu/&Pi", flags = kind), Entry(s"$menu/&Mu", flags = kind | MenuDivider),
      Entry(s"$menu/Red", flags = kind, setup = m => if kind == Toggle then m.labelColor = Color(1)),
      Entry(s"$menu/Black", flags = kind | MenuDivider),
      Entry(s"$menu/00", flags = kind), Entry(s"$menu/000", flags = kind))
    Seq(
      Entry("foo", flags = Inactive),
      Entry("&File/&Open", Alt | 'o', Inactive),
      Entry("&File/&Close"),
      Entry("&File/&Quit", Alt | 'q', MenuDivider, quit = true)) ++
    shortcuts.zipWithIndex.map { case ((sc, fl), i) => Entry(s"&File/shortcut $i", sc, fl, rename = Some("shortcut")) } ++
    Seq(
      Entry("&File/&Submenus", Alt | 'S', Submenu),
      Entry("&File/&Submenus/A very long menu item"),
      Entry("&File/&Submenus/&submenu", Ctrl | 'S', Submenu)) ++
    (1 to 4).map(i => Entry(s"&File/&Submenus/&submenu/item $i")) ++
    Seq(
      Entry("&File/&Submenus/after submenu"),
      Entry("&Edit", F(2), Submenu),
      Entry("&Edit/Undo", Alt | 'z'),
      Entry("&Edit/Redo", Alt | 'r', MenuDivider),
      Entry("&Edit/Cut", Alt | 'x'),
      Entry("&Edit/Copy", Alt | 'c'),
      Entry("&Edit/Paste", Alt | 'v'),
      Entry("&Edit/Inactive", Alt | 'd', Inactive),
      Entry("&Edit/Clear", flags = MenuDivider),
      Entry("&Edit/Invisible", Alt | 'e', Invisible),
      Entry("&Edit/Preferences"),
      Entry("&Edit/Size"),
      Entry("&Checkbox", F(3), Submenu)) ++
    toggles("&Checkbox", Toggle) ++
    Seq(Entry("&Radio", flags = Submenu)) ++
    toggles("&Radio", Radio) ++
    Seq(
      Entry("&Font", flags = Submenu),
      Entry("&Font/Normal", setup = font(0, 14)),
      Entry("&Font/Bold", setup = font(1, 14)),       // FL_BOLD
      Entry("&Font/Italic", setup = font(2, 14)),     // FL_ITALIC
      Entry("&Font/BoldItalic", setup = font(3, 14)),
      Entry("&Font/Small", setup = font(3, 10)),
      Entry("&Font/Emboss", setup = _.labelType = LabelType.Embossed),
      Entry("&Font/Engrave", setup = _.labelType = LabelType.Engraved),
      Entry("&Font/Shadow", setup = _.labelType = LabelType.Shadow),
      Entry("&Font/@->", setup = _.labelType = LabelType.Normal), // FL_SYMBOL_LABEL is FL_NORMAL_LABEL
      Entry("&International/Sharp Ess", Shortcut(0xdf)),
      Entry("&International/A Umlaut", Shortcut(0xc4)),
      Entry("&International/a Umlaut", Shortcut(0xe4)),
      Entry("&International/Euro currency", Shortcut.Command | Shortcut(0x20ac)),
      Entry("&International/the &ü Umlaut"),
      Entry("&International/the capital &Ü"),
      Entry("&International/convert ¥ to &£"),  // Yen to GBP
      Entry("&International/convert ¥ to &€"),  // Yen to Euro
      Entry("&International/Hangul character Sios &ㅅ"),
      Entry("&International/Hangul character Cieuc", Shortcut(0x3148)),
      Entry("E&mpty", flags = Submenu),
      Entry("&Inactive", flags = Inactive | Submenu)) ++
    (1 to 2).map(i => Entry(s"&Inactive/item $i", rename = Some("A very long menu item"))) ++
    Seq(Entry("Invisible", flags = Invisible | Submenu)) ++
    (1 to 2).map(i => Entry(s"Invisible/item $i", rename = Some("A very long menu item"))) ++
    Seq(Entry("&Huge", flags = Submenu)) ++
    (0 until 99).map(i => Entry(s"&Huge/item $i")) ++
    Seq(Entry("button", F(4), Toggle))

  val pulldown: Seq[Entry] = Seq(
    Entry("Red", Alt | 'r'), Entry("Green", Alt | 'g'), Entry("Blue", Alt | 'b'),
    Entry("Strange", Alt | 's', Inactive), Entry("&Charm", Alt | 'c'),
    Entry("Truth", Alt | 't'), Entry("Beauty", Alt | 'b'))

  /** Each menu's item shortcuts, by item index (cfltk can't read them back). */
  val shortcuts = mutable.HashMap.empty[Long, Map[Int, Shortcut]]
  private def key(menu: MenuExt): Long = menu.raw.asInstanceOf[scala.scalanative.unsafe.Ptr[Byte]].toLong

  /** Adds `entries` to `menu` in order; returns the shortcuts by index. */
  def build(menu: MenuExt, entries: Seq[Entry]): Map[Int, Shortcut] =
    entries.map { e =>
      val i =
        if e.quit then menu.add(e.path, e.sc, e.flags)(_ => quitCb())
        else menu.addItem(e.path, e.sc, e.flags)
      menu.at(i).foreach { m =>
        e.rename.foreach(m.label = _)
        e.setup(m)
      }
      i -> e.sc
    }.toMap

  def testCb(menu: MenuExt): Unit =
    menu.mvalue match
      case None => gTty.append("NULL\n")
      case Some(m) =>
        val label = m.label.getOrElse("")
        shortcuts.getOrElse(key(menu), Map.empty).get(menu.value).filter(_ != Shortcut.None) match
          case Some(sc) => gTty.append(s"$label - ${Draw.shortcutLabel(sc)}\n")
          case None     => gTty.append(s"$label\n")

  def quitCb(): Unit = App.quit() // exit(0)

  def windowCb(w: Widget): Unit =
    println("window callback called") // end of program, so stdout instead of G_tty
    w.hide()

  def menuLinespacingCb(fvs: ValueSlider): Unit =
    App.menuLinespacing = fvs.value.toInt // takes effect when someone opens a new menu..

  // macOS: the menu in the window or in the system menu bar
  var menubar: MenuBar           = null
  var smenubar: SysMenuBar | Null = null
  def menuLocationCb(ch: Choice): Unit =
    if ch.value == 1 then // switch to system menu bar
      menubar.hide()
      val s = SysMenuBar(0, 0, 0, 30)
      shortcuts(key(s)) = build(s, menutable)
      // the toggles' states, item by item. Only the table's items: on macOS FLTK adds a
      // "Window" menu after them, once per program (src/Fl_MacOS_Sys_Menu_Bar.mm:608-635).
      for i <- 0 until menubar.size - 1 do s.setMode(i, menubar.mode(i))
      s.setCallback(_ => testCb(s))
      smenubar = s
    else smenubar match // switch to window menu bar
      case s: SysMenuBar =>
        for i <- 0 until menubar.size - 1 do menubar.setMode(i, s.mode(i))
        shortcuts.remove(key(s))
        // queued until the event loop runs: a new system menu bar in this same callback
        // would throw (FINDINGS 8.12); the next switch is a later callback
        s.delete()
        smenubar = null
        menubar.show()
      case null => ()

  def aboutCb(): Unit = Dialog.message("The menubar test app.")

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(Width, 400 + TerminalHeight, "")

    FlSchemeChoice(300, 50, 100, 25, "&scheme")

    gTty = Terminal(0, 400, Width, TerminalHeight, "")

    window.setCallback(windowCb)
    menubar = MenuBar(0, 0, Width, 30, "")
    shortcuts(key(menubar)) = build(menubar, menutable)
    menubar.setCallback(_ => testCb(menubar))
    val mb1 = MenuButton(100, 100, 120, 25, "&menubutton")
    shortcuts(key(mb1)) = build(mb1, pulldown)
    mb1.tooltip = "this is a menu button"
    mb1.setCallback(_ => testCb(mb1))
    val ch = Choice(300, 100, 80, 25, "&choice:")
    shortcuts(key(ch)) = build(ch, pulldown)
    ch.tooltip = "this is a choice menu"
    ch.setCallback(_ => testCb(ch))
    val mb = MenuButton(0, 0, Width, 400, "&popup")
    mb.popupType = MenuButtonType.Popup3
    val all = build(mb, menutable)
    // delete the "File" submenu: it and its items go, so the indices after it move up
    val fileEnd = mb.findIndex("&Edit")
    mb.remove(1)
    val removed = fileEnd - mb.findIndex("&Edit")
    shortcuts(key(mb)) = all.collect { case (i, sc) if i < 1 => i -> sc; case (i, sc) if i >= fileEnd => (i - removed) -> sc }
    mb.setCallback(_ => testCb(mb))
    Frame(200, 200, 200, 100, "Press right button\nfor a pop-up menu")
    window.resizable(mb)
    window.sizeRange(300, 400, 0, 400 + TerminalHeight)
    if scala.scalanative.meta.LinktimeInfo.isMac then
      val ch2 = Choice(500, 100, 150, 25, "Use:")
      val _ = ch2.addItem("Fl_Menu_Bar")
      val _ = ch2.addItem("Fl_Sys_Menu_Bar")
      ch2.setCallback(_ => menuLocationCb(ch2))
      ch2.value = 1
      menuLocationCb(ch2)

    val slider = ValueSlider(500, 150, 150, 20, "Fl::menu_linespacing()")
    slider.tooltip = "Changes the line spacing between all menu items"
    slider.typeCode = 1 // FL_HOR_SLIDER
    slider.value = App.menuLinespacing
    slider.color = Color(46)
    slider.selectionColor = Color(1)
    slider.align = Align.Left
    slider.setBounds(0.1, 50.0)
    slider.setStep(1.0)
    slider.setCallback(menuLinespacingCb)

    window.end()

    MacAppMenu.setAboutCallback(() => aboutCb()) // Fl_Sys_Menu_Bar::about
    window.show()
    App.run()
