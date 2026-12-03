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

package org.beangle.ems.core.security.service

import org.beangle.ids.mfa.MfaWebAuthnSetting
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class WebAuthnOriginTest extends AnyFunSuite, Matchers {

  test("https domain without port is a valid relying party") {
    WebAuthnOrigin.parse("https://EMS.Example.edu.cn/") should be(
      Right(MfaWebAuthnSetting("https://ems.example.edu.cn", "ems.example.edu.cn"))
    )
  }

  test("cas and portal must have the same origin as base") {
    WebAuthnOrigin.resolve(
      "https://ems.example.edu.cn",
      "https://ems.example.edu.cn/cas",
      "https://ems.example.edu.cn/portal") should be(
      Right(MfaWebAuthnSetting("https://ems.example.edu.cn", "ems.example.edu.cn"))
    )

    WebAuthnOrigin.resolve(
      "https://ems.example.edu.cn",
      "https://other.example.edu.cn/cas",
      "https://ems.example.edu.cn/portal") should be(Left("cas 与 base 不是同一来源"))

    WebAuthnOrigin.resolve(
      "https://ems.example.edu.cn",
      "https://ems.example.edu.cn/cas",
      "https://other.example.edu.cn/portal") should be(Left("portal 与 base 不是同一来源"))
  }

  test("invalid deployment origins are rejected") {
    WebAuthnOrigin.parse("http://ems.example.edu.cn").isLeft should be(true)
    WebAuthnOrigin.parse("https://ems.example.edu.cn:8443").isLeft should be(true)
    WebAuthnOrigin.parse("https://localhost").isLeft should be(true)
    WebAuthnOrigin.parse("https://127.0.0.1").isLeft should be(true)
    WebAuthnOrigin.parse("https://intranet").isLeft should be(true)
    WebAuthnOrigin.parse("https://user@ems.example.edu.cn").isLeft should be(true)
    WebAuthnOrigin.parse("https://ems.example.edu.cn?x=1").isLeft should be(true)
    WebAuthnOrigin.parse("https://ems.example.edu.cn/#x").isLeft should be(true)
    WebAuthnOrigin.parse("").isLeft should be(true)
    WebAuthnOrigin.parse(null).isLeft should be(true)
  }
}
