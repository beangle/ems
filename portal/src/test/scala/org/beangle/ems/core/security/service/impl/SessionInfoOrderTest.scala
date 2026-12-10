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

package org.beangle.ems.core.security.service.impl

import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class SessionInfoOrderTest extends AnyFunSuite, Matchers {

  test("allow only session info table columns") {
    SessionInfoOrder(None) shouldBe SessionInfoOrder.Default
    SessionInfoOrder(Some("")) shouldBe SessionInfoOrder.Default
    SessionInfoOrder(Some("login_at desc")) shouldBe "login_at desc"
    SessionInfoOrder(Some("last_access_at ASC")) shouldBe "last_access_at asc"
    SessionInfoOrder(Some(" principal ")) shouldBe "principal"
    SessionInfoOrder(Some("s.principal")) shouldBe "principal"
    SessionInfoOrder(Some("S.login_at DESC")) shouldBe "login_at desc"
  }

  test("reject SQL expressions and multiple sort terms") {
    val invalid = Seq(
      "cast((select 1/0) as integer)",
      "cast(function('pg_read_file','/etc/passwd') as integer)",
      "login_at; drop table ems.se_session_infoes",
      "(select 1)",
      "login_at/**/desc",
      "login_at desc nulls last",
      "x.login_at",
      "login_at desc, principal")
    invalid.foreach(order => SessionInfoOrder(Some(order)) shouldBe SessionInfoOrder.Default)
  }
}
