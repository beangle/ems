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
import org.beangle.ids.mfa.{MfaMethod, MfaPolicyProvider}
import scala.compiletime.uninitialized

/** 部署配置中的二次验证能力。是否对某个账户触发由 required 或用户偏好决定。 */
final case class MfaPolicyConfig(enabled: Boolean, required: Boolean, methods: Set[MfaMethod])

/** EMS 自有的强制策略，beangle-ids 只负责能力与登录编排。 */
trait EmsMfaPolicy {
  def required: Boolean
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
    else if enabled && parsed.isEmpty then Left("启用二次验证时至少配置一种方式: totp 或 sms")
    else Right(MfaPolicyConfig(enabled, required, parsed))
  }
}

/** 二次验证能力只读取部署配置，不提供数据库或后台页面配置。 */
class MfaPolicyService extends MfaPolicyProvider, EmsMfaPolicy {

  var domainService: DomainService = uninitialized
  var enabledConfig: String = "false"
  var requiredConfig: String = "false"
  var methodsConfig: String = "totp"

  private lazy val config: MfaPolicyConfig =
    MfaPolicyService.parse(
      java.lang.Boolean.parseBoolean(enabledConfig),
      java.lang.Boolean.parseBoolean(requiredConfig),
      methodsConfig)
      .fold(error => throw new IllegalArgumentException(s"登录二次验证配置错误: $error"), identity)

  override def enabled: Boolean = config.enabled

  override def required: Boolean = config.required

  override def methods: Set[MfaMethod] = config.methods

  override def issuer: String = domainService.getDomain.title
}
