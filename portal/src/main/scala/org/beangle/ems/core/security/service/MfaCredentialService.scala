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

import org.beangle.commons.codec.binary.Base32
import org.beangle.data.dao.EntityDao
import org.beangle.ems.core.security.model.UserMfaCredential
import org.beangle.ems.core.user.service.UserService
import org.beangle.ids.mfa.{MfaCredentialStore, MfaMethod}
import org.beangle.security.mfa.MfaSecretCipher
import scala.compiletime.uninitialized

import java.time.Instant

/** 管理页面展示用的二次验证绑定信息，不包含密钥。 */
final case class MfaBindingInfo(method: String, label: String, confirmedAt: Instant)

/** 用户自愿开启二次验证的偏好。短信没有绑定物，因此必须单独持久化。 */
trait MfaPreferenceStore {
  def isEnabled(username: String): Boolean
}

/** TOTP 凭证的绑定、读取与管理员重置。 */
class MfaCredentialService extends MfaCredentialStore, MfaPreferenceStore {

  var entityDao: EntityDao = uninitialized
  var userService: UserService = uninitialized
  var cipher: MfaSecretCipher = uninitialized

  private def credentialsOf(username: String): Seq[UserMfaCredential] = {
    userService.get(username).toSeq.flatMap { user =>
      entityDao.findBy(classOf[UserMfaCredential], "user" -> user)
    }
  }

  def find(username: String): Option[UserMfaCredential] = {
    credentialsOf(username).find(_.method == MfaMethod.Totp.text)
  }

  /** 用户全部已确认的二次验证绑定；按方式排序，供用户管理页面展示。 */
  def bindings(username: String): Seq[MfaBindingInfo] = {
    credentialsOf(username).map { credential =>
      val label = MfaMethod.of(credential.method).map(_.label).getOrElse(credential.method)
      MfaBindingInfo(credential.method, label, credential.confirmedAt)
    }.sortBy(_.method)
  }

  override def hasTotp(username: String): Boolean = find(username).nonEmpty

  override def isEnabled(username: String): Boolean = {
    userService.get(username).exists(_.mfaEnabled)
  }

  /** 记录用户主动开启或关闭二次验证。 */
  def setEnabled(username: String, enabled: Boolean): Boolean = {
    userService.get(username) match {
      case None => false
      case Some(user) =>
        if user.mfaEnabled != enabled then {
          user.mfaEnabled = enabled
          entityDao.saveOrUpdate(user)
        }
        true
    }
  }

  /** 解密后的原始密钥；失败时返回 None，不向外抛异常消息。 */
  override def secretOf(username: String): Option[Array[Byte]] = {
    find(username).flatMap { credential =>
      try Some(Base32.decode(cipher.decrypt(credential.secretCipher)))
      catch {
        case _: Throwable => None
      }
    }
  }

  /** 确认绑定后落库；同一用户同一方式只保留一条。 */
  override def bindTotp(username: String, secret: Array[Byte]): Boolean = {
    userService.get(username) match {
      case None => false
      case Some(user) =>
        val credential = entityDao.findBy(classOf[UserMfaCredential], "user" -> user, "method" -> MfaMethod.Totp.text).headOption
          .getOrElse {
            val created = new UserMfaCredential
            created.user = user
            created.method = MfaMethod.Totp.text
            created
          }
        credential.secretCipher = cipher.encrypt(Base32.encode(secret))
        credential.confirmedAt = Instant.now
        if !user.mfaEnabled then {
          user.mfaEnabled = true
          entityDao.saveOrUpdate(user)
        }
        entityDao.saveOrUpdate(credential)
        true
    }
  }

  /** 管理员重置：删除目标用户的全部二次验证凭证并关闭用户偏好，返回是否有变化。 */
  def reset(username: String): Boolean = {
    var changed = false
    userService.get(username) foreach { user =>
      if user.mfaEnabled then {
        user.mfaEnabled = false
        entityDao.saveOrUpdate(user)
        changed = true
      }
    }
    val credentials = credentialsOf(username)
    if (credentials.nonEmpty) {
      entityDao.remove(credentials)
      changed = true
    }
    changed
  }
}
