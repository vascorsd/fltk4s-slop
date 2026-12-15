import cats.effect.{IO, Ref}
import cats.syntax.all.*
import scala.concurrent.duration.*

import fltk.*

object Main extends FltkApp.Simple:

  def run(gui: Gui): IO[Unit] =
    val ui =
      for
        win    <- gui.window(420, 270, "Scala Native + FLTK + cats-effect")
        uptime <- win.frame(10, 10, 400, 30)
        name   <- win.input(110, 60, 200, 30, "Your name:")
        greet  <- win.frame(10, 100, 400, 60, "Type a name and click the button")
        button <- win.button(160, 190, 100, 40, "Greet")
      yield (win, uptime, name, greet, button)

    gui.setScheme(Scheme.Gtk) >> ui.use { (win, uptime, name, greet, button) =>
      for
        clicks <- Ref[IO].of(0)
        _      <- greet.setLabelSize(18)
        _      <- name.onChange(name.value.flatMap(n => win.setLabel(s"Hello $n")))
        _      <- button.onClick:
                    for
                      n   <- clicks.updateAndGet(_ + 1)
                      who <- name.value.map(_.trim)
                      _   <- greet.setLabel(s"Hello, ${if who.isEmpty then "stranger" else who}! (#$n)")
                    yield ()
        _      <- win.show
        // Background fiber updating the UI, cancelled when the window closes.
        _      <- ticker(uptime).background.surround(win.closeRequested)
      yield ()
    }

  def ticker(label: Frame): IO[Nothing] =
    IO.monotonic.flatMap { start =>
      (IO.monotonic.flatMap(now => label.setLabel(s"Running for ${(now - start).toSeconds}s"))
        >> IO.sleep(1.second)).foreverM
    }
