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

package org.beangle.ems.cas.action

import jakarta.servlet.http.HttpServletRequest
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.cas.ticket.TicketRegistry
import org.beangle.security.Securities
import org.beangle.security.web.{CookieKeys, WebSecurityManager}
import org.beangle.web.servlet.util.CookieUtils
import org.beangle.webmvc.annotation.mapping
import org.beangle.webmvc.support.{ActionSupport, ServletSupport}
import org.beangle.webmvc.view.View

import java.net.URLEncoder
import scala.compiletime.uninitialized

/**
 * @author chaostone
 */
class LogoutAction(secuirtyManager: WebSecurityManager, ticketRegistry: TicketRegistry)
  extends ActionSupport with ServletSupport {

  var casSetting: CasSetting = uninitialized

  @mapping(value = "")
  def index(): View = {
    //remove remote cas redirect hint(if possiable).
    CookieUtils.deleteCookieByName(request, response, "CAS_service")
    CookieUtils.deleteCookieByName(request, response, CookieKeys.ProfileIdKey)
    CookieUtils.deleteCookieByName(request, response, CookieKeys.RunAsKey)
    CookieUtils.deleteCookieByName(request, response, "beangle.ems.context")
    Securities.session match {
      case Some(session) =>
        val isRemote = session.principal.isRemote
        ticketRegistry.evictServices(session) match {
          case Some(services) =>
            put("services", services.services)
            forward("service")
          case None =>
            secuirtyManager.logout(request, response, session)
            get("service") match {
              case Some(service) =>
                if isRemote then redirect(to(casSetting.remoteLogoutUrl.get + "?service=" + URLEncoder.encode(service, "UTF-8")), null)
                else redirect(to(service), null)
              case None => toLogin(request, isRemote)
            }
        }
      case None =>
        get("service") match {
          case Some(service) => redirect(to(service), null)
          case None => toLogin(request, false)
        }
    }
  }

  private def toLogin(request: HttpServletRequest, isRemote: Boolean): View = {
    if (isRemote && casSetting.remoteLogoutUrl.isDefined) {
      redirect(to(casSetting.remoteLogoutUrl.get), null)
    } else {
      redirect(to(classOf[LoginAction], "index"), null)
    }
  }

}
