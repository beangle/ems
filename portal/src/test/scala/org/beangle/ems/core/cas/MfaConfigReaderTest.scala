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

package org.beangle.ems.core.cas

import org.beangle.commons.xml.Document
import org.beangle.ems.core.security.service.MfaPolicyConfig
import org.beangle.ids.mfa.MfaMethod
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class MfaConfigReaderTest extends AnyFunSuite, Matchers {

  test("read mfa configuration from login element") {
    val doc = Document.parse(
      """<config><login enableSmsLogin="false"><mfa enabled="true" methods="totp,sms"/></login></config>""")
    val mfa = (doc \\ "config" \\ "login" \ "mfa").head
    MfaConfigReader.parseMfa(mfa) should be(
      Right(MfaPolicyConfig(true, false, Set(MfaMethod.Totp, MfaMethod.Sms)))
    )
  }

  test("mfa element enables second factor by default") {
    val doc = Document.parse("""<config><login><mfa/></login></config>""")
    val mfa = (doc \\ "config" \\ "login" \ "mfa").head
    MfaConfigReader.parseMfa(mfa) should be(Right(MfaPolicyConfig(true, false, Set(MfaMethod.Totp))))
  }

  test("explicit enabled false overrides the mfa element default") {
    val doc = Document.parse("""<config><login><mfa enabled="false" methods="sms"/></login></config>""")
    val mfa = (doc \\ "config" \\ "login" \ "mfa").head
    MfaConfigReader.parseMfa(mfa) should be(Right(MfaPolicyConfig(false, false, Set(MfaMethod.Sms))))
  }

  test("read required policy from mfa element") {
    val doc = Document.parse("""<config><login><mfa required="true" methods="totp"/></login></config>""")
    val mfa = (doc \\ "config" \\ "login" \ "mfa").head
    MfaConfigReader.parseMfa(mfa) should be(Right(MfaPolicyConfig(true, true, Set(MfaMethod.Totp))))
  }
}
