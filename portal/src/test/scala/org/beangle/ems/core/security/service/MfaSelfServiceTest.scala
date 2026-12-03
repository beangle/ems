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
import org.beangle.ids.mfa.{MfaMethod, MfaPolicyProvider, MfaQrCodeRenderer, MfaSmsChallengeService,
  MfaWebAuthnAuthentication, MfaWebAuthnCredential, MfaWebAuthnService, MfaWebAuthnSetting}
import org.beangle.security.mfa.{MfaSecretCipher, TotpSecretGenerator, TotpService}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.time.Instant

class MfaSelfServiceTest extends AnyFunSuite, Matchers {

  private class FakePolicy(capabilityEnabled: Boolean, enabledMethods: Set[MfaMethod],
                           policyRequired: Boolean = false,
                           webAuthnSetting: Option[MfaWebAuthnSetting] = None)
    extends MfaPolicyProvider, EmsMfaPolicy {
    override def enabled: Boolean = capabilityEnabled
    override def methods: Set[MfaMethod] = enabledMethods
    override def issuer: String = "Test Issuer"
    override def required: Boolean = policyRequired
    override def webauthn: Option[MfaWebAuthnSetting] = webAuthnSetting
  }

  private class FakeCredentials extends MfaCredentialService {
    var bound = false
    var preferenceEnabled = false
    var secret: Option[Array[Byte]] = None
    var visibleBindings: Seq[MfaBindingInfo] = Seq.empty
    var webAuthnCredential: Option[MfaWebAuthnCredential] = None

    override def bindings(username: String): Seq[MfaBindingInfo] = visibleBindings
    override def hasTotp(username: String): Boolean = bound
    override def hasWebAuthn(username: String): Boolean = webAuthnCredential.nonEmpty
    override def webAuthnCredentials(username: String): Seq[MfaWebAuthnCredential] = webAuthnCredential.toSeq
    override def isEnabled(username: String): Boolean = preferenceEnabled
    override def setEnabled(username: String, enabled: Boolean): Boolean = {
      preferenceEnabled = enabled
      true
    }
    override def bindTotp(username: String, raw: Array[Byte]): Boolean = {
      bound = true
      preferenceEnabled = true
      secret = Some(raw)
      true
    }
    override def bindWebAuthn(username: String, credential: MfaWebAuthnCredential): Boolean = {
      webAuthnCredential = Some(credential)
      preferenceEnabled = true
      true
    }
    override def updateWebAuthnCounter(username: String, credentialId: Array[Byte], counter: Long,
                                       usedAt: Instant): Boolean = true
    override def reset(username: String): Boolean = {
      val removed = bound || preferenceEnabled || webAuthnCredential.nonEmpty
      bound = false
      preferenceEnabled = false
      secret = None
      webAuthnCredential = None
      removed
    }
  }

  private class FakeWebAuthn extends MfaWebAuthnService {
    var registeredName: String = ""

    override def registrationOptions(username: String, displayName: String, rpName: String,
                                     setting: MfaWebAuthnSetting, challenge: String,
                                     exclude: Seq[MfaWebAuthnCredential]): String = """{"challenge":"test"}"""

    override def authenticationOptions(username: String, setting: MfaWebAuthnSetting, challenge: String,
                                       credentials: Seq[MfaWebAuthnCredential]): String = """{"challenge":"test"}"""

    override def verifyRegistration(username: String, credentialName: String, responseJson: String,
                                    setting: MfaWebAuthnSetting, challenge: String): Either[String, MfaWebAuthnCredential] = {
      registeredName = credentialName
      Right(MfaWebAuthnCredential(Array[Byte](1, 2, 3), Array[Byte](4, 5, 6), 0,
        Seq("internal"), "aaguid", credentialName))
    }

    override def verifyAuthentication(username: String, responseJson: String, setting: MfaWebAuthnSetting,
                                      challenge: String,
                                      credentials: Seq[MfaWebAuthnCredential]): Either[String, MfaWebAuthnAuthentication] = {
      Left("not used")
    }
  }

  private class FakeQr extends MfaQrCodeRenderer {
    override def otpauthUrl(issuer: String, account: String, secret: Array[Byte]): String = "otpauth://totp/test"
    override def dataUri(content: String): String = "data:image/png;base64,stub"
  }

  private class Fixture(enabled: Boolean, methods: Set[MfaMethod],
                        required: Boolean = false, smsAvailable: Boolean = false,
                        webAuthn: Boolean = false) {
    val credentials = new FakeCredentials
    val totpService = new TotpService
    totpService.replayCache = TotpService.inMemory()
    val fakeWebAuthn = new FakeWebAuthn
    val service = new MfaSelfService
    val setting = if webAuthn then Some(MfaWebAuthnSetting("https://ems.example.edu.cn", "ems.example.edu.cn")) else None
    service.policyProvider = new FakePolicy(enabled, methods, required, setting)
    service.credentialService = credentials
    service.smsChallengeService = new MfaSmsChallengeService("unit-test-self-service") {
      override def available(username: String): Boolean = smsAvailable
    }
    service.cipher = new MfaSecretCipher("unit-test-self-service")
    service.secretGenerator = new TotpSecretGenerator
    service.totpService = totpService
    service.qrRenderer = new FakeQr
    if webAuthn then service.webAuthnService = fakeWebAuthn
  }

  test("setup and confirm bind a totp credential") {
    val f = new Fixture(true, Set(MfaMethod.Totp))
    val setup = f.service.setup("alice").toOption.get
    val secret = Base32.decode(setup.secretText)
    val now = System.currentTimeMillis()
    f.totpService.clock = () => now

    f.service.confirm("alice", setup.pendingToken, f.totpService.codeAt(secret, now)) should be(Right(()))
    f.credentials.bound should be(true)
    f.credentials.secret.map(_.toSeq) should be(Some(secret.toSeq))
  }

  test("wrong totp code does not bind") {
    val f = new Fixture(true, Set(MfaMethod.Totp))
    val setup = f.service.setup("alice").toOption.get

    f.service.confirm("alice", setup.pendingToken, "000000").isLeft should be(true)
    f.credentials.bound should be(false)
  }

  test("disabled capability cannot start a binding") {
    val f = new Fixture(false, Set(MfaMethod.Totp))

    f.service.setup("alice").isLeft should be(true)
  }

  test("sms-only capability cannot start a totp binding") {
    val f = new Fixture(true, Set(MfaMethod.Sms))

    f.service.setup("alice").isLeft should be(true)
  }

  test("disable removes the current binding") {
    val f = new Fixture(true, Set(MfaMethod.Totp))
    f.credentials.bound = true
    f.credentials.preferenceEnabled = true

    f.service.disable("alice") should be(Right(true))
    f.credentials.bound should be(false)
    f.credentials.preferenceEnabled should be(false)
  }

  test("required policy prevents users from disabling mfa") {
    val f = new Fixture(true, Set(MfaMethod.Totp), required = true)
    f.credentials.bound = true
    f.credentials.preferenceEnabled = true

    f.service.disable("alice") should be(Left("系统要求二次验证，不能关闭"))
    f.credentials.bound should be(true)
    f.credentials.preferenceEnabled should be(true)
  }

  test("sms-only capability can be enabled without a totp binding") {
    val f = new Fixture(true, Set(MfaMethod.Sms), smsAvailable = true)

    f.service.enableBySms("alice") should be(Right(()))
    f.credentials.preferenceEnabled should be(true)
  }

  test("sms enable is rejected when the account has no usable mobile") {
    val f = new Fixture(true, Set(MfaMethod.Sms), smsAvailable = false)

    f.service.enableBySms("alice") should be(Left("当前账户没有可用的短信二次验证方式"))
    f.credentials.preferenceEnabled should be(false)
  }

  test("webauthn options and confirm bind a named credential") {
    val f = new Fixture(true, Set(MfaMethod.Webauthn), webAuthn = true)

    val setup = f.service.webauthnRegisterOptions("alice").toOption.get
    setup.optionsJson should include("challenge")

    f.service.confirmWebAuthn("alice", setup.pendingToken, """{"id":"test"}""", "我的指纹") should be(Right(()))
    f.credentials.webAuthnCredential.map(_.name) should be(Some("我的指纹"))
    f.credentials.preferenceEnabled should be(true)
  }

  test("webauthn pending token is bound to the current user") {
    val f = new Fixture(true, Set(MfaMethod.Webauthn), webAuthn = true)
    val setup = f.service.webauthnRegisterOptions("alice").toOption.get

    f.service.confirmWebAuthn("bob", setup.pendingToken, """{"id":"test"}""", "my key") should be(
      Left("绑定信息已失效，请重新开始"))
  }

  test("webauthn needs both policy setting and service") {
    val f = new Fixture(true, Set(MfaMethod.Webauthn), webAuthn = false)

    f.service.webauthnEnabled should be(false)
    f.service.webauthnRegisterOptions("alice") should be(Left("系统当前未开通安全密钥二次验证"))
  }
}
