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
import org.beangle.ids.mfa.{MfaMethod, MfaPolicyProvider, MfaQrCodeRenderer as QrCodeRenderer,
  MfaSmsChallengeService, MfaWebAuthnService}
import org.beangle.security.mfa.{MfaSecretCipher, TotpSecretGenerator, TotpService, TotpVerifyResult}
import scala.compiletime.uninitialized

import java.security.SecureRandom
import java.util.Base64
import scala.util.control.NonFatal

/** 用户自助开启、重新绑定和关闭二次验证。 */
final case class MfaBindingSetup(pendingToken: String, secretText: String, qrDataUri: String)

/** WebAuthn 注册参数；pendingToken 只保存加密后的 challenge 和有效期。 */
final case class MfaWebAuthnSetup(pendingToken: String, optionsJson: String)

class MfaSelfService {

  var policyProvider: MfaPolicyProvider = uninitialized
  var credentialService: MfaCredentialService = uninitialized
  var smsChallengeService: MfaSmsChallengeService = uninitialized
  var cipher: MfaSecretCipher = uninitialized
  var secretGenerator: TotpSecretGenerator = uninitialized
  var totpService: TotpService = uninitialized
  var qrRenderer: QrCodeRenderer = uninitialized
  var webAuthnService: MfaWebAuthnService = uninitialized

  private val random = new SecureRandom()
  private val webAuthnPendingTtlMillis = 10 * 60 * 1000L

  def capabilityEnabled: Boolean = policyProvider.enabled

  def required: Boolean = policyProvider match {
    case policy: EmsMfaPolicy => policy.required
    case _ => false
  }

  def totpEnabled: Boolean = capabilityEnabled && policyProvider.methods.contains(MfaMethod.Totp)

  def webauthnEnabled: Boolean = {
    capabilityEnabled && policyProvider.methods.contains(MfaMethod.Webauthn) &&
      policyProvider.webauthn.nonEmpty && null != webAuthnService && null != credentialService
  }

  def methods: Seq[MfaMethod] = policyProvider.methods.toSeq.sortBy(_.ordinal)

  def availableMethods(username: String): Seq[MfaMethod] = {
    methods.filter {
      case MfaMethod.Totp => totpEnabled
      case MfaMethod.Sms => smsAvailable(username)
      case MfaMethod.Webauthn => webauthnEnabled
    }
  }

  def userEnabled(username: String): Boolean = credentialService.isEnabled(username)

  def smsAvailable(username: String): Boolean = {
    capabilityEnabled && policyProvider.methods.contains(MfaMethod.Sms) && smsChallengeService.available(username)
  }

  def smsMobile(username: String): Option[String] = {
    if (smsAvailable(username)) smsChallengeService.mobileOf(username).map(info => smsChallengeService.mask(info.mobile))
    else None
  }

  def canEnable(username: String): Boolean = totpEnabled || smsAvailable(username) || webauthnEnabled

  def bindings(username: String): Seq[MfaBindingInfo] = credentialService.bindings(username)

  def setup(username: String): Either[String, MfaBindingSetup] = {
    if (!totpEnabled) {
      Left("系统当前未开通动态验证码二次验证")
    } else {
      val secret = secretGenerator.generate()
      val secretText = Base32.encode(secret)
      val pendingToken = cipher.encrypt(secretText)
      val qrDataUri = qrRenderer.dataUri(
        qrRenderer.otpauthUrl(policyProvider.issuer, username, secret)
      )
      Right(MfaBindingSetup(pendingToken, secretText, qrDataUri))
    }
  }

  def confirm(username: String, pendingToken: String, code: String): Either[String, Unit] = {
    if (!totpEnabled) {
      Left("系统当前未开通动态验证码二次验证")
    } else {
      val secret =
        try Base32.decode(cipher.decrypt(pendingToken))
        catch {
          case _: Throwable => return Left("绑定信息已失效，请重新开始")
        }
      totpService.verify(username + ":bind", secret, code) match {
        case TotpVerifyResult.Ok =>
          if (credentialService.bindTotp(username, secret)) Right(())
          else Left("用户不存在，无法完成绑定")
        case TotpVerifyResult.Invalid => Left("验证码错误，请重新输入")
        case TotpVerifyResult.Replay => Left("验证码已使用，请等待验证器刷新后重试")
      }
    }
  }

  def webauthnRegisterOptions(username: String): Either[String, MfaWebAuthnSetup] = {
    if (!webauthnEnabled) {
      Left("系统当前未开通安全密钥二次验证")
    } else {
      try {
        val setting = policyProvider.webauthn.get
        val challenge = randomChallenge()
        val existing = credentialService.webAuthnCredentials(username)
        val options = webAuthnService.registrationOptions(username, username, policyProvider.issuer,
          setting, challenge, existing)
        val pending = cipher.encrypt(s"$username\n${System.currentTimeMillis()}\n$challenge")
        Right(MfaWebAuthnSetup(pending, options))
      } catch {
        case NonFatal(_) => Left("无法生成安全密钥绑定参数，请稍后重试")
      }
    }
  }

  def confirmWebAuthn(username: String, pendingToken: String, responseJson: String,
                      name: String): Either[String, Unit] = {
    if (!webauthnEnabled) {
      Left("系统当前未开通安全密钥二次验证")
    } else if (null == responseJson || responseJson.trim.isEmpty) {
      Left("安全密钥没有返回有效数据，请重试")
    } else {
      val pending = parseWebAuthnPending(username, pendingToken)
      pending match {
        case None => Left("绑定信息已失效，请重新开始")
        case Some(challenge) =>
          val credentialName = Option(name).map(_.trim).filter(_.nonEmpty).getOrElse("安全密钥").take(100)
          try {
            webAuthnService.verifyRegistration(username, credentialName, responseJson,
              policyProvider.webauthn.get, challenge) match {
              case Left(error) => Left(error)
              case Right(credential) =>
                if (credentialService.bindWebAuthn(username, credential)) Right(())
                else Left("用户不存在，无法完成绑定")
            }
          } catch {
            case NonFatal(_) => Left("安全密钥绑定失败，请重试")
          }
      }
    }
  }

  /** 短信没有可绑定的凭证，只记录用户偏好。 */
  def enableBySms(username: String): Either[String, Unit] = {
    if (!capabilityEnabled) Left("系统当前未开通二次验证能力")
    else if (!smsAvailable(username)) Left("当前账户没有可用的短信二次验证方式")
    else if (credentialService.setEnabled(username, true)) Right(())
    else Left("用户不存在，无法开启二次验证")
  }

  def disable(username: String): Either[String, Boolean] = {
    if (required) Left("系统要求二次验证，不能关闭")
    else Right(credentialService.reset(username))
  }

  private def parseWebAuthnPending(username: String, pendingToken: String): Option[String] = {
    if null == pendingToken || pendingToken.trim.isEmpty then None
    else {
      try {
        val parts = cipher.decrypt(pendingToken).split("\n", 3)
        if parts.length != 3 || parts(0) != username then None
        else {
          val issuedAt = parts(1).toLong
          val now = System.currentTimeMillis()
          if issuedAt > now + 60000L || now - issuedAt > webAuthnPendingTtlMillis then None
          else Some(parts(2))
        }
      } catch {
        case NonFatal(_) => None
      }
    }
  }

  private def randomChallenge(): String = {
    val bytes = new Array[Byte](32)
    random.nextBytes(bytes)
    Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)
  }
}
