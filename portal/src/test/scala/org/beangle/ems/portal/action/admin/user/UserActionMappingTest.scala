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

package org.beangle.ems.portal.action.admin.user

import org.beangle.webmvc.config.{DefaultActionMappingBuilder, Profile}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class UserActionMappingTest extends AnyFunSuite, Matchers {

  private def mappings = {
    val builder = new DefaultActionMappingBuilder
    builder.viewScan = false
    val profile = new Profile("org.beangle.ems.portal.action")
    profile.matches(classOf[UserAction].getName)
    builder.build(new UserAction, classOf[UserAction], profile).mappings
  }

  test("mfa reset uses a dedicated POST route") {
    val reset = mappings("resetMfa")
    reset.url should endWith("/admin/user/user/reset-mfa")
    reset.httpMethods should be(Set("POST"))
  }
}
