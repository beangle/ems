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

package org.beangle.ems.app.cas

import org.beangle.commons.codec.binary.Hex
import org.beangle.ems.app.Ems

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 会话 HTTP 接口的请求签名。 */
object SessionRequestSignature {
  private val Algorithm = "HmacSHA256"

  /** 允许客户端时钟相对服务端快多少秒。 */
  val MaxFutureSeconds = 60L

  def sign(operation: String, sessionId: String, time: Long): String = {
    sign(operation, sessionId, time, Ems.key)
  }

  def sign(operation: String, sessionId: String, time: Long, secret: String): String = {
    val mac = Mac.getInstance(Algorithm)
    mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), Algorithm))
    val payload = s"$operation\n$sessionId\n$time"
    Hex.encode(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)))
  }

  def verify(operation: String, sessionId: String, time: Long, digest: String): Boolean = {
    verify(operation, sessionId, time, digest, Ems.key)
  }

  def verify(operation: String, sessionId: String, time: Long, digest: String, secret: String): Boolean = {
    if (digest == null || digest.isEmpty) return false
    val expected = sign(operation, sessionId, time, secret)
    MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII), digest.getBytes(StandardCharsets.US_ASCII))
  }

  def acceptableTime(time: Long, now: Long): Boolean = {
    time > 0 && time <= now + MaxFutureSeconds
  }
}
