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
import org.beangle.data.dao.{EntityDao, OqlBuilder}
import org.beangle.ems.app.Ems
import org.beangle.ems.app.log.WebBusinessLogger
import org.beangle.ems.core.config.model.App
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.security.model.{DataPermission, FuncPermission, FuncResource}
import org.beangle.ems.core.security.service.{MfaBindingSetup, MfaSelfService, ProfileService}
import org.beangle.ems.core.user.model.{Role, User}
import org.beangle.ems.core.user.service.{DimensionService, UserService}
import org.beangle.ems.cas.helper.LoginSettingService
import org.beangle.ems.portal.helper.ProfileHelper
import org.beangle.ids.mfa.MfaMethod
import org.beangle.security.Securities
import org.beangle.webmvc.annotation.{action, mapping, param}
import org.beangle.webmvc.support.ActionSupport
import org.beangle.webmvc.view.{Status, View}

import scala.collection.mutable
import scala.compiletime.uninitialized

/** 当前用户查看账户资料、权限范围并管理自己的二次验证。 */
@action("/user/profile")
class MfaAction extends ActionSupport {

  var mfaSelfService: MfaSelfService = uninitialized

  var businessLogger: WebBusinessLogger = uninitialized

  var entityDao: EntityDao = uninitialized

  var userService: UserService = uninitialized

  var domainService: DomainService = uninitialized

  var profileService: ProfileService = uninitialized

  var dimensionService: DimensionService = uninitialized

  var loginSettingService: LoginSettingService = uninitialized

  @mapping("")
  def index(): View = {
    val username = Securities.user
    val bindings = mfaSelfService.bindings(username)
    val maybeUser = userService.get(username)
    if maybeUser.isEmpty then return Status.NotFound
    val me = maybeUser.get
    val domain = domainService.getDomain
    val roles = userService.getRoles(me, domain, None)
    val envs = dimensionService.getEnvs()
    val roleEnvNames = roles.map { role =>
      val envIds = role.envIdSet
      val names = if envIds.isEmpty then Seq("全部场景") else envs.filter(env => envIds.contains(env.id)).map(_.name)
      role.id.toString -> names
    }.toMap
    val funcResources = findFuncResources(roles)
    val permissionsByApp = mutable.LinkedHashMap.empty[String, Seq[String]]
    funcResources.foreach { resource =>
      val key = appLabel(resource.app)
      permissionsByApp.update(key, permissionsByApp.getOrElse(key, Seq.empty) :+ resource.title)
    }
    val profiles = profileService.getProfiles(username)
    new ProfileHelper(entityDao, profileService, dimensionService).populateInfo(profiles, dimensionService.getAll())
    val account = Securities.session.get.principal

    put("user", me)
    put("domain", domain)
    put("avatarUrl", Ems.avatarUrl(username) + "?t=" + System.currentTimeMillis())
    put("portalUrl", Ems.portal)
    put("passwordChangeable", !account.credentialReadOnly && !loginSettingService.remoteOnly)
    put("isRoot", userService.isRoot(me))
    put("remoteLogin", account.remoteToken.isDefined)
    put("roles", roles)
    put("roleEnvNames", roleEnvNames)
    put("permissionsByApp", permissionsByApp)
    put("dataPermissions", findDataPermissions(domain, roles))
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

  private def findFuncResources(roles: Seq[Role]): Seq[FuncResource] = {
    if roles.isEmpty then {
      Seq.empty
    } else {
      val query = OqlBuilder.from[FuncResource](classOf[FuncPermission].getName, "fp")
        .where("fp.role in (:roles)", roles)
        .where("fp.resource.enabled=true")
        .select("fp.resource")
        .cacheable()
      entityDao.search(query).distinct.sortBy { resource =>
        (Option(resource.app.indexno).getOrElse(""), Option(resource.title).getOrElse(""))
      }
    }
  }

  private def findDataPermissions(domain: org.beangle.ems.core.config.model.Domain, roles: Seq[Role]): Seq[DataPermission] = {
    val query = OqlBuilder.from(classOf[DataPermission], "dp")
    query.where("dp.domain=:domain", domain)
    if roles.isEmpty then query.where("dp.role is null")
    else query.where("(dp.role is null or dp.role in (:roles))", roles)
    query.orderBy("dp.resource.title, dp.beginAt desc")
    entityDao.search(query)
  }

  private def appLabel(app: App): String = {
    val title = Option(app.title).filter(_.nonEmpty).getOrElse(app.name)
    s"$title (${app.name})"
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
