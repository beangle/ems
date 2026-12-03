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

package org.beangle.ems.portal.action.user

import org.beangle.commons.json.JsonObject
import org.beangle.ems.app.log.WebBusinessLogger
import org.beangle.ems.core.security.service.{MfaBindingSetup, MfaSelfService}
import org.beangle.ids.mfa.MfaMethod
import org.beangle.security.Securities
import org.beangle.webmvc.annotation.{mapping, param}
import org.beangle.webmvc.support.ActionSupport
import org.beangle.webmvc.view.View
import scala.compiletime.uninitialized

/** 当前用户管理自己的二次验证开关与动态验证码绑定。 */
class MfaAction extends ActionSupport {

  var mfaSelfService: MfaSelfService = uninitialized

  var businessLogger: WebBusinessLogger = uninitialized

  @mapping("")
  def index(): View = {
    val username = Securities.user
    val bindings = mfaSelfService.bindings(username)
    put("capabilityEnabled", mfaSelfService.capabilityEnabled)
    put("required", mfaSelfService.required)
    put("totpEnabled", mfaSelfService.totpEnabled)
    put("smsAvailable", mfaSelfService.smsAvailable(username))
    put("smsMobile", mfaSelfService.smsMobile(username).orNull)
    put("canEnable", mfaSelfService.canEnable(username))
    put("userEnabled", mfaSelfService.userEnabled(username))
    put("methods", mfaSelfService.availableMethods(username))
    put("bindings", bindings)
    put("totpBinding", bindings.find(_.method == MfaMethod.Totp.text).orNull)
    put("webauthnEnabled", mfaSelfService.webauthnEnabled)
    put("webauthnBindings", bindings.filter(_.method == MfaMethod.Webauthn.text))
    forward()
  }

  @mapping(value = "bind", methods = "get")
  def bind(): View = {
    mfaSelfService.setup(Securities.user) match {
      case Right(setup) => renderBinding(setup, None)
      case Left(error) => redirect("index", error)
    }
  }

  @mapping(value = "confirm", methods = "post")
  def confirm(@param("pending") pending: String, @param("code") code: String): View = {
    val username = Securities.user
    mfaSelfService.confirm(username, pending, code) match {
      case Right(_) =>
        businessLogger.info("用户开启二次验证", username, Map("method" -> MfaMethod.Totp.text))
        redirect("index", "二次验证已开启")
      case Left(error) =>
        mfaSelfService.setup(username) match {
          case Right(setup) => renderBinding(setup, Some(error))
          case Left(setupError) => redirect("index", setupError)
        }
    }
  }

  @mapping(value = "disable", methods = "post")
  def disable(): View = {
    val username = Securities.user
    mfaSelfService.disable(username) match {
      case Left(error) => redirect("index", error)
      case Right(true) =>
        businessLogger.info("用户关闭二次验证", username, Map("at" -> System.currentTimeMillis().toString))
        redirect("index", "二次验证已关闭")
      case Right(false) => redirect("index", "当前没有已开启的二次验证")
    }
  }

  @mapping(value = "enable", methods = "post")
  def enable(): View = {
    val username = Securities.user
    mfaSelfService.enableBySms(username) match {
      case Right(_) =>
        businessLogger.info("用户开启二次验证", username, Map("method" -> MfaMethod.Sms.text))
        redirect("index", "二次验证已开启")
      case Left(error) => redirect("index", error)
    }
  }

  @mapping(value = "webauthn/options", methods = "post")
  def webauthnOptions(): View = {
    mfaSelfService.webauthnRegisterOptions(Securities.user) match {
      case Right(setup) =>
        ok(JsonObject("ok" -> true, "pending" -> setup.pendingToken, "options" -> setup.optionsJson))
      case Left(error) =>
        ok(JsonObject("ok" -> false, "message" -> error))
    }
  }

  @mapping(value = "webauthn/confirm", methods = "post")
  def confirmWebAuthn(): View = {
    val username = Securities.user
    mfaSelfService.confirmWebAuthn(username, get("pending").orNull, get("credential").orNull,
      get("name").orNull) match {
      case Right(_) =>
        businessLogger.info("用户绑定安全密钥", username, Map("method" -> MfaMethod.Webauthn.text))
        ok(JsonObject("ok" -> true))
      case Left(error) =>
        ok(JsonObject("ok" -> false, "message" -> error))
    }
  }

  private def renderBinding(setup: MfaBindingSetup, error: Option[String]): View = {
    put("pending", setup.pendingToken)
    put("secretText", setup.secretText)
    put("qrSrc", setup.qrDataUri)
    error.foreach(msg => put("error", msg))
    forward("bind")
  }
}
