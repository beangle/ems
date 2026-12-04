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

package org.beangle.ems.cas.helper

import org.beangle.ems.core.config.model.{Domain, Org}
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.security.service.EmsMfaPolicy
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.mfa.{MfaMethod, MfaPolicyProvider}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class LoginSettingServiceTest extends AnyFunSuite, Matchers {

  test("expose branding and login capabilities together") {
    val setting = new CasSetting
    setting.remoteLoginUrl = Some("https://id.example.org/cas/login")
    setting.displayLoginSwitch = true
    setting.enableSmsLogin = true
    setting.enableQrcodeLogin = false
    setting.enableCaptcha = true

    val result = service(setting, mfaEnabled = true, Set(MfaMethod.Totp, MfaMethod.Sms)).get(isEn = false)

    result.branding.systemName should be("教学服务系统")
    result.remoteEnabled should be(true)
    result.displayLoginSwitch should be(true)
    result.smsEnabled should be(true)
    result.qrcodeEnabled should be(false)
    result.captchaEnabled should be(true)
    result.mfaEnabled should be(true)
    result.mfaMethods should be(Seq("sms", "totp"))
    result.mfaRequired should be(false)
  }

  test("report disabled remote and second factor") {
    val setting = new CasSetting
    setting.enableCaptcha = false
    setting.enableSmsLogin = false
    setting.enableQrcodeLogin = true

    val result = service(setting, mfaEnabled = false, Set.empty).get(isEn = false)

    result.remoteEnabled should be(false)
    result.captchaEnabled should be(false)
    result.mfaEnabled should be(false)
    result.mfaMethods should be(empty)
  }

  test("expose required mfa policy") {
    val result = service(new CasSetting, mfaEnabled = true, Set(MfaMethod.Totp), mfaRequired = true).get(isEn = false)

    result.mfaEnabled should be(true)
    result.mfaRequired should be(true)
  }

  test("remote login without login switch is remote only") {
    val setting = new CasSetting
    setting.remoteLoginUrl = Some("https://id.example.org/cas/login")
    setting.displayLoginSwitch = false

    service(setting, mfaEnabled = false, Set.empty).remoteOnly should be(true)
  }

  test("remote login with login switch is not remote only") {
    val setting = new CasSetting
    setting.remoteLoginUrl = Some("https://id.example.org/cas/login")
    setting.displayLoginSwitch = true

    service(setting, mfaEnabled = false, Set.empty).remoteOnly should be(false)
  }

  private def service(setting: CasSetting, mfaEnabled: Boolean, mfaMethods: Set[MfaMethod],
                      mfaRequired: Boolean = false): LoginSettingService = {
    val domain = new Domain
    domain.name = "urp"
    domain.title = "教学服务系统"
    domain.enTitle = "Teaching Service"

    val org = new Org
    org.name = "示例大学"
    org.shortName = "示例"

    val brandingService = new LoginBrandingService
    brandingService.domainService = new DomainService {
      override def getDomain: Domain = domain
      override def getOrg: Org = org
    }

    val result = new LoginSettingService
    result.brandingService = brandingService
    result.setting = setting
    result.mfaPolicyProvider = new MfaPolicyProvider with EmsMfaPolicy {
      override def enabled: Boolean = mfaEnabled
      override def methods: Set[MfaMethod] = mfaMethods
      override def issuer: String = domain.title
      override def required: Boolean = mfaRequired
    }
    result
  }
}
