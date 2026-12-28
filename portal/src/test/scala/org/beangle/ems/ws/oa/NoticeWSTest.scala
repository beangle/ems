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
import org.beangle.ems.core.config.model.{Domain, Org}
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.oa.model.{Notice, NoticeAttachment}
import org.beangle.ems.core.user.model.User
import org.beangle.ems.ws.WsTestSupport
import org.beangle.security.authc.DefaultAccount
import org.beangle.security.context.SecurityContext
import org.beangle.security.session.{DefaultSession, Session}
import org.beangle.webmvc.dispatch.ActionUriRender
import org.beangle.webmvc.view.StatusView
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.time.Instant

class NoticeWSTest extends AnyFunSuite, Matchers {

  test("reject anonymous requests") {
    val action = new NoticeWS(entityDao(null))
    action.domainService = domainService
    action.uriRender = uriRender

    val listResult = WsTestSupport.withContext(Map.empty, "/api/platform/oa/notices/all/1") {
      action.list("all", "1")
    }
    assertUnauthorized(listResult)

    val infoResult = WsTestSupport.withContext(Map.empty, "/api/platform/oa/notices/1") {
      action.info("1")
    }
    assertUnauthorized(infoResult)
  }

  test("ignore request fields that try to include auditor and user openid") {
    val auditor = new User
    auditor.id = 7
    auditor.code = "auditor"
    auditor.name = "Auditor"
    auditor.openid = Some("openid-secret")

    val notice = new Notice
    notice.id = 1
    notice.title = "test"
    notice.issuer = "platform"
    notice.createdAt = Instant.now
    notice.popup = false
    notice.sticky = false
    notice.auditor = Some(auditor)

    val attachment = new NoticeAttachment
    attachment.id = 3
    attachment.name = "notice.pdf"
    attachment.filePath = "/secret/notice.pdf"
    attachment.embedded = false
    attachment.notice = notice
    notice.attachments += attachment

    val action = new NoticeWS(entityDao(notice))
    action.domainService = domainService
    action.uriRender = uriRender

    val params: Map[String, Any] = Map(
      "fields[notices]" -> "auditor,docs",
      "fields[notice-attachments]" -> "filePath,notice",
      "fields[users]" -> "openid,code,name,mobile,email"
    )
    val securityContext = new SecurityContext(Some(session), null, None, None)
    val json = WsTestSupport.withContext(params, "/api/platform/oa/notices/all/1", Some(securityContext)) {
      action.list("all", "1").asInstanceOf[JsonObject]
    }

    val data = json.get("data").get.asInstanceOf[JsonArray]
    val resource = data.head.asInstanceOf[JsonAPI.Resource]
    resource.attributes.get("title") shouldBe Some("test")
    Option(resource.relationships).exists(_.contains("auditor")) shouldBe false

    val included = json.get("included").map(_.asInstanceOf[JsonArray].toSeq).getOrElse(Seq.empty)
    included.collect { case r: JsonAPI.Resource if r.`type` == "users" => r } shouldBe empty

    val attachments = included.collect { case r: JsonAPI.Resource if r.`type` == "notice-attachments" => r }
    attachments should have size 1
    attachments.head.attributes.get("name") shouldBe Some("notice.pdf")
    attachments.head.attributes.get("filePath") shouldBe None
    Option(attachments.head.relationships).exists(_.contains("notice")) shouldBe false

    included.collect { case r: JsonAPI.Resource if r.attributes != null => r.attributes }
      .foreach { attrs =>
        attrs.get("openid") shouldBe None
        attrs.get("filePath") shouldBe None
      }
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

  private def uriRender: ActionUriRender = new ActionUriRender {
    override def render(uri: String): String = "/api/platform/oa/notices"
  }

  private def entityDao(notice: Notice): EntityDao = {
    Proxy.newProxyInstance(
      classOf[EntityDao].getClassLoader,
      Array(classOf[EntityDao]),
      new InvocationHandler {
        override def invoke(proxy: Any, method: Method, args: Array[Any]): Any = {
          if (method.getName == "search" && args != null && args.length == 1) Seq(notice)
          else null
        }
      }).asInstanceOf[EntityDao]
  }
}
