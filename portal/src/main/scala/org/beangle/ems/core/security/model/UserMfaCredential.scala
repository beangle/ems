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

/** 用户已确认的第二因素凭证。v1 只有 TOTP；短信不落库。
 *
 *  secretCipher 为 AES-GCM 加密后的 `v1:base64(iv):base64(ciphertext+tag)`，禁止明文。
 */
class UserMfaCredential extends LongId {

  /** 用户 */
  var user: User = uninitialized

  /** 方式，v1 只有 totp */
  var method: String = uninitialized

  /** 加密后的密钥 */
  var secretCipher: String = uninitialized

  /** 确认绑定时间 */
  var confirmedAt: Instant = uninitialized
}
