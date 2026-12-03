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
import org.beangle.ems.core.security.model.{UserMfaCredential, UserMfaWebAuthnCredential}
import org.beangle.ems.core.user.service.UserService
import org.beangle.ids.mfa.{MfaCredentialStore, MfaMethod, MfaWebAuthnCredential, MfaWebAuthnCredentialStore}
import org.beangle.security.mfa.MfaSecretCipher
import scala.compiletime.uninitialized

import java.time.Instant
import java.util.Base64
import scala.util.control.NonFatal

/** 管理页面展示用的二次验证绑定信息，不包含密钥。 */
final case class MfaBindingInfo(method: String, label: String, confirmedAt: Instant)

/** 用户自愿开启二次验证的偏好。短信没有绑定物，因此必须单独持久化。 */
trait MfaPreferenceStore {
  def isEnabled(username: String): Boolean
}

/** 二次验证凭证的绑定、读取与管理员重置。 */
class MfaCredentialService extends MfaCredentialStore, MfaPreferenceStore, MfaWebAuthnCredentialStore {

  var entityDao: EntityDao = uninitialized
  var userService: UserService = uninitialized
  var cipher: MfaSecretCipher = uninitialized

  private val base64UrlEncoder = Base64.getUrlEncoder.withoutPadding
  private val base64UrlDecoder = Base64.getUrlDecoder

  private def credentialsOf(username: String): Seq[UserMfaCredential] = {
    userService.get(username).toSeq.flatMap { user =>
      entityDao.findBy(classOf[UserMfaCredential], "user" -> user)
    }
  }

  private def webAuthnEntitiesOf(username: String): Seq[UserMfaWebAuthnCredential] = {
    userService.get(username).toSeq.flatMap { user =>
      entityDao.findBy(classOf[UserMfaWebAuthnCredential], "user" -> user)
    }
  }

  def find(username: String): Option[UserMfaCredential] = {
    credentialsOf(username).find(_.method == MfaMethod.Totp.text)
  }

  /** 用户全部已确认的二次验证绑定；按方式排序，供用户管理页面展示。 */
  def bindings(username: String): Seq[MfaBindingInfo] = {
    val totpBindings = credentialsOf(username).map { credential =>
      val label = MfaMethod.of(credential.method).map(_.label).getOrElse(credential.method)
      MfaBindingInfo(credential.method, label, credential.confirmedAt)
    }
    val webAuthnBindings = webAuthnEntitiesOf(username).map { credential =>
      val name = Option(credential.name).filter(_.nonEmpty).getOrElse("安全密钥")
      MfaBindingInfo(MfaMethod.Webauthn.text, s"${MfaMethod.Webauthn.label}（$name）", credential.confirmedAt)
    }
    (totpBindings ++ webAuthnBindings).sortBy(binding => (binding.method, binding.confirmedAt))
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

  override def hasWebAuthn(username: String): Boolean = webAuthnCredentials(username).nonEmpty

  override def webAuthnCredentials(username: String): Seq[MfaWebAuthnCredential] = {
    webAuthnEntitiesOf(username).flatMap { credential =>
      for {
        credentialId <- decode(credential.credentialId)
        attestationObject <- decode(credential.attestationObject)
      } yield MfaWebAuthnCredential(
        credentialId,
        attestationObject,
        credential.counter,
        credential.transports.toSeq.flatMap(_.split(",").toSeq.map(_.trim).filter(_.nonEmpty)),
        credential.aaguid.getOrElse(""),
        Option(credential.name).getOrElse("安全密钥"))
    }
  }

  override def bindWebAuthn(username: String, credential: MfaWebAuthnCredential): Boolean = {
    userService.get(username) match {
      case None => false
      case Some(user) =>
        val credentialId = encode(credential.credentialId)
        val entity = entityDao.findBy(classOf[UserMfaWebAuthnCredential],
          "user" -> user, "credentialId" -> credentialId).headOption.getOrElse {
          val created = new UserMfaWebAuthnCredential
          created.user = user
          created.credentialId = credentialId
          created
        }
        entity.attestationObject = encode(credential.attestationObject)
        entity.counter = credential.counter
        entity.transports = Option(credential.transports).filter(_.nonEmpty).map(_.mkString(","))
        entity.aaguid = Option(credential.aaguid).filter(_.nonEmpty)
        entity.name = Option(credential.name).filter(_.nonEmpty).getOrElse("安全密钥")
        entity.confirmedAt = Instant.now
        entity.lastUsedAt = None
        if !user.mfaEnabled then {
          user.mfaEnabled = true
          entityDao.saveOrUpdate(user)
        }
        entityDao.saveOrUpdate(entity)
        true
    }
  }

  override def updateWebAuthnCounter(username: String, credentialId: Array[Byte], counter: Long,
                                     usedAt: Instant): Boolean = {
    userService.get(username) match {
      case None => false
      case Some(user) =>
        val encodedId = encode(credentialId)
        entityDao.findBy(classOf[UserMfaWebAuthnCredential],
          "user" -> user, "credentialId" -> encodedId).headOption match {
          case None => false
          case Some(credential) =>
            credential.counter = math.max(credential.counter, counter)
            credential.lastUsedAt = Some(usedAt)
            entityDao.saveOrUpdate(credential)
            true
        }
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
    val webAuthnCredentials = webAuthnEntitiesOf(username)
    if (credentials.nonEmpty || webAuthnCredentials.nonEmpty) {
      entityDao.remove(credentials ++ webAuthnCredentials)
      changed = true
    }
    changed
  }

  private def encode(value: Array[Byte]): String = base64UrlEncoder.encodeToString(value)

  private def decode(value: String): Option[Array[Byte]] = {
    try Some(base64UrlDecoder.decode(value))
    catch {
      case NonFatal(_) => None
    }
  }
}
