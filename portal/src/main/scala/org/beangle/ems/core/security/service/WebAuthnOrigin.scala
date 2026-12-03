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

import org.beangle.ids.mfa.MfaWebAuthnSetting

import java.net.URI

/** Resolves the WebAuthn relying party from the public EMS base URL.
 *
 *  WebAuthn is intentionally disabled rather than guessed when the deployment URL
 *  cannot produce a stable https origin and a domain rpId.
 */
object WebAuthnOrigin {

  def resolve(base: String, cas: String, portal: String): Either[String, MfaWebAuthnSetting] = {
    parse(base).flatMap { setting =>
      if !sameOrigin(base, cas) then Left("cas 与 base 不是同一来源")
      else if !sameOrigin(base, portal) then Left("portal 与 base 不是同一来源")
      else Right(setting)
    }
  }

  def parse(value: String): Either[String, MfaWebAuthnSetting] = {
    if null == value || value.trim.isEmpty then Left("base 为空")
    else {
      val uri = try URI.create(value.trim) catch {
        case _: IllegalArgumentException => return Left("base 不是合法 URL")
      }
      val scheme = Option(uri.getScheme).map(_.toLowerCase).getOrElse("")
      val host = Option(uri.getHost).map(_.toLowerCase).getOrElse("")
      if scheme != "https" then Left("base 必须使用 https")
      else if null != uri.getRawUserInfo then Left("base 不能包含用户信息")
      else if null != uri.getRawQuery || null != uri.getRawFragment then Left("base 不能包含查询参数或锚点")
      else if uri.getPort != -1 then Left("base 不能带端口")
      else if !validHost(host) then Left("base 必须使用域名，不能是 localhost、单机名或 IP")
      else Right(MfaWebAuthnSetting(s"https://$host", host))
    }
  }

  private def sameOrigin(base: String, other: String): Boolean = {
    (originOf(base), originOf(other)) match {
      case (Some(expected), Some(actual)) => expected == actual
      case _ => false
    }
  }

  private def originOf(value: String): Option[String] = {
    if null == value || value.trim.isEmpty then None
    else {
      val uri = try URI.create(value.trim) catch { case _: IllegalArgumentException => return None }
      val scheme = Option(uri.getScheme).map(_.toLowerCase)
      val host = Option(uri.getHost).map(_.toLowerCase).filter(validHost)
      val port = uri.getPort
      if scheme.contains("https") && host.nonEmpty && (port == -1 || port == 443) then {
        Some(s"https://${host.get}")
      } else None
    }
  }

  private def validHost(host: String): Boolean = {
    host.nonEmpty &&
      !host.startsWith(".") && !host.endsWith(".") &&
      host.contains(".") && !host.contains(":") &&
      !host.equals("localhost") && !host.endsWith(".localhost") &&
      !host.matches("\\d{1,3}(\\.\\d{1,3}){3}")
  }
}
