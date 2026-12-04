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

import org.beangle.ids.cas.CasSetting
import org.beangle.ids.mfa.MfaPolicyProvider
import org.beangle.ems.core.security.service.EmsMfaPolicy
import scala.compiletime.uninitialized

/** 登录入口需要的展示信息和可用能力。 */
final case class LoginSetting(
    branding: LoginBranding,
    remoteEnabled: Boolean,
    displayLoginSwitch: Boolean,
    smsEnabled: Boolean,
    qrcodeEnabled: Boolean,
    captchaEnabled: Boolean,
    mfaEnabled: Boolean,
    mfaMethods: Seq[String],
    mfaRequired: Boolean)

class LoginSettingService {
  var brandingService: LoginBrandingService = uninitialized
  var setting: CasSetting = uninitialized
  var mfaPolicyProvider: MfaPolicyProvider = uninitialized

  def remoteOnly: Boolean = setting.remoteLoginUrl.isDefined && !setting.displayLoginSwitch

  def get(isEn: Boolean): LoginSetting = {
    LoginSetting(
      brandingService.get(isEn),
      setting.remoteLoginUrl.isDefined,
      setting.displayLoginSwitch,
      setting.enableSmsLogin,
      setting.enableQrcodeLogin,
      setting.enableCaptcha,
      mfaPolicyProvider.enabled,
      mfaPolicyProvider.methods.toSeq.map(_.text).sorted,
      mfaPolicyProvider match {
        case policy: EmsMfaPolicy => policy.required
        case _ => false
      }
    )
  }
}
