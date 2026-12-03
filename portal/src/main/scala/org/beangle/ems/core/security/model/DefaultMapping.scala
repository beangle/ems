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

package org.beangle.ems.core.security.model

import org.beangle.data.orm.{IdGenerator, MappingModule}

object DefaultMapping extends MappingModule {

  def binding(): Unit = {
    defaultIdGenerator(classOf[Int], IdGenerator.AutoIncrement)
    defaultIdGenerator(classOf[Long], IdGenerator.AutoIncrement)

    defaultCache("ems", "read-write")

    bind[FuncPermission].declare { e =>
      e.role & e.resource & e.beginAt are notnull
      e.actions is length(100)
      e.restrictions is length(100)
      e.remark is length(100)
      index("", false, e.role)
    }

    bind[RoleAppEnv].declare { e =>
      e.role & e.app & e.env are notnull
      index("idx_role_app_env", true, e.role, e.app, e.env)
    }

    bind[Channel].declare { e =>
      e.base is length(200)
      e.app & e.channelType & e.embedMode are notnull
      index("idx_channel", true, e.app, e.channelType)
    }

    bind[Menu].declare { e =>
      e.name & e.enName & e.remark are length(100)
      e.indexno is length(50)
      e.children.is(depends("parent"), orderby("indexno"))
      e.route is length(300)
      e.icon is length(200)
      index("", false, e.channel)
    }

    bind[FuncResource].declare { e =>
      e.name.is(notnull, length(200))
      e.app & e.scope are notnull
      e.scope is column("scope_")
      e.title.is(notnull, length(200))
      e.remark & e.actions are length(200)
    }

    bind[DataResource].declare { e =>
      e.name & e.typeName are length(200)
      e.title is length(200)
      e.scope is column("scope_")
      e.remark & e.actions are length(200)
    }

    bind[DataPermission].declare { e =>
      e.description is length(100)
      e.filters is length(600)
    }

    bind[SessionConfig].declare { e =>
      index("idx_session_config", true, e.domain, e.category)
    }

    bind[UserMfaCredential].declare { e =>
      e.user & e.method & e.secretCipher & e.confirmedAt are notnull
      e.method is length(20)
      e.secretCipher is length(500)
      index("idx_user_mfa_credential", true, e.user, e.method)
    }

    bind[UserMfaWebAuthnCredential].declare { e =>
      e.user & e.credentialId & e.attestationObject & e.counter & e.name & e.confirmedAt are notnull
      e.credentialId is length(500)
      e.attestationObject is length(8000)
      e.transports is length(200)
      e.aaguid is length(50)
      e.name is length(100)
      index("idx_user_webauthn_credential", true, e.user, e.credentialId)
    }

    bind[SessionEvent].declare { e =>
      e.principal & e.username & e.name are length(100)
      e.detail is length(1000)
    }

    bind[OAuthToken].declare { e =>
      e.token is length(500)
      e.scope is(length(200), column("scope_"))
    }

    all.except(classOf[SessionEvent], classOf[OAuthToken], classOf[UserMfaCredential],
      classOf[UserMfaWebAuthnCredential]).cacheAll()
  }

}
