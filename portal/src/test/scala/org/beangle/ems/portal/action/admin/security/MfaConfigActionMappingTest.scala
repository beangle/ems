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

package org.beangle.ems.portal.action.admin.security

import org.beangle.webmvc.config.{DefaultActionMappingBuilder, Profile}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class MfaConfigActionMappingTest extends AnyFunSuite, Matchers {

  private def mappings = {
    val builder = new DefaultActionMappingBuilder
    builder.viewScan = false
    val profile = new Profile("org.beangle.ems.portal.action")
    profile.matches(classOf[MfaConfigAction].getName)
    builder.build(new MfaConfigAction, classOf[MfaConfigAction], profile).mappings
  }

  test("status keeps its dedicated GET route") {
    val status = mappings("status")
    status.url should endWith("/mfa-config/status")
    status.httpMethods should contain("GET")
  }

  test("user reset is no longer exposed by the policy action") {
    mappings.contains("reset") should be(false)
  }
}
