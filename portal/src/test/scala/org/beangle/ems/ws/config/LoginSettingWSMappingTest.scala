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

import org.beangle.webmvc.config.{DefaultActionMappingBuilder, Profile}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class LoginSettingWSMappingTest extends AnyFunSuite, Matchers {

  private def mappings = {
    val builder = new DefaultActionMappingBuilder
    builder.viewScan = false
    val profile = new Profile("org.beangle.ems.*")
    profile.matches(classOf[LoginSettingWS].getName)
    builder.build(new LoginSettingWS, classOf[LoginSettingWS], profile).mappings
  }

  test("settings are public and cacheable") {
    val index = mappings("index")
    index.url should endWith("/login/settings")
    index.cacheable should be(true)
  }

  test("captcha resource is generated without response caching") {
    val captcha = mappings("captcha")
    captcha.url should endWith("/login/settings/captcha")
    captcha.cacheable should be(false)
  }
}
