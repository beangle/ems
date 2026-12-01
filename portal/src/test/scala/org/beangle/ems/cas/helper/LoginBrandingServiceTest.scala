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
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class LoginBrandingServiceTest extends AnyFunSuite, Matchers {

  test("resolve system and organization branding from domain") {
    val domain = new Domain
    domain.name = "urp"
    domain.title = "教学服务系统"
    domain.enTitle = "Teaching Service"
    domain.logoUrl = "https://example.org/system.png"

    val org = new Org
    org.name = "示例大学"
    org.shortName = "示例"
    org.logoUrl = "https://example.org/org.png"
    org.wwwUrl = "https://example.org"

    val branding = service(domain, org).get(isEn = false)

    branding.systemName should be("教学服务系统")
    branding.systemCode should be("urp")
    branding.orgName should be("示例大学")
    branding.orgShortName should be("示例")
    branding.orgLogoUrl should be("https://example.org/org.png")
  }

  test("fall back to neutral branding when domain has no title") {
    val domain = new Domain
    domain.name = ""
    domain.title = ""
    domain.enTitle = ""
    domain.logoUrl = ""

    val org = new Org
    org.name = ""
    org.shortName = ""
    org.logoUrl = ""
    org.wwwUrl = ""

    val branding = service(domain, org).get(isEn = false)

    branding.systemName should be("认证入口")
    branding.orgName should be("")
    branding.orgLogoUrl should be("")
  }

  private def service(domain: Domain, org: Org): LoginBrandingService = {
    val result = new LoginBrandingService
    result.domainService = new DomainService {
      override def getDomain: Domain = domain
      override def getOrg: Org = org
    }
    result
  }
}
