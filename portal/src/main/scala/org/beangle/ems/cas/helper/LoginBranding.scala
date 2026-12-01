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

import org.beangle.commons.lang.Strings
import org.beangle.ems.core.config.service.DomainService
import scala.compiletime.uninitialized

case class LoginBranding(
    systemName: String,
    systemCode: String,
    systemLogoUrl: String,
    orgName: String,
    orgShortName: String,
    orgLogoUrl: String,
    orgWwwUrl: String
)

object LoginBranding {
  val Default: LoginBranding = LoginBranding("认证入口", "", "", "", "", "", "")
}

/** 登录页展示所需的组织和系统名称，数据与 domain.json 同源。 */
class LoginBrandingService {
  var domainService: DomainService = uninitialized

  def get(isEn: Boolean): LoginBranding = {
    val domain = domainService.getDomain
    val org = domainService.getOrg
    val systemName = firstNonBlank(
      domain.getTitle(isEn),
      domain.getTitle(!isEn),
      domain.name,
      LoginBranding.Default.systemName
    )
    val orgName = firstNonBlank(org.name, org.shortName)
    val orgShortName = firstNonBlank(org.shortName, org.name)
    LoginBranding(
      systemName,
      firstNonBlank(domain.name),
      firstNonBlank(domain.logoUrl),
      orgName,
      orgShortName,
      firstNonBlank(org.logoUrl),
      firstNonBlank(org.wwwUrl)
    )
  }

  private def firstNonBlank(values: String*): String = {
    values.find(Strings.isNotBlank).map(_.trim).getOrElse("")
  }
}
