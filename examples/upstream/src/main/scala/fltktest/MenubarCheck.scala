package fltktest

import fltk.*
import harness.Find

/** Checks [[Menubar]] from outside: the menu bar's items and their states
  * (inactive, invisible, toggles and radio buttons set, fonts, label types
  * and colors, the 18 "shortcut" items, the empty and the huge submenus);
  * a pick is listed in the terminal with its shortcut, as
  * `fl_shortcut_label` writes it, from the menu bar, the popup (the same
  * menu without "File", so its indices moved), the menu button and the
  * choice; the slider sets `Fl::menu_linespacing()`; on macOS the menu moves
  * between the window and the system menu bar keeping the toggles; the
  * window callback prints and hides the window. Quit is never picked.
  */
object MenubarCheck extends harness.Example:
  def source = harness.Source.fltk("test/menubar.cxx")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Menubar.main(Array.empty))

  override def selfTest(): Unit =
    import _root_.fltktest.Menubar as P
    val win = Find.window
    val bar = P.menubar
    val Seq(mb1, popup) = Find.all[MenuButton].sortBy(_.w): @unchecked
    val ch = Find.labelled[Choice]("&choice:")
    def last = P.gTty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList.last
    def item(m: MenuExt, path: String): MenuItem =
      m.findItem(path).getOrElse(throw AssertionError(s"no '$path'"))
    def pick(m: MenuExt, path: String): String =
      Find.pickMenuItem(m, path)
      m.doCallback() // the items have no callbacks of their own: the menu's runs
      last
    def label(sc: Shortcut) = Draw.shortcutLabel(sc)

    // the menu bar's items
    assert(bar.at(0).exists(m => m.label.contains("foo") && !m.active), "foo")
    assert(!item(bar, "&File/&Open").active && item(bar, "&Edit/Inactive").active == false)
    assert(!item(bar, "&Edit/Invisible").visible && !item(bar, "Invisible").visible && !item(bar, "&Inactive").active)
    val first = bar.findIndex("&File/shortcut")
    assert(first > 0 && (first until first + 18).forall(i => bar.text(i).contains("shortcut")) && !bar.text(first + 18).contains("shortcut"),
      s"shortcut items from $first")
    assert(item(bar, "&Checkbox/&Delta").value && !item(bar, "&Checkbox/&Alpha").value && item(bar, "&Radio/&Delta").value)
    assert(item(bar, "&Checkbox/Red").labelColor == Color(1) && item(bar, "&Radio/Red").labelColor != Color(1))
    assert(item(bar, "&Font/Bold").labelFont == Font(1) && item(bar, "&Font/Small").labelFont == Font(3) &&
      item(bar, "&Font/Small").labelSize == 10 && item(bar, "&Font/Emboss").labelType == LabelType.Embossed)
    // MenuItem.size counts from the title itself to the first terminator (cfltk's
    // Fl_Menu_Item_children): the title and its items
    assert(item(bar, "E&mpty").isSubmenu && item(bar, "E&mpty").size == 1, s"E&mpty: ${item(bar, "E&mpty").size}")
    assert(item(bar, "&Huge").size == 1 + 99 && bar.findIndex("&Huge/item 98") > 0)
    assert(item(bar, "&Inactive").size == 1 + 2 && bar.text(bar.findIndex("&Inactive") + 1).contains("A very long menu item"))

    // picks, listed with their shortcuts
    assert(pick(bar, "&Edit/Undo") == s"Undo - ${label(Shortcut.Alt | 'z')}", last)
    assert(pick(bar, "&Edit/Preferences") == "Preferences", last)
    bar.value = first + 2
    bar.doCallback()
    assert(last == s"shortcut - ${label(Shortcut.Ctrl | 'a')}", last)
    assert(pick(bar, "&Checkbox/&Alpha") == s"&Alpha - ${label(Shortcut.key(Key.F(2)))}" && item(bar, "&Checkbox/&Alpha").value, last)
    assert(pick(bar, "&International/Euro currency") == s"Euro currency - ${label(Shortcut.Command | Shortcut(0x20ac))}", last)

    // the popup: no File, and the shortcuts still match their items
    assert(popup.popupType == MenuButtonType.Popup3 && popup.findIndex("&File") == -1, "popup")
    assert(popup.size == bar.size - (bar.findIndex("&Edit") - 1), s"popup ${popup.size}, bar ${bar.size}")
    assert(pick(popup, "&Edit/Redo") == s"Redo - ${label(Shortcut.Alt | 'r')}", last)
    assert(pick(popup, "&Checkbox/&Alpha") == s"&Alpha - ${label(Shortcut.key(Key.F(2)))}", last)
    assert(pick(popup, "&Huge/item 7") == "item 7", last)

    // the menu button and the choice
    assert(pick(mb1, "Green") == s"Green - ${label(Shortcut.Alt | 'g')}", last)
    assert(pick(ch, "&Charm") == s"&Charm - ${label(Shortcut.Alt | 'c')}" && ch.value == 4, last)
    assert(!item(ch, "Strange").active)

    // the line spacing slider
    val slider = Find.labelled[ValueSlider]("Fl::menu_linespacing()")
    val spacing = App.menuLinespacing
    assert(slider.value == spacing && slider.maximum == 50.0, s"slider ${slider.value}, spacing $spacing")
    slider.value = 10; slider.doCallback()
    assert(App.menuLinespacing == 10)
    slider.value = spacing; slider.doCallback()

    // macOS: the system menu bar (where it starts) and back, with the toggles
    if scala.scalanative.meta.LinktimeInfo.isMac then
      val use = Find.labelled[Choice]("Use:")
      val sys = P.smenubar match { case s: SysMenuBar => s; case null => throw AssertionError("no system menu bar") }
      // the same items, and FLTK's "Window" menu after them (src/Fl_MacOS_Sys_Menu_Bar.mm:608-635)
      assert(use.value == 1 && !bar.visible && (0 until bar.size - 1).forall(i => sys.text(i) == bar.text(i)) &&
        sys.text(bar.size - 1).contains("Window"), s"starts in the system menu bar: ${use.value} ${bar.visible} ${sys.size} ${bar.size}")
      item(sys, "&Checkbox/&Beta").set()
      use.value = 0; use.doCallback()
      assert(bar.visible && P.smenubar == null && item(bar, "&Checkbox/&Beta").value, "back in the window, Beta set")
      // the deleted system menu bar is only queued for deletion until the event loop runs:
      // a new one before then would delete it twice (FINDINGS 8.12)
      App.waitFor(0.05)
      use.value = 1; use.doCallback()
      P.smenubar match
        case s: SysMenuBar => assert(!bar.visible && item(s, "&Checkbox/&Beta").value, "Beta not carried over")
        case null          => throw AssertionError("no system menu bar again")
    else assert(Find.all[Choice].forall(_.label != "Use:") && bar.visible)

    // the window callback: prints, and hides the window (shown again here, for the rest)
    win.doCallback()
    assert(!win.shown && Find.printed.contains("window callback called"), Find.printed.toString)
    win.show()
