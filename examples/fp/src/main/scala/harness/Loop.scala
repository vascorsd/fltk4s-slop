package harness

import cats.effect.{IO, Resource}
import fs2.Stream

/** `fltk.effect.Loop`, with its failures recorded in [[BackgroundErrors]],
  * which fails a smoke run even if nothing awaits `failed`.
  */
type Loop[S] = fltk.effect.Loop[S]

object Loop:
  def apply[S, Msg](init: S, messages: Stream[IO, Msg])(step: (S, Msg) => IO[S]): Resource[IO, Loop[S]] =
    fltk.effect.Loop(init, messages, BackgroundErrors.record)(step)
