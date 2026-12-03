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

package org.beangle.ems.ws.config

import org.beangle.commons.collection.Properties
import org.beangle.ems.cas.helper.LoginSettingService
import org.beangle.ids.cas.web.helper.CaptchaHelper
import org.beangle.webmvc.annotation.{action, mapping, response}
import org.beangle.webmvc.support.{ActionSupport, ServletSupport}
import scala.compiletime.uninitialized

/** 登录页公开设置：品牌信息和登录入口可用能力。 */
@action("/login/settings")
class LoginSettingWS extends ActionSupport, ServletSupport {

  var loginSettingService: LoginSettingService = uninitialized

  var captchaHelper: CaptchaHelper = uninitialized

  @mapping("")
  @response(cacheable = true)
  def index(): Properties = {
    val isEn = get("request_locale", "zh_CN").startsWith("en")
    val setting = loginSettingService.get(isEn)
    val branding = setting.branding
    val org = new Properties
    org.put("name", branding.orgName)
    org.put("shortName", branding.orgShortName)
    org.put("logoUrl", branding.orgLogoUrl)
    org.put("wwwUrl", branding.orgWwwUrl)

    val result = new Properties
    result.put("systemName", branding.systemName)
    result.put("systemCode", branding.systemCode)
    result.put("systemLogoUrl", branding.systemLogoUrl)
    result.put("org", org)

    val remote = new Properties
    remote.put("enabled", setting.remoteEnabled)
    remote.put("showSwitch", setting.displayLoginSwitch)

    val sms = new Properties
    sms.put("enabled", setting.smsEnabled)

    val qrcode = new Properties
    qrcode.put("enabled", setting.qrcodeEnabled)

    val captcha = new Properties
    captcha.put("enabled", setting.captchaEnabled)

    val mfa = new Properties
    mfa.put("enabled", setting.mfaEnabled)
    mfa.put("methods", setting.mfaMethods.toArray)
    mfa.put("required", setting.mfaRequired)

    val login = new Properties
    login.put("remote", remote)
    login.put("sms", sms)
    login.put("qrcode", qrcode)
    login.put("captcha", captcha)
    login.put("mfa", mfa)
    result.put("login", login)
    result
  }

  /** 生成当前会话绑定的验证码资源，供独立前端按需加载。 */
  @mapping("captcha")
  @response
  def captcha(): Properties = {
    val isEn = get("request_locale", "zh_CN").startsWith("en")
    val result = new Properties
    val enabled = loginSettingService.get(isEn).captchaEnabled
    result.put("enabled", enabled)
    if enabled then {
      val urls = captchaHelper.generateCaptchaUrl(request, response)
      result.put("imageUrl", urls._1)
      result.put("checkUrl", urls._2)
    }
    result
  }
}
