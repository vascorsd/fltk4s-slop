import scala.scalanative.unsafe.*
import fltk.sys.*
import fltk.sys.fl.*
import fltk.sys.window.*
import fltk.sys.frame.*
import fltk.sys.button.*

// Scala port of fltk-sys/examples/sys_simple.rs
object Main:
  private var clicks = 0

  // Must be a non-capturing function so Scala Native can turn it into a C
  // function pointer. State lives in the enclosing object instead.
  private val onClick: Fl_Callback = CFuncPtr2.fromScalaFunction {
    (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
      clicks += 1
      val box = data.asInstanceOf[Ptr[Fl_Box]]
      Zone:
        Fl_Box_set_label(box, toCString(s"Hello from Scala Native! ($clicks)"))
  }

  def main(args: Array[String]): Unit =
    Fl_init_all()
    Fl_register_images()
    Fl_lock()
    Fl_set_scheme(c"gtk+")

    val win = Fl_Window_new(100, 100, 400, 300, c"Scala Native + FLTK")
    val box = Fl_Box_new(0, 0, 400, 200, null)
    Fl_Box_set_label_size(box, 20)
    Fl_Box_set_label(box, c"Click the button")
    val but = Fl_Button_new(160, 220, 80, 40, c"Click")
    Fl_Window_end(win)
    Fl_Window_show(win)

    Fl_Button_set_callback(but, onClick, box.asInstanceOf[Ptr[Byte]])

    val _ = Fl_run()
