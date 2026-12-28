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

import org.beangle.commons.json.JsonObject
import org.beangle.data.dao.{EntityDao, OqlBuilder}
import org.beangle.data.json.JsonAPI
import org.beangle.data.json.JsonAPI.Context
import org.beangle.ems.app.EmsApp
import org.beangle.ems.core.config.service.{AppService, DomainService}
import org.beangle.ems.core.oa.model.Doc
import org.beangle.security.context.SecurityContext
import org.beangle.webmvc.annotation.{mapping, param, response}
import org.beangle.webmvc.support.{ActionSupport, ServletSupport}
import org.beangle.webmvc.view.{Stream, View}

import java.io.File
import scala.compiletime.uninitialized

/** 读取app或者所在domain的文档列表
 *
 * @param entityDao
 */
class DocWS(entityDao: EntityDao) extends ActionSupport, ServletSupport {

  var domainService: DomainService = uninitialized

  var appService: AppService = uninitialized

  @mapping(value = "{app}/{category}")
  @response
  def list(@param("app") app: String, @param("category") category: String): AnyRef = {
    if (!isLoggedIn) return ok(401, unauthorized())
    val query = buildQuery(category)
    app match {
      case "all" => query.where("doc.app.domain=:domain", domainService.getDomain)
      case _ =>
        appService.getApp(app) match {
          case Some(pp) => query.where("doc.app=:app", pp)
          case None => query.where("1=0")
        }
    }
    convert(entityDao.search(query))
  }

  private def buildQuery(category: String): OqlBuilder[Doc] = {
    val query = OqlBuilder.from(classOf[Doc], "doc")
    query.join("doc.categories", "uc")
    query.where("uc.id=:categoryId", category.toInt)
    query.where("doc.archived=false")
    query.orderBy("doc.updatedAt desc")
    for (pi <- getInt("pageIndex"); ps <- getInt("pageSize")) {
      query.limit(pi, ps)
    }
    query
  }

  @mapping(value = "{id}")
  def info(@param("id") id: String): View = {
    if (!isLoggedIn) return ok(401, unauthorized())
    val doc = entityDao.get(classOf[Doc], id.toLong)
    val p = EmsApp.getBlobRepository().uri(doc.filePath).toString
    if p.startsWith("http") then redirect(to(p), "")
    else Stream(new File(p), doc.name)
  }

  private def convert(docs: Iterable[Doc]): JsonObject = {
    given context: Context = new Context

    context.filters.include(classOf[Doc], "id", "name", "updatedAt", "url")
    val resources = docs.map { g => JsonAPI.create(g, "") }
    JsonAPI.newJson(resources)
  }

  private def isLoggedIn: Boolean = {
    try {
      SecurityContext.get.isValid
    } catch {
      case _: NoSuchElementException => false
    }
  }

  private def unauthorized(): JsonObject = JsonObject("code" -> 401, "msg" -> "Unauthorized")
}
