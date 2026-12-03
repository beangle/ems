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

import org.beangle.ids.mfa.MfaPolicyProvider
import org.beangle.ems.core.security.service.EmsMfaPolicy
import org.beangle.webmvc.annotation.mapping
import org.beangle.webmvc.support.ActionSupport
import org.beangle.webmvc.view.View
import scala.compiletime.uninitialized

/** 展示部署配置中当前提供的二次验证能力。 */
class MfaConfigAction extends ActionSupport {

  var mfaPolicyProvider: MfaPolicyProvider = uninitialized

  @mapping("status")
  def status(): View = {
    put("mfaEnabled", mfaPolicyProvider.enabled)
    put("mfaRequired", mfaPolicyProvider match {
      case policy: EmsMfaPolicy => policy.required
      case _ => false
    })
    put("mfaMethods", mfaPolicyProvider.methods.toSeq.sortBy(_.text).map(_.label))
    put("webauthnSupported", mfaPolicyProvider.webauthn.nonEmpty)
    put("webauthnIgnoredReason", mfaPolicyProvider match {
      case policy: EmsMfaPolicy => policy.webauthnIgnoredReason.orNull
      case _ => null
    })
    forward()
  }
}
