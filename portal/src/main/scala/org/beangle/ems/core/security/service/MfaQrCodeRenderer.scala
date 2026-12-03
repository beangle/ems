/*
 * Copyright (C) 2005, The Beangle Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.beangle.ems.core.security.service

import com.google.zxing.client.j2se.MatrixToImageWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.{BarcodeFormat, EncodeHintType, MultiFormatWriter}
import org.beangle.commons.codec.binary.{Base32, Base64}

import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util as ju
import javax.imageio.ImageIO

/** `otpauth://` 生成与二维码渲染的唯一适配器。
 *
 *  Action 与 TOTP 校验服务都不直接接触二维码库；需要二维码的页面只消费这里生成的 data URI。
 */
class MfaQrCodeRenderer extends org.beangle.ids.mfa.MfaQrCodeRenderer {

  var size: Int = 240

  private val hints = new ju.HashMap[EncodeHintType, Any]
  hints.put(EncodeHintType.CHARACTER_SET, "utf-8")
  hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
  hints.put(EncodeHintType.MARGIN, 1)

  override def otpauthUrl(issuer: String, account: String, secret: Array[Byte]): String = {
    val label = encode(issuer) + ":" + encode(account)
    val params = Map(
      "secret" -> Base32.encode(secret),
      "issuer" -> encode(issuer),
      "algorithm" -> "SHA1",
      "digits" -> "6",
      "period" -> "30"
    )
    "otpauth://totp/" + label + "?" + params.map { case (k, v) => k + "=" + v }.mkString("&")
  }

  def renderPng(content: String): Array[Byte] = {
    val matrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    val image = MatrixToImageWriter.toBufferedImage(matrix)
    val out = new ByteArrayOutputStream()
    ImageIO.write(image, "PNG", out)
    out.toByteArray
  }

  override def dataUri(content: String): String = {
    // TODO Base64 可能存在提前优化风险，目前仅用于二维码 data URI，不用于密钥、令牌等敏感数据。
    "data:image/png;base64," + Base64.encode(renderPng(content))
  }

  private def encode(text: String): String = {
    URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20")
  }
}
