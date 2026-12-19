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
import org.beangle.commons.lang.ScopedContext
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.cas.service.CasService
import org.beangle.ids.cas.web.helper.CsrfDefender
import org.beangle.ids.mfa.*
import org.beangle.ids.service.{LoginRetryService, UserMobileProvider}
import org.beangle.ids.service.UserMobileProvider.MobileInfo
import org.beangle.ems.core.security.service.{EmsMfaPolicy, MfaPreferenceStore}
import org.beangle.notify.sms.{Mobile, SmsResponse, SmsSender, User}
import org.beangle.security.authc.{AuthenticationException, Authenticator, BadCredentialException, CredentialExpiredException, DefaultAccount}
import org.beangle.security.context.SecurityContext
import org.beangle.security.mfa.{MfaSecretCipher, TotpSecretGenerator, TotpService}
import org.beangle.security.session.{DefaultSession, Session}
import org.beangle.security.web.EntryPoint
import org.beangle.webmvc.ToURI
import org.beangle.webmvc.context.ActionContext
import org.beangle.webmvc.view.{RedirectActionView, View}
import org.beangle.security.web.WebSecurityManager
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.io.{PrintWriter, StringWriter}
import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.time.Instant
import scala.collection.mutable

class MfaLoginFlowTest extends AnyFunSuite, Matchers {

  private val agent = new Session.Agent("test", "127.0.0.1", "test")

  private class FakeRequest(params: Map[String, Any], method: String = "POST") {
    val attributes = mutable.Map.empty[String, Any]
    private val headers = Map("User-Agent" -> "Mozilla/5.0 (X11; Linux x86_64)", "X-Forwarded-For" -> "127.0.0.1")

    val proxy: HttpServletRequest = Proxy.newProxyInstance(
      getClass.getClassLoader, Array(classOf[HttpServletRequest]),
      new InvocationHandler {
        override def invoke(p: Any, m: Method, args: Array[Any]): Any = m.getName match {
          case "getMethod" => method
          case "getParameter" => params.get(args(0).toString).map(_.toString).orNull
          case "getParameterValues" => params.get(args(0).toString).map(v => Array(v.toString)).orNull
          case "getHeader" => headers.getOrElse(args(0).toString, null)
          case "getAttribute" => attributes.getOrElse(args(0).toString, null)
          case "setAttribute" => attributes.put(args(0).toString, args(1)); null
          case "removeAttribute" => attributes.remove(args(0).toString); null
          case "getContextPath" => ""
          case "getServletPath" => "/cas/login"
          case "getRequestURI" => "/cas/login"
          case "getQueryString" => null
          case "getServerName" => "localhost"
          case "getServerPort" => Int.box(80)
          case "getScheme" => "http"
          case "getProtocol" => "HTTP/1.1"
          case "getRemoteAddr" => "127.0.0.1"
          case "getLocalAddr" => "127.0.0.1"
          case "getRemotePort" => Int.box(12345)
          case "getLocale" => java.util.Locale.CHINA
          case "getCookies" => null
          case "getRequestURL" => new StringBuffer("http://localhost/cas/login")
          case "isSecure" => Boolean.box(false)
          case "equals" => Boolean.box(p.asInstanceOf[AnyRef] eq args(0).asInstanceOf[AnyRef])
          case "hashCode" => Int.box(System.identityHashCode(p))
          case "toString" => "FakeRequest"
          case _ => defaultValue(m.getReturnType)
        }
      }).asInstanceOf[HttpServletRequest]
  }

  private class FakeResponse {
    val redirects = mutable.Buffer.empty[String]
    val errors = mutable.Buffer.empty[String]
    val body = new StringWriter

    val proxy: HttpServletResponse = Proxy.newProxyInstance(
      getClass.getClassLoader, Array(classOf[HttpServletResponse]),
      new InvocationHandler {
        override def invoke(p: Any, m: Method, args: Array[Any]): Any = m.getName match {
          case "sendRedirect" => redirects += args(0).toString; null
          case "sendError" => errors += String.valueOf(args(0)); null
          case "getWriter" => new PrintWriter(body)
          case "getCharacterEncoding" => "UTF-8"
          case "setCharacterEncoding" => null
          case "isCommitted" => Boolean.box(false)
          case "encodeRedirectURL" => args(0)
          case "equals" => Boolean.box(p.asInstanceOf[AnyRef] eq args(0).asInstanceOf[AnyRef])
          case "hashCode" => Int.box(System.identityHashCode(p))
          case "toString" => "FakeResponse"
          case _ => defaultValue(m.getReturnType)
        }
      }).asInstanceOf[HttpServletResponse]
  }

  private def defaultValue(clazz: Class[?]): AnyRef = {
    if clazz == classOf[Boolean] then Boolean.box(false)
    else if clazz == classOf[Int] then Int.box(0)
    else if clazz == classOf[Long] then Long.box(0L)
    else if clazz == classOf[Short] then Short.box(0)
    else if clazz == classOf[Byte] then Byte.box(0)
    else if clazz == classOf[Char] then Char.box(0)
    else if clazz == classOf[Float] then Float.box(0)
    else if clazz == classOf[Double] then Double.box(0)
    else null
  }

  private class FakeSecurityManager(var password: String) extends WebSecurityManager {
    var logins = 0
    var expired = false
    authenticator = new Authenticator {
      override def authenticate(token: org.beangle.security.authc.AuthenticationToken): org.beangle.security.authc.Account = {
        if expired then throw new CredentialExpiredException("密码过期", token)
        else if token.credential.toString == password then new DefaultAccount("alice", "Alice")
        else throw new BadCredentialException("密码错误", token, null)
      }
    }

    override def login(request: HttpServletRequest, response: HttpServletResponse, token: org.beangle.security.authc.AuthenticationToken): Session = {
      logins += 1
      new DefaultSession("sid" + logins, new DefaultAccount("alice", "Alice"), Instant.now, agent, 1800)
    }
  }

  private class FakeCsrf extends CsrfDefender("test-key", "http://localhost") {
    override def valid(req: HttpServletRequest, res: HttpServletResponse): Boolean = true
    override def addToken(req: HttpServletRequest, res: HttpServletResponse): Unit = ()
  }

  private class FakeCredentialStore extends org.beangle.security.authc.DBCredentialStore {
    override def getPassword(principal: Any): Option[String] = None
    override def updatePassword(principal: Any, rawPassword: String): Unit = ()
    override def getAge(principal: Any): Option[org.beangle.security.authc.CredentialAge] = None
  }

  private class FakeRetry extends LoginRetryService {
    var fails = 0
    override def getFailCount(principal: String): Int = fails
    override def incFailCount(principal: String, agent: Session.Agent): Int = {
      fails += 1
      fails
    }
    override def isOverMaxTries(principal: String): Boolean = false
    override def maxAuthTries: Int = 5
  }

  private class FakePolicy(policyEnabled: Boolean, policyMethods: Set[MfaMethod],
                           policyRequired: Boolean = false) extends MfaPolicyProvider, EmsMfaPolicy {
    override def enabled: Boolean = policyEnabled
    override def methods: Set[MfaMethod] = policyMethods
    override def issuer: String = "Test Issuer"
    override def required: Boolean = policyRequired
  }

  private class FakeCredentials(secret: Array[Byte]) extends MfaCredentialStore, MfaPreferenceStore {
    var bound = true
    var preferenceEnabled = true
    override def hasTotp(username: String): Boolean = bound
    override def isEnabled(username: String): Boolean = preferenceEnabled
    override def secretOf(username: String): Option[Array[Byte]] = if bound then Some(secret) else None
    override def bindTotp(username: String, raw: Array[Byte]): Boolean = {
      bound = true
      preferenceEnabled = true
      true
    }
  }

  private class FakeQr extends MfaQrCodeRenderer {
    override def otpauthUrl(issuer: String, account: String, secret: Array[Byte]): String = "otpauth://totp/test"
    override def dataUri(content: String): String = "data:image/png;base64,stub"
  }

  private class FakeMobile extends UserMobileProvider {
    override def get(principal: String): Option[MobileInfo] = Some(MobileInfo(principal, "Alice", "13812345678"))
  }

  private class RecordingSender extends SmsSender {
    val messages = mutable.Buffer.empty[String]
    override def send(receiver: Mobile, contents: String): SmsResponse = { messages += contents; SmsResponse.ok("ok") }
    override def send(receiver: User, contents: String): SmsResponse = SmsResponse.ok("ok")
    def lastCode: String = "[0-9]{6}".r.findFirstIn(messages.last).get
  }

  private case class Result(view: View, attrs: Map[String, Any]) {
    def viewModel: MfaLoginViewModel = attrs.getOrElse("mfa", throw new AssertionError("attrs=" + attrs)).asInstanceOf[MfaLoginViewModel]
    def error: Option[String] = attrs.get("error").map(_.toString)
  }

  private class Fixture(enabled: Boolean, methods: Set[MfaMethod], required: Boolean = false) {
    val secret = "12345678901234567890".getBytes("US-ASCII")
    val securityManager = new FakeSecurityManager("secret")
    val policy = new FakePolicy(enabled, methods, required)
    val credentials = new FakeCredentials(secret)
    val challengeService = new MfaChallengeService
    challengeService.cache = MfaCaches.build("test_mfa_login_flow", classOf[MfaChallenge], 300, None)
    val cipher = new MfaSecretCipher("unit-test-cas-key")
    val totpService = new TotpService
    totpService.replayCache = TotpService.inMemory()
    val sender = new RecordingSender
    val smsService = new MfaSmsChallengeService("unit-test-cas-key")
    smsService.challengeService = challengeService
    smsService.mobileProvider = new FakeMobile
    smsService.smsSender = Some(sender)
    val retry = new FakeRetry

    val mfa = new MfaAuthenticationService
    mfa.policyProvider = policy
    mfa.challengeService = challengeService
    mfa.credentialStore = credentials
    mfa.totpService = totpService
    mfa.secretGenerator = new TotpSecretGenerator
    mfa.smsService = smsService
    mfa.qrRenderer = new FakeQr
    mfa.loginRetryService = retry
    mfa.cipher = cipher

    private val setting = new CasSetting
    setting.enableCaptcha = false
    setting.enableSmsLogin = false
    setting.passwordReadOnly = false
    setting.checkPasswordStrength = false
    setting.forceHttps = false
    setting.displayLoginSwitch = false
    setting.key = "test-key"
    setting.origin = "http://localhost"

    val action = new LoginAction(securityManager, null)
    action.setting = setting
    action.csrfDefender = new FakeCsrf
    action.casService = new CasService {
      override def isValidClient(url: String): Boolean = true
      override def getMesage(e: Exception): String = "密码错误"
    }
    action.entryPoint = new EntryPoint {
      override def isLocalLogin(req: HttpServletRequest, ae: AuthenticationException): Boolean = true
      override def remoteLogin(request: HttpServletRequest, response: HttpServletResponse): Unit = ()
      override def commence(request: HttpServletRequest, response: HttpServletResponse, ae: AuthenticationException): Unit = ()
    }
    action.securityContextBuilder = new org.beangle.security.web.access.SecurityContextBuilder {
      override def find(request: HttpServletRequest, response: HttpServletResponse): SecurityContext = {
        new SecurityContext(None, null, None, None)
      }
      override def build(request: HttpServletRequest, session: Option[Session]): SecurityContext = {
        new SecurityContext(session, null, None, None)
      }
    }
    action.loginRetryService = retry
    action.credentialStore = new FakeCredentialStore
    action.mfaService = Some(mfa)

    def call(params: Map[String, Any], method: String = "POST")(body: => View): Result = {
      val request = new FakeRequest(params, method)
      val response = new FakeResponse
      val context = new ActionContext(request.proxy, response.proxy, null, params, false, Nil)
      val anonymous = new SecurityContext(None, null, None, None)
      val view = ScopedContext.runWith(ActionContext.key -> context) {
        SecurityContext.set(anonymous)
        body
      }
      Result(view, request.attributes.toMap)
    }

    def loginAttempt(password: String = "secret", extra: Map[String, Any] = Map.empty): Result = {
      val first = call(Map("username" -> "alice", "password" -> password) ++ extra)(action.index(null))
      val challenge = first.view match {
        case redirect: RedirectActionView => redirect.to match {
          case target: ToURI if target.uri == "/cas/login/mfa" =>
            Some(target.url.split("challenge=")(1).split("&")(0))
          case _ => None
        }
        case _ => None
      }
      challenge match {
        case Some(id) => call(Map("challenge" -> id), "GET")(action.mfa())
        case None => first
      }
    }

    def verify(vm: MfaLoginViewModel, method: MfaMethod, code: String): Result = {
      call(Map("challenge" -> vm.challengeId, "method" -> method.text, "code" -> code))(action.mfa())
    }
  }

  test("policy disabled keeps the original one step login") {
    val f = new Fixture(enabled = false, Set(MfaMethod.Totp))
    val result = f.loginAttempt()
    f.securityManager.logins should be(1)
    result.attrs.contains("mfa") should be(false)
  }

  test("enabled capability does not challenge users without a binding") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    f.credentials.bound = false
    f.credentials.preferenceEnabled = false
    val result = f.loginAttempt()
    f.securityManager.logins should be(1)
    result.attrs.contains("mfa") should be(false)
  }

  test("opted-in sms user is challenged even without a totp binding") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Sms))
    f.credentials.bound = false
    f.credentials.preferenceEnabled = true
    val result = f.loginAttempt()
    f.securityManager.logins should be(0)
    result.viewModel.methods.map(_.method) should be(Seq(MfaMethod.Sms))
  }

  test("required policy challenges users without a binding or preference") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp), required = true)
    f.credentials.bound = false
    f.credentials.preferenceEnabled = false
    val result = f.loginAttempt()
    f.securityManager.logins should be(0)
    result.viewModel.methods.map(_.method) should be(Seq(MfaMethod.Totp))
    result.viewModel.methods.head.qrDataUri should not be empty
  }

  test("required policy rejects isService login without a binding") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp), required = true)
    f.credentials.bound = false
    f.credentials.preferenceEnabled = false
    val result = f.loginAttempt(extra = Map("isService" -> "true"))
    f.securityManager.logins should be(0)
    result.attrs.contains("mfa") should be(false)
    result.error.isDefined should be(true)
  }

  test("correct password without the second factor creates no session") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val result = f.loginAttempt()
    f.securityManager.logins should be(0)
    result.viewModel.challengeId should not be empty
    result.viewModel.methods.map(_.method) should be(Seq(MfaMethod.Totp))
  }

  test("mfa page can be reopened by GET without submitting a code") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val vm = f.loginAttempt().viewModel
    val reopened = f.call(Map("challenge" -> vm.challengeId), "GET")(f.action.mfa())
    f.securityManager.logins should be(0)
    reopened.viewModel.challengeId should be(vm.challengeId)
    reopened.viewModel.hasError should be(false)
  }

  test("isService login is rejected before password for a bound user") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val result = f.loginAttempt(extra = Map("isService" -> "true"))
    f.securityManager.logins should be(0)
    result.attrs.contains("mfa") should be(false)
    result.error.isDefined should be(true)
  }

  test("wrong password creates no session and counts a failure") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val result = f.loginAttempt(password = "wrong")
    f.securityManager.logins should be(0)
    f.retry.fails should be(1)
    result.error.isDefined should be(true)
  }

  test("expired password shows an actionable message without counting a failure") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp), required = true)
    f.securityManager.expired = true
    val result = f.loginAttempt()
    f.securityManager.logins should be(0)
    f.retry.fails should be(0)
    result.error should be(Some("密码已过期，无法登录，请联系管理员重置密码"))
  }

  test("totp success creates exactly one session and challenge cannot be replayed") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val pending = f.loginAttempt()
    f.securityManager.logins should be(0)
    val vm = pending.viewModel
    val now = System.currentTimeMillis()
    f.totpService.clock = () => now
    val code = f.totpService.codeAt(f.secret, now)
    val first = f.verify(vm, MfaMethod.Totp, code)
    f.securityManager.logins should be(1)
    first.error should be(None)

    val second = f.verify(vm, MfaMethod.Totp, code)
    f.securityManager.logins should be(1)
    second.error.isDefined should be(true)
  }

  test("wrong totp code keeps the mfa page and creates no session") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp))
    val vm = f.loginAttempt().viewModel
    val result = f.verify(vm, MfaMethod.Totp, "000000")
    f.securityManager.logins should be(0)
    result.viewModel.hasError should be(true)
  }

  test("totp verification does not trigger sms when both methods are enabled") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Totp, MfaMethod.Sms))
    val vm = f.loginAttempt().viewModel
    vm.methods.map(_.method) should contain theSameElementsAs Seq(MfaMethod.Totp, MfaMethod.Sms)
    val now = System.currentTimeMillis()
    f.totpService.clock = () => now
    val result = f.verify(vm, MfaMethod.Totp, f.totpService.codeAt(f.secret, now))
    f.securityManager.logins should be(1)
    f.sender.messages should be(empty)
    result.error should be(None)
  }

  test("sms second factor sends a code and creates one session") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Sms))
    val vm = f.loginAttempt().viewModel
    f.securityManager.logins should be(0)
    val sent = f.call(Map("challenge" -> vm.challengeId))(f.action.sendMfaSms())
    sent.viewModel.methods.head.smsSent should be(true)
    val code = f.sender.lastCode
    f.verify(vm, MfaMethod.Sms, code)
    f.securityManager.logins should be(1)
    f.verify(vm, MfaMethod.Sms, code)
    f.securityManager.logins should be(1)
  }

  test("no available method fails closed") {
    val f = new Fixture(enabled = true, Set(MfaMethod.Sms))
    f.smsService.smsSender = None
    val result = f.loginAttempt()
    f.securityManager.logins should be(0)
    result.attrs.contains("mfa") should be(false)
    result.error.isDefined should be(true)
  }
}
