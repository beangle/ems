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

package org.beangle.ems.portal.action.user

import org.beangle.webmvc.config.{DefaultActionMappingBuilder, Profile}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class MfaActionMappingTest extends AnyFunSuite, Matchers {

  private def mappings = {
    val builder = new DefaultActionMappingBuilder
    builder.viewScan = false
    val profile = new Profile("org.beangle.ems.portal.action")
    profile.matches(classOf[MfaAction].getName)
    builder.build(new MfaAction, classOf[MfaAction], profile).mappings
  }

  test("account settings uses the user profile route") {
    val index = mappings("index")
    index.url should endWith("/user/profile")
    index.httpMethods should contain("GET")

    val bind = mappings("bind")
    bind.url should endWith("/user/profile/bind")
    bind.httpMethods should be(Set("GET"))

    val confirm = mappings("confirm")
    confirm.url should endWith("/user/profile/confirm")
    confirm.httpMethods should be(Set("POST"))

    val disable = mappings("disable")
    disable.url should endWith("/user/profile/disable")
    disable.httpMethods should be(Set("POST"))

    val enable = mappings("enable")
    enable.url should endWith("/user/profile/enable")
    enable.httpMethods should be(Set("POST"))

    val webauthnOptions = mappings("webauthnOptions")
    webauthnOptions.url should endWith("/user/profile/webauthn/options")
    webauthnOptions.httpMethods should be(Set("POST"))

    val confirmWebAuthn = mappings("confirmWebAuthn")
    confirmWebAuthn.url should endWith("/user/profile/webauthn/confirm")
    confirmWebAuthn.httpMethods should be(Set("POST"))
  }
}
