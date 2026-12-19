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

import jakarta.servlet.http.{HttpServletRequest, HttpServletResponse}
import org.beangle.commons.bean.Initializing
import org.beangle.commons.codec.binary.Aes
import org.beangle.commons.lang.Strings
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.cas.service.{CasService, UsernameValidator}
import org.beangle.ids.cas.ticket.TicketRegistry
import org.beangle.ids.cas.web.helper.{CaptchaHelper, CsrfDefender}
import org.beangle.ids.mfa.{MfaAuthenticationService, MfaLoginViewModel, MfaVerifiedToken, MfaVerifyResult}
import org.beangle.ids.mfa.MfaMethod
import org.beangle.ids.service.LoginRetryService
import org.beangle.ems.app.Ems
import org.beangle.ems.cas.helper.LoginHelper
import org.beangle.ems.core.security.service.{EmsMfaPolicy, MfaPreferenceStore}
import org.beangle.security.Securities
import org.beangle.security.authc.*
import org.beangle.security.context.SecurityContext
import org.beangle.security.session.Session
import org.beangle.security.web.access.SecurityContextBuilder
import org.beangle.security.web.authc.WebClient
import org.beangle.security.web.{EntryPoint, WebSecurityManager}
import org.beangle.web.servlet.url.UrlBuilder
import org.beangle.web.servlet.util.RequestUtils
import org.beangle.webmvc.annotation.{ignore, mapping, param}
import org.beangle.webmvc.support.{ActionSupport, ServletSupport}
import org.beangle.webmvc.view.{Status, View}
import scala.compiletime.uninitialized

/** CAS password login with an optional second-factor step.
 *
 *  When no [[MfaAuthenticationService]] is bound, the action keeps the original one-step
 *  password flow. When MFA is required by deployment policy or enabled by the account owner,
 *  password verification only authenticates the credential; the session is created after the
 *  second factor succeeds.
 */
class LoginAction(securityManager: WebSecurityManager, ticketRegistry: TicketRegistry)
  extends ActionSupport, ServletSupport, Initializing {

  var csrfDefender: CsrfDefender = uninitialized

  var setting: CasSetting = uninitialized

  var captchaHelper: CaptchaHelper = uninitialized

  var casService: CasService = uninitialized

  var entryPoint: EntryPoint = uninitialized

  var passwordPolicyProvider: PasswordPolicyProvider = uninitialized

  var credentialStore: DBCredentialStore = uninitialized

  var securityContextBuilder: SecurityContextBuilder = uninitialized

  var loginRetryService: LoginRetryService = uninitialized

  var mfaService: Option[MfaAuthenticationService] = None

  override def init(): Unit = {
    csrfDefender = new CsrfDefender(setting.key, setting.origin)
  }

  @mapping(value = "")
  def index(@param(value = "service", required = false) service: String): View = {
    //remote cas single sign out
    get("logoutRequest") match {
      case None =>
      case Some(d) =>
        return if Securities.session.isDefined then redirect(to(classOf[LogoutAction], "index"), null) else null
    }
    Securities.session match {
      case Some(session) =>
        forwardService(service, session)
      case None =>
        val u = get("username")
        val p = get("password")
        if (Strings.isBlank(u.orNull) || Strings.isBlank(p.orNull)) {
          toLoginForm(request, service)
        } else {
          val username = u.get.trim()
          val isService = getBoolean("isService", defaultValue = false)
          if (isService && mfaRequired(username)) {
            put("error", "该账户需要二次验证，请通过登录页面完成密码与动态验证码。")
            toLoginForm(request, service)
          } else if (isService || csrfDefender.valid(request, response)) {
            if (!isService && setting.enableCaptcha && !captchaHelper.verify(request, response)) {
              put("error", "错误的验证码")
              toLoginForm(request, service)
            } else if (UsernameValidator.illegal(username)) {
              put("error", "非法用户名")
              toLoginForm(request, service)
            } else if (loginRetryService.isOverMaxTries(username)) {
              put("error", "密码错误次数过多，请15分钟后再次尝试。")
              toLoginForm(request, service)
            } else {
              loginWithPassword(request, service, username, p.get, isService)
            }
          } else {
            null
          }
        }
    }
  }

  private def loginWithPassword(req: HttpServletRequest, service: String, username: String,
                                rawPassword: String, isService: Boolean): View = {
    var password = rawPassword
    if (password.startsWith("?")) {
      password = Aes.ECB.decodeHex(loginKey, password.substring(1))
    }
    val token = new UsernamePasswordToken(username, password)
    if (setting.passwordReadOnly) token.addDetail("credentialReadOnly", true)
    try {
      mfaService match {
        case Some(mfa) if mfaRequired(username) =>
          // Password is valid, but no session is created until the second factor succeeds.
          securityManager.authenticator.authenticate(token)
          mfa.suspend(username, Option(service), credentialEditMessage(username, password)) match {
            case Right(viewModel) =>
              redirect(to("/cas/login/mfa", Map("challenge" -> viewModel.challengeId)), null)
            case Left(error) =>
              put("error", error.message)
              toLoginForm(req, service)
          }
        case _ =>
          val session = securityManager.login(req, response, token)
          SecurityContext.set(securityContextBuilder.build(req, Some(session)))
          if (isService || setting.passwordReadOnly) {
            forwardService(service, session)
          } else {
            credentialEditMessage(username, password) match {
              case None => forwardService(service, session)
              case Some(msg) => redirectToEdit(service, msg)
            }
          }
      }
    } catch {
      case e: AuthenticationException => handleAuthError(e, username, req, service)
    }
  }

  @mapping("mfa")
  def mfa(): View = {
    mfaService match {
      case None =>
        put("error", "二次验证未配置")
        toLoginForm(request, null)
      case Some(mfaAuth) =>
        val challengeId = get("challenge").orNull
        if ("GET".equalsIgnoreCase(request.getMethod)) {
          // 刷新绑定/验证页只重新渲染同一个 challenge，不能因为缺少 code 而回到登录页。
          mfaAuth.viewModel(challengeId) match {
            case Right(viewModel) => renderMfa(viewModel)
            case Left(error) =>
              put("error", error.message)
              toLoginForm(request, null)
          }
        } else {
          if (!csrfDefender.valid(request, response)) return null
          val methodText = get("method").orNull
          val credential = if MfaMethod.of(methodText).contains(MfaMethod.Webauthn) then {
            get("credential").orNull
          } else get("code").orNull
          mfaAuth.verify(challengeId, methodText, credential, WebClient.get(request)) match {
            case MfaVerifyResult.Success(username, service, editMessage) =>
              val token = new MfaVerifiedToken(username)
              if (setting.passwordReadOnly) token.addDetail("credentialReadOnly", true)
              val session = securityManager.login(request, response, token)
              SecurityContext.set(securityContextBuilder.build(request, Some(session)))
              if (setting.passwordReadOnly) {
                forwardService(service.orNull, session)
              } else {
                editMessage match {
                  case None => forwardService(service.orNull, session)
                  case Some(msg) => redirectToEdit(service.orNull, msg)
                }
              }
            case MfaVerifyResult.Retry(_, viewModel) => renderMfa(viewModel)
            case MfaVerifyResult.Restart(service, error) =>
              put("error", error)
              toLoginForm(request, service.orNull)
          }
        }
    }
  }

  @mapping("mfa/sms")
  def sendMfaSms(): View = {
    mfaService match {
      case None =>
        put("error", "二次验证未配置")
        toLoginForm(request, null)
      case Some(mfaAuth) =>
        if (!csrfDefender.valid(request, response)) return null
        val challengeId = get("challenge").orNull
        mfaAuth.sendSms(challengeId) match {
          case Right(viewModel) => renderMfa(viewModel)
          case Left(error) =>
            mfaAuth.viewModel(challengeId) match {
              case Right(viewModel) => renderMfa(viewModel.withError(error.message))
              case Left(_) =>
                put("error", error.message)
                toLoginForm(request, null)
            }
        }
    }
  }

  @ignore
  private def renderMfa(viewModel: MfaLoginViewModel): View = {
    response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate")
    response.setHeader("Pragma", "no-cache")
    response.setHeader("Referrer-Policy", "no-referrer")
    csrfDefender.addToken(request, response)
    put("mfa", viewModel)
    put("setting", setting)
    forward("mfa")
  }

  @ignore
  private def credentialEditMessage(username: String, password: String): Option[String] = {
    if (setting.passwordReadOnly) {
      None
    } else {
      var credentialOk = true
      var msg = ""
      if (setting.checkPasswordStrength) {
        credentialOk = PasswordStrengthChecker.check(password, passwordPolicyProvider.getPolicy)
        msg = "检测到弱密码，请修改"
      }
      if (credentialOk) {
        credentialStore.getAge(username) foreach { age =>
          credentialOk = !age.expired
          msg = "密码已经过期，请修改"
        }
      }
      if credentialOk then None else Some(msg)
    }
  }

  @ignore
  private def mfaRequired(username: String): Boolean = {
    mfaService.exists { mfa =>
      mfa.policyEnabled && (
        (mfa.policyProvider match {
          case policy: EmsMfaPolicy => policy.required
          case _ => false
        }) ||
        (mfa.credentialStore match {
          case store: MfaPreferenceStore => store.isEnabled(username)
          case _ => false
        })
      )
    }
  }

  @ignore
  private def redirectToEdit(service: String, message: String): View = {
    val params = if (Strings.isNotBlank(service)) Map("service" -> service) else Map.empty[String, String]
    redirect(to("/cas/edit", params), message)
  }

  @ignore
  private def handleAuthError(e: AuthenticationException, username: String,
                              req: HttpServletRequest, service: String): View = {
    var msg = e match {
      case _: CredentialExpiredException => "密码已过期，无法登录，请联系管理员重置密码"
      case _ => casService.getMesage(e)
    }
    if (e.isInstanceOf[BadCredentialException]) {
      val fc = loginRetryService.incFailCount(username, WebClient.get(req))
      if (fc < loginRetryService.maxAuthTries) {
        msg += s",剩余${loginRetryService.maxAuthTries - fc}次机会"
      } else {
        msg += ",密码错误次数过多，请15分钟后再次尝试。"
      }
    }
    put("error", msg)
    toLoginForm(req, service)
  }

  @ignore
  def toLoginForm(req: HttpServletRequest, service: String): View = {
    if (entryPoint.isLocalLogin(req, null)) {
      if (casService.isValidClient(service)) {
        if (null != req.getParameter("gateway") && Strings.isNotBlank(service)) {
          redirectService(response, service)
        } else {
          if (setting.forceHttps && !RequestUtils.isHttps(request)) {
            val builder = new UrlBuilder(req.getContextPath)
            builder.setScheme("https").setServerName(req.getServerName).setPort(443)
              .setContextPath(req.getContextPath).setServletPath("/login")
              .setQueryString(req.getQueryString)
            redirectService(response, builder.buildUrl())
          } else {
            csrfDefender.addToken(req, response)
            put("setting", setting)
            if (setting.enableCaptcha) {
              val urls = captchaHelper.generateCaptchaUrl(request, response)
              put("captcha_url", urls._1)
              put("captcha_check_url", urls._2)
            }
            put("current_timestamp", System.currentTimeMillis)
            forward(s"index_${Ems.profile.replace('.', '_')},index")
          }
        }
      } else {
        response.getWriter.write("Invalid client")
        Status.Forbidden
      }
    } else {
      entryPoint.remoteLogin(req, response)
      null
    }
  }

  def success(): View = {
    put("logined", Securities.session.isDefined)
    forward()
  }

  private def forwardService(service: String, session: Session): View = {
    new LoginHelper(securityManager, ticketRegistry, casService).forwardService(request, response, this, service, session)
  }

  private def redirectService(response: HttpServletResponse, service: String): View = {
    response.sendRedirect(service)
    null
  }

  /**
   * 用于加密用户密码的公开key，注意不要更改这里16。
   */
  private def loginKey: String = {
    val serverName = request.getServerName
    if (serverName.length >= 16) {
      serverName.substring(0, 16)
    } else {
      Strings.rightPad(serverName, 16, '0')
    }
  }

}
