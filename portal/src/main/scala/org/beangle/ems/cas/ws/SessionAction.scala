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

import org.beangle.ems.app.cas.SessionRequestSignature
import org.beangle.security.web.WebSecurityManager
import org.beangle.security.session.http.HttpSessionRepo
import org.beangle.webmvc.annotation.{mapping, response}
import org.beangle.webmvc.context.ActionContext
import org.beangle.webmvc.support.ActionSupport
import org.beangle.webmvc.view.{Status, View}

import java.time.Instant

class SessionAction(secuirtyManager: WebSecurityManager) extends ActionSupport {

  @response
  @mapping("{id}")
  def index(id: String): Any = {
    requestTime match {
      case Some(time) if verify(HttpSessionRepo.GetOperation, id, time) =>
        secuirtyManager.registry.get(id, false) match {
          case Some(s) => s
          case None => notfound(id)
        }
      case _ => Status.Forbidden
    }
  }

  @response
  @mapping("{id}/access")
  def access(id: String): View = {
    requestTime match {
      case Some(time) if verify(HttpSessionRepo.AccessOperation, id, time) =>
        val registry = secuirtyManager.registry
        registry.get(id, false) match {
          case Some(s) =>
            registry.access(s.id, Instant.ofEpochSecond(time))
            ActionContext.current.response.getWriter.print("ok")
            Status.Ok
          case None => notfound(id)
        }
      case _ => Status.Forbidden
    }
  }

  private def requestTime: Option[Long] = {
    val now = Instant.now.getEpochSecond
    get("time").flatMap(_.toLongOption).filter(SessionRequestSignature.acceptableTime(_, now))
  }

  private def verify(operation: String, id: String, time: Long): Boolean = {
    get("digest") match {
      case Some(digest) => SessionRequestSignature.verify(operation, id, time, digest)
      case None => false
    }
  }

  private def notfound(id: String): View = {
    ActionContext.current.response.getWriter.print(s"session id $id is not found.")
    Status.NotFound
  }

}
