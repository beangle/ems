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

package org.beangle.ems.core.security.model

import org.beangle.data.model.LongId
import org.beangle.ems.core.user.model.User

import java.time.Instant
import scala.compiletime.uninitialized

/** 用户绑定的 WebAuthn 安全密钥或平台指纹凭证。
 *
 *  credentialId 和 attestationObject 以 base64url 保存；attestationObject 内含公钥。
 */
class UserMfaWebAuthnCredential extends LongId {

  /** 用户 */
  var user: User = uninitialized

  /** 浏览器生成的凭证 ID（base64url） */
  var credentialId: String = uninitialized

  /** 注册时返回的 attestation object（base64url） */
  var attestationObject: String = uninitialized

  /** 认证器签名计数器 */
  var counter: Long = uninitialized

  /** 认证器支持的传输方式，逗号分隔 */
  var transports: Option[String] = None

  /** 认证器 AAGUID */
  var aaguid: Option[String] = None

  /** 用户可辨认的设备名称 */
  var name: String = uninitialized

  /** 确认绑定时间 */
  var confirmedAt: Instant = uninitialized

  /** 最近一次使用时间 */
  var lastUsedAt: Option[Instant] = None
}
