// Ported from FLTK `src/Fl_Scheme_Choice.cxx` (its behaviour, rebuilt from a Choice: cfltk doesn't bind it)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Scheme_Choice.cxx
//   Copyright 2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK's `Fl_Scheme_Choice` (src/Fl_Scheme_Choice.cxx), which cfltk doesn't
  * bind: a Choice listing the scheme names that sets `Fl::scheme()` when one
  * is picked, and shows the current scheme when it's shown, entered or
  * pushed. Used by the test/ ports that have one.
  */
private[fltktest] object FlSchemeChoice:
  /** `Fl_Scheme::names()`, in its order. */
  val schemes: Seq[(String, Scheme)] =
    Seq("base" -> Scheme.Base, "plastic" -> Scheme.Plastic, "gtk+" -> Scheme.Gtk, "gleam" -> Scheme.Gleam, "oxy" -> Scheme.Oxy)

  def apply(x: Int, y: Int, w: Int, h: Int, label: String): Choice =
    val c = Choice(x, y, w, h, label)
    schemes.foreach((name, _) => c.addItem(name))
    c.setCallback { c =>
      val picked = schemes(math.max(0, c.value))._2
      if App.scheme != picked then App.setScheme(picked) // only if it changed (Fl::is_scheme)
    }
    initValue(c)
    c.superHandleFirst(false) // init_value() before Fl_Choice::handle (which pops the menu up)
    // Fl_Scheme_Choice::handle returns 1 for these three events, or'ed with
    // Fl_Choice::handle's result. Here the hook must return false, or
    // Fl_Choice::handle wouldn't run at all; Fl_Choice already returns 1 for
    // push and enter, so only FL_SHOW reports 0 instead of 1, and FLTK
    // ignores what FL_SHOW returns (Fl_Group::handle, Fl_Widget::show).
    c.handle { (c, ev) =>
      if ev == Event.Show || ev == Event.Push || ev == Event.Enter then initValue(c)
      false
    }
    c

  /** `Fl_Scheme_Choice::init_value()`: show the current scheme. */
  def initValue(c: Choice): Unit =
    c.value = math.max(0, schemes.indexWhere(_._2 == App.scheme))
