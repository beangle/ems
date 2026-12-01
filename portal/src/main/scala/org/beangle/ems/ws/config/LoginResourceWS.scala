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
import org.beangle.ems.cas.helper.LoginBrandingService
import org.beangle.webmvc.annotation.{action, response}
import org.beangle.webmvc.support.ActionSupport
import scala.compiletime.uninitialized

/** 登录页公开资源：系统名称、系统 logo、组织名称和 logo。 */
@action("/login/resources")
class LoginResourceWS extends ActionSupport {

  var loginBrandingService: LoginBrandingService = uninitialized

  @response(cacheable = true)
  def index(): Properties = {
    val isEn = get("request_locale", "zh_CN").startsWith("en")
    val branding = loginBrandingService.get(isEn)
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
    result
  }
}
