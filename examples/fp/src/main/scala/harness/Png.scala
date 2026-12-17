// Copied from examples/upstream/src/main/scala/harness/Png.scala (the fp project doesn't depend on it).
package harness

import java.io.{ByteArrayOutputStream, DataOutputStream, FileOutputStream}
import java.util.zip.{CRC32, Deflater, DeflaterOutputStream}

/** Minimal PNG encoder (8-bit gray/gray+alpha/RGB/RGBA, no filtering). */
object Png:
  def write(path: String, w: Int, h: Int, depth: Int, pixels: Array[Byte]): Unit =
    require(depth >= 1 && depth <= 4 && pixels.length >= w * h * depth, s"bad image $w x $h x $depth")
    val colorType = depth match
      case 1 => 0 // gray
      case 2 => 4 // gray + alpha
      case 3 => 2 // RGB
      case _ => 6 // RGBA
    val raw = ByteArrayOutputStream()
    val z   = DeflaterOutputStream(raw, Deflater(9))
    for y <- 0 until h do
      z.write(0) // filter: none
      z.write(pixels, y * w * depth, w * depth)
    z.close()
    val out = DataOutputStream(FileOutputStream(path))
    try
      out.write(Array[Byte](0x89.toByte, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a))
      def chunk(kind: String, data: Array[Byte]): Unit =
        out.writeInt(data.length)
        val k = kind.getBytes("US-ASCII")
        out.write(k); out.write(data)
        val crc = CRC32(); crc.update(k); crc.update(data)
        out.writeInt(crc.getValue.toInt)
      val ihdr = ByteArrayOutputStream()
      val d    = DataOutputStream(ihdr)
      d.writeInt(w); d.writeInt(h); d.writeByte(8); d.writeByte(colorType); d.writeByte(0); d.writeByte(0); d.writeByte(0)
      chunk("IHDR", ihdr.toByteArray)
      chunk("IDAT", raw.toByteArray)
      chunk("IEND", Array.emptyByteArray)
    finally out.close()
