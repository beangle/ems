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

import org.beangle.ids.mfa.MfaMethod
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class MfaPolicyServiceTest extends AnyFunSuite, Matchers {

  test("parse enabled policy with supported methods") {
    MfaPolicyService.parse(true, false, "totp,sms,webauthn") should be(
      Right(MfaPolicyConfig(true, false, Set(MfaMethod.Totp, MfaMethod.Sms, MfaMethod.Webauthn)))
    )
  }

  test("enabled policy requires at least one supported method") {
    MfaPolicyService.parse(true, false, "") should be(Left("启用二次验证时至少配置一种方式: totp、sms 或 webauthn"))
  }

  test("unknown methods are rejected instead of silently ignored") {
    MfaPolicyService.parse(true, false, "totp,email") should be(Left("不支持的二次验证方式: email"))
  }

  test("disabled policy accepts empty methods and does not trigger mfa") {
    MfaPolicyService.parse(false, false, "") should be(Right(MfaPolicyConfig(false, false, Set.empty)))
  }

  test("required policy covers users without a personal preference") {
    MfaPolicyService.parse(true, true, "totp") should be(
      Right(MfaPolicyConfig(true, true, Set(MfaMethod.Totp)))
    )
  }

  test("required policy cannot be configured without capability") {
    MfaPolicyService.parse(false, true, "totp") should be(
      Left("未启用二次验证能力时不能设置强制认证")
    )
  }
}
