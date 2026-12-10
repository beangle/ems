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

package org.beangle.ems.app.cas

import org.beangle.security.session.http.HttpSessionRepo
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class SessionRequestSignatureTest extends AnyFunSuite, Matchers {

  test("sign session requests with hmac-sha256") {
    val digest = SessionRequestSignature.sign(HttpSessionRepo.GetOperation, "abc", 123, "secret")
    digest shouldBe "96af725791db4709cbefe2f794143ad1c226c0f8d65bddf62547e6370a260de3"
  }

  test("verify binds operation, id and time") {
    val digest = SessionRequestSignature.sign(HttpSessionRepo.AccessOperation, "abc", 123, "secret")
    assert(SessionRequestSignature.verify(HttpSessionRepo.AccessOperation, "abc", 123, digest, "secret"))
    assert(!SessionRequestSignature.verify(HttpSessionRepo.GetOperation, "abc", 123, digest, "secret"))
    assert(!SessionRequestSignature.verify(HttpSessionRepo.AccessOperation, "def", 123, digest, "secret"))
    assert(!SessionRequestSignature.verify(HttpSessionRepo.AccessOperation, "abc", 124, digest, "secret"))
  }

  test("reject non-positive and excessively future timestamps") {
    val now = 1000L
    assert(SessionRequestSignature.acceptableTime(now, now))
    assert(SessionRequestSignature.acceptableTime(now + SessionRequestSignature.MaxFutureSeconds, now))
    assert(!SessionRequestSignature.acceptableTime(now + SessionRequestSignature.MaxFutureSeconds + 1, now))
    assert(!SessionRequestSignature.acceptableTime(0, now))
    assert(!SessionRequestSignature.acceptableTime(-1, now))
  }
}
