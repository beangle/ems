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

import jakarta.servlet.http.HttpServletResponse
import org.beangle.commons.bean.Initializing
import org.beangle.commons.lang.Strings
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.cas.service.{CasService, UsernameValidator}
import org.beangle.ids.cas.ticket.TicketRegistry
import org.beangle.ids.cas.web.helper.{CaptchaHelper, CsrfDefender}
import org.beangle.ems.app.Ems
import org.beangle.ems.cas.helper.LoginHelper
import org.beangle.ids.service.{LoginRetryService, UserMobileProvider}
import org.beangle.notify.sms.{Mobile, SmsCodeService}
import org.beangle.security.Securities
import org.beangle.security.authc.PreauthToken
import org.beangle.security.context.SecurityContext
import org.beangle.security.session.Session
import org.beangle.security.web.WebSecurityManager
import org.beangle.security.web.access.SecurityContextBuilder
import org.beangle.security.web.authc.WebClient
import org.beangle.webmvc.annotation.{mapping, param}
import org.beangle.webmvc.support.{ActionSupport, ServletSupport}
import org.beangle.webmvc.view.View
import scala.compiletime.uninitialized

class SmsLoginAction(securityManager: WebSecurityManager, ticketRegistry: TicketRegistry)
  extends ActionSupport, ServletSupport, Initializing {

  private var csrfDefender: CsrfDefender = uninitialized

  var casService: CasService = uninitialized

  var userMobileProvider: UserMobileProvider = uninitialized

  var captchaHelper: CaptchaHelper = uninitialized

  var smsCodeService: SmsCodeService = uninitialized

  var securityContextBuilder: SecurityContextBuilder = uninitialized

  var setting: CasSetting = uninitialized

  var loginRetryService: LoginRetryService = uninitialized

  override def init(): Unit = {
    csrfDefender = new CsrfDefender(setting.key, setting.origin)
  }

  @mapping(value = "")
  def login(@param(value = "service", required = false) service: String): View = {
    Securities.session match {
      case Some(session) => forwardService(service, session)
      case None =>
        val userName = get("username", "--").trim()
        val smsCode = get("smsCode", "--").trim()
        if (userName == "--" || smsCode == "--") {
          toLogin(null)
        } else {
          if (csrfDefender.valid(request, response)) {
            if (setting.enableCaptcha && !captchaHelper.verify(request, response)) {
              toLogin("错误的图片验证码")
            } else {
              if (UsernameValidator.illegal(userName)) {
                toLogin("非法用户名")
              } else if (loginRetryService.isOverMaxTries(userName)) {
                toLogin("错误次数过多，请15分钟后再次尝试。")
              } else {
                userMobileProvider.get(userName) match
                  case None => toLogin("该用户未绑定手机。")
                  case Some(mi) =>
                    if (smsCodeService.verify(mi.mobile, smsCode, true)) {
                      val token = PreauthToken(userName, null)
                      val session = securityManager.login(request, response, token)
                      SecurityContext.set(securityContextBuilder.build(request, Some(session)))
                      forwardService(service, session)
                    } else {
                      val fc = loginRetryService.incFailCount(userName, WebClient.get(request))
                      val msg = if (fc < loginRetryService.maxAuthTries) {
                        s"手机验证码错误,剩余${loginRetryService.maxAuthTries - fc}次机会"
                      } else {
                        "错误次数过多，请15分钟后再次尝试。"
                      }
                      toLogin(msg)
                    }
              }
            }
          } else {
            null
          }
        }
    }
  }

  def send(): View = {
    val userName = get("username", "")
    val result = userMobileProvider.get(userName) match
      case None => "发送失败，该用户未绑定手机。"
      case Some(mi) =>
        if smsCodeService.validate(mi.mobile) then
          smsCodeService.send(Mobile(mi.mobile, mi.userName))._2
        else
          s"手机号码${mi.mobile}不正确"
    response.setCharacterEncoding("utf-8")
    response.getWriter.print(result)
    null
  }

  private def forwardService(service: String, session: Session): View = {
    new LoginHelper(securityManager, ticketRegistry, casService).forwardService(request, response, this, service, session)
  }

  def success(): View = {
    forward()
  }

  private def redirectService(response: HttpServletResponse, service: String): View = {
    response.sendRedirect(service)
    null
  }

  private def toLogin(msg: String): View = {
    if (Strings.isNotBlank(msg)) put("error", msg)
    if (setting.enableCaptcha) {
      val urls = captchaHelper.generateCaptchaUrl(request, response)
      put("captcha_url", urls._1)
      put("captcha_check_url", urls._2)
    }
    put("setting", setting)
    put("current_timestamp", System.currentTimeMillis)
    csrfDefender.addToken(request, response)
    forward(s"index_${Ems.profile.replace('.', '_')},index")
  }
}
