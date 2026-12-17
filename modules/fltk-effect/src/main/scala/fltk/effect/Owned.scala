package fltk.effect

import cats.effect.{IO, Resource}

extension (gui: Gui)
  /** A core object that must be freed on the GUI thread (a `TextBuffer`, an
    * image, a file chooser, an offscreen surface...): made by `create` on the
    * GUI thread, closed there on release.
    *
    * Acquire it before the widgets that use it, so they are deleted first
    * (a `TextBuffer` can't be closed while a display shows it).
    */
  def owned[A <: AutoCloseable](create: => A): Resource[IO, A] =
    Resource.make(gui.exec(create))(a => gui.exec(a.close()))
