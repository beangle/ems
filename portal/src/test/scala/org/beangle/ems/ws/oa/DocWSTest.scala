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

package org.beangle.ems.ws.oa

import org.beangle.commons.json.{JsonArray, JsonObject}
import org.beangle.data.dao.EntityDao
import org.beangle.data.json.JsonAPI
import org.beangle.ems.core.config.model.{App, Domain, Org}
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.oa.model.Doc
import org.beangle.ems.core.user.model.User
import org.beangle.ems.ws.WsTestSupport
import org.beangle.security.authc.DefaultAccount
import org.beangle.security.context.SecurityContext
import org.beangle.security.session.{DefaultSession, Session}
import org.beangle.webmvc.view.StatusView
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.time.Instant

class DocWSTest extends AnyFunSuite, Matchers {

  test("reject anonymous requests") {
    val action = new DocWS(entityDao(null))
    action.domainService = domainService

    val listResult = WsTestSupport.withContext(Map.empty, "/api/platform/oa/docs/all/1") {
      action.list("all", "1")
    }
    assertUnauthorized(listResult)

    val infoResult = WsTestSupport.withContext(Map.empty, "/api/platform/oa/docs/1") {
      action.info("1")
    }
    assertUnauthorized(infoResult)
  }

  test("ignore request fields that try to include uploadBy and user openid") {
    val uploader = new User
    uploader.id = 9
    uploader.code = "uploader"
    uploader.name = "Uploader"
    uploader.openid = Some("openid-secret")
    uploader.password = "password-secret"

    val app = new App
    app.id = 3
    app.name = "test-app"
    app.title = "Test App"

    val doc = new Doc
    doc.id = 1
    doc.name = "guide.pdf"
    doc.filePath = "/secret/guide.pdf"
    doc.app = app
    doc.uploadBy = uploader
    doc.updatedAt = Instant.now

    val action = new DocWS(entityDao(doc))
    action.domainService = domainService

    val params: Map[String, Any] = Map(
      "fields[docs]" -> "uploadBy,app,categories,filePath,archived",
      "fields[users]" -> "openid,password,mobile,email"
    )
    val securityContext = new SecurityContext(Some(session), null, None, None)
    val json = WsTestSupport.withContext(params, "/api/platform/oa/docs/all/1", Some(securityContext)) {
      action.list("all", "1").asInstanceOf[JsonObject]
    }

    val data = json.get("data").get.asInstanceOf[JsonArray]
    val resource = data.head.asInstanceOf[JsonAPI.Resource]
    resource.attributes.get("name") shouldBe Some("guide.pdf")
    Option(resource.relationships).exists(_.contains("uploadBy")) shouldBe false
    Option(resource.relationships).exists(_.contains("app")) shouldBe false
    Option(resource.relationships).exists(_.contains("categories")) shouldBe false
    resource.attributes.get("openid") shouldBe None
    json.get("included") shouldBe None
  }

  private def session: Session = {
    new DefaultSession("sid", new DefaultAccount("alice", "Alice"), Instant.now,
      new Session.Agent("test", "127.0.0.1", "test"), 1800)
  }

  private def assertUnauthorized(result: Any): Unit = {
    result match {
      case view: StatusView =>
        view.status shouldBe 401
        val body = view.body.asInstanceOf[JsonObject]
        body.getInt("code") shouldBe 401
        body.getString("msg") shouldBe "Unauthorized"
      case other => fail(s"expected StatusView, got $other")
    }
  }

  private def domainService: DomainService = new DomainService {
    override def getDomain: Domain = new Domain
    override def getOrg: Org = null
  }

  private def entityDao(doc: Doc): EntityDao = {
    Proxy.newProxyInstance(
      classOf[EntityDao].getClassLoader,
      Array(classOf[EntityDao]),
      new InvocationHandler {
        override def invoke(proxy: Any, method: Method, args: Array[Any]): Any = {
          if (method.getName == "search" && args != null && args.length == 1) Seq(doc)
          else null
        }
      }).asInstanceOf[EntityDao]
  }
}
