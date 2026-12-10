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

package org.beangle.ems.cas.ws

import jakarta.servlet.http.{HttpServletRequest, HttpServletResponse}
import org.beangle.commons.lang.ScopedContext
import org.beangle.ems.app.cas.SessionRequestSignature
import org.beangle.security.authc.{Account, DefaultAccount}
import org.beangle.security.session.http.HttpSessionRepo
import org.beangle.security.session.{DefaultSession, Session, SessionProfile, SessionRegistry}
import org.beangle.security.web.WebSecurityManager
import org.beangle.webmvc.context.ActionContext
import org.beangle.webmvc.view.{Status, View}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.io.{PrintWriter, StringWriter}
import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.time.Instant
import scala.collection.mutable

class SessionActionTest extends AnyFunSuite, Matchers {

  test("reject unsigned session requests before touching the registry") {
    val fixture = new Fixture
    fixture.call(Map.empty)(fixture.action.index("abc")) shouldBe Status.Forbidden
    fixture.registry.gets shouldBe 0
  }

  test("reject a signature bound to another session id") {
    val fixture = new Fixture
    val time = Instant.now.getEpochSecond
    val digest = SessionRequestSignature.sign(HttpSessionRepo.AccessOperation, "other", time)
    val view = fixture.call(Map("time" -> time.toString, "digest" -> digest))(fixture.action.access("abc"))
    view shouldBe Status.Forbidden
    fixture.registry.gets shouldBe 0
  }

  test("accept a signed access heartbeat") {
    val fixture = new Fixture
    val time = Instant.now.getEpochSecond
    val digest = SessionRequestSignature.sign(HttpSessionRepo.AccessOperation, "abc", time)
    val view = fixture.call(Map("time" -> time.toString, "digest" -> digest))(fixture.action.access("abc"))
    view shouldBe Status.Ok
    fixture.registry.accesses shouldBe Seq(Instant.ofEpochSecond(time))
  }

  test("reject future and malformed timestamps without changing the session") {
    val fixture = new Fixture
    val future = Instant.now.getEpochSecond + SessionRequestSignature.MaxFutureSeconds + 10
    val futureDigest = SessionRequestSignature.sign(HttpSessionRepo.AccessOperation, "abc", future)
    val futureView = fixture.call(Map("time" -> future.toString, "digest" -> futureDigest)) {
      fixture.action.access("abc")
    }
    futureView shouldBe Status.Forbidden

    val malformedView = fixture.call(Map("time" -> "not-a-number", "digest" -> "ignored")) {
      fixture.action.access("abc")
    }
    malformedView shouldBe Status.Forbidden
    fixture.registry.gets shouldBe 0
    fixture.registry.accesses shouldBe Seq.empty
  }

  private class Fixture {
    val registry = new FakeRegistry
    val manager = new WebSecurityManager
    manager.registry = registry
    val action = new SessionAction(manager)

    def call(params: Map[String, Any])(body: => Any): Any = {
      val request = new FakeRequest
      val response = new FakeResponse
      val context = new ActionContext(request.proxy, response.proxy, null, params, false, Nil)
      ScopedContext.runWith(ActionContext.key -> context)(body)
    }
  }

  private class FakeRegistry extends SessionRegistry {
    var gets = 0
    val accesses = mutable.Buffer.empty[Instant]
    private val session = new DefaultSession(
      "abc",
      new DefaultAccount("alice", "Alice"),
      Instant.now.minusSeconds(10),
      new Session.Agent("test", "127.0.0.1", "test"),
      1800)

    override def get(sessionId: String, refresh: Boolean): Option[Session] = {
      gets += 1
      if (sessionId == session.id) Some(session) else None
    }

    override def access(sessionId: String, accessAt: Instant): Option[Session] = {
      accesses += accessAt
      get(sessionId)
    }

    override def register(sessionId: String, info: Account, client: Session.Agent, profile: SessionProfile): Session = {
      session
    }

    override def remove(sessionId: String, reason: String): Option[Session] = Some(session)

    override def findExpired(): collection.Seq[String] = Nil
  }

  private class FakeRequest {
    val proxy: HttpServletRequest = Proxy.newProxyInstance(
      getClass.getClassLoader,
      Array(classOf[HttpServletRequest]),
      new InvocationHandler {
        override def invoke(p: Any, method: Method, args: Array[Any]): Any = defaultValue(method.getReturnType)
      }).asInstanceOf[HttpServletRequest]
  }

  private class FakeResponse {
    private val body = new StringWriter

    val proxy: HttpServletResponse = Proxy.newProxyInstance(
      getClass.getClassLoader,
      Array(classOf[HttpServletResponse]),
      new InvocationHandler {
        override def invoke(p: Any, method: Method, args: Array[Any]): Any = method.getName match {
          case "getWriter" => new PrintWriter(body)
          case _ => defaultValue(method.getReturnType)
        }
      }).asInstanceOf[HttpServletResponse]
  }

  private def defaultValue(clazz: Class[?]): AnyRef = {
    if (clazz == classOf[Boolean]) Boolean.box(false)
    else if (clazz == classOf[Int]) Int.box(0)
    else if (clazz == classOf[Long]) Long.box(0L)
    else if (clazz == classOf[Short]) Short.box(0)
    else if (clazz == classOf[Byte]) Byte.box(0)
    else if (clazz == classOf[Char]) Char.box(0)
    else if (clazz == classOf[Float]) Float.box(0)
    else if (clazz == classOf[Double]) Double.box(0)
    else null
  }
}
