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
    val profile = new Profile("org.beangle.ems.*")
    profile.matches(classOf[MfaConfigAction].getName)
    builder.build(new MfaConfigAction, classOf[MfaConfigAction], profile).mappings
  }

  test("binding keeps its dedicated route") {
    val binding = mappings("binding")
    binding.url should endWith("/mfa-config/binding")
    binding.httpMethods should contain("GET")
  }

  test("reset uses a dedicated POST route") {
    val reset = mappings("reset")
    reset.url should endWith("/mfa-config/reset")
    reset.httpMethods should be(Set("POST"))
  }
}
