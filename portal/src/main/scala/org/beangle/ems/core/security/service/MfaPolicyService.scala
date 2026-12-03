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

package org.beangle.ems.core.security.service

import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.app.Ems
import org.beangle.ids.mfa.{MfaMethod, MfaPolicyProvider, MfaWebAuthnSetting}
import org.slf4j.LoggerFactory
import scala.compiletime.uninitialized

/** 部署配置中的二次验证能力。是否对某个账户触发由 required 或用户偏好决定。 */
final case class MfaPolicyConfig(enabled: Boolean, required: Boolean, methods: Set[MfaMethod])

/** EMS 自有的强制策略，beangle-ids 只负责能力与登录编排。 */
trait EmsMfaPolicy {
  def required: Boolean

  /** 配置了 WebAuthn 但因部署地址不合规而被忽略时的原因。 */
  def webauthnIgnoredReason: Option[String] = None
}

object MfaPolicyService {

  /** 解析并校验 `<login><mfa enabled="" required="" methods=""/></login>`。 */
  def parse(enabled: Boolean, required: Boolean, methods: String): Either[String, MfaPolicyConfig] = {
    val names = Option(methods).toSeq
      .flatMap(_.split(","))
      .map(_.trim.toLowerCase)
      .filter(_.nonEmpty)
      .distinct
    val unsupported = names.filter(name => MfaMethod.of(name).isEmpty)
    val parsed = names.flatMap(MfaMethod.of).toSet
    if required && !enabled then Left("未启用二次验证能力时不能设置强制认证")
    else if unsupported.nonEmpty then Left(s"不支持的二次验证方式: ${unsupported.mkString(",")}")
    else if enabled && parsed.isEmpty then Left("启用二次验证时至少配置一种方式: totp、sms 或 webauthn")
    else Right(MfaPolicyConfig(enabled, required, parsed))
  }
}

/** 二次验证能力只读取部署配置，不提供数据库或后台页面配置。 */
class MfaPolicyService extends MfaPolicyProvider, EmsMfaPolicy {

  private val logger = LoggerFactory.getLogger(classOf[MfaPolicyService])

  var domainService: DomainService = uninitialized
  var enabledConfig: String = "false"
  var requiredConfig: String = "false"
  var methodsConfig: String = "totp"
  var baseUrl: String = ""
  var casUrl: String = ""
  var portalUrl: String = ""

  private lazy val rawConfig: MfaPolicyConfig =
    MfaPolicyService.parse(
      java.lang.Boolean.parseBoolean(enabledConfig),
      java.lang.Boolean.parseBoolean(requiredConfig),
      methodsConfig)
      .fold(error => throw new IllegalArgumentException(s"登录二次验证配置错误: $error"), identity)

  private lazy val webauthnResolution: Option[Either[String, MfaWebAuthnSetting]] = {
    if rawConfig.methods.contains(MfaMethod.Webauthn) then {
      val base = if baseUrl.trim.isEmpty then Ems.base else baseUrl.trim
      val cas = if casUrl.trim.isEmpty then Ems.cas else casUrl.trim
      val portal = if portalUrl.trim.isEmpty then Ems.portal else portalUrl.trim
      val result = WebAuthnOrigin.resolve(base, cas, portal)
      result.left.foreach(reason => logger.warn(s"WebAuthn 配置已忽略: $reason"))
      Some(result)
    } else None
  }

  private lazy val effectiveMethods: Set[MfaMethod] = {
    webauthnResolution match {
      case Some(Left(_)) => rawConfig.methods - MfaMethod.Webauthn
      case _ => rawConfig.methods
    }
  }

  private lazy val config: MfaPolicyConfig = {
    if rawConfig.required && effectiveMethods.isEmpty then {
      val reason = webauthnIgnoredReason.map(value => s": $value").getOrElse("")
      throw new IllegalArgumentException(s"登录二次验证配置错误: 强制认证没有可用方式$reason")
    }
    MfaPolicyConfig(rawConfig.enabled && effectiveMethods.nonEmpty, rawConfig.required, effectiveMethods)
  }

  override def enabled: Boolean = config.enabled

  override def required: Boolean = config.required

  override def methods: Set[MfaMethod] = config.methods

  override def issuer: String = domainService.getDomain.title

  override def webauthn: Option[MfaWebAuthnSetting] = {
    if methods.contains(MfaMethod.Webauthn) then webauthnResolution.collect { case Right(setting) => setting }
    else None
  }

  override def webauthnIgnoredReason: Option[String] = {
    webauthnResolution.collect { case Left(reason) => reason }
  }
}
