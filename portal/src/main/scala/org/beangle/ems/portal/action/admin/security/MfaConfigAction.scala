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

package org.beangle.ems.portal.action.admin.security

import org.beangle.ems.app.log.WebBusinessLogger
import org.beangle.ems.core.security.service.MfaCredentialService
import org.beangle.security.Securities
import org.beangle.webmvc.annotation.mapping
import org.beangle.webmvc.support.ActionSupport
import org.beangle.webmvc.view.View
import scala.compiletime.uninitialized

import java.time.Instant

/** 管理员解除用户二次验证绑定；策略本身只由部署配置文件决定。 */
class MfaConfigAction extends ActionSupport {

  var mfaCredentialService: MfaCredentialService = uninitialized
  var businessLogger: WebBusinessLogger = uninitialized

  @mapping("binding")
  def binding(): View = {
    forward()
  }

  @mapping(value = "reset", methods = "post")
  def reset(): View = {
    val username = get("username", "").trim
    if (username.isEmpty) {
      addError("请输入要解除绑定的用户代码")
      forward("binding")
    } else {
      val removed = mfaCredentialService.reset(username)
      auditReset(username, removed)
      if (removed) redirect("binding", s"已解除${username}的动态验证码绑定")
      else redirect("binding", s"${username}没有动态验证码绑定")
    }
  }

  /** 审计：操作者由业务日志记录，这里补充目标用户名与时间，绝不记录密钥。 */
  private def auditReset(username: String, removed: Boolean): Unit = {
    businessLogger.info("解除用户的二次验证绑定", username,
      Map("target" -> username, "operator" -> Securities.user, "removed" -> removed, "at" -> Instant.now.toString))
  }
}
