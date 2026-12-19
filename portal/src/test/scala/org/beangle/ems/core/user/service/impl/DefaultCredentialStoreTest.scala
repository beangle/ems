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

package org.beangle.ems.core.user.service.impl

import org.beangle.ems.core.cas.service.DaoAccountStore
import org.beangle.ems.core.config.model.{Domain, Env}
import org.beangle.ems.core.user.model.*
import org.beangle.ems.core.user.service.UserService
import org.beangle.ids.cas.service.DBLdapCredentialChecker
import org.beangle.security.authc.*
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

class DefaultCredentialStoreTest extends AnyFunSuite, Matchers {

  test("expired credential is verified before reporting CredentialExpiredException") {
    val user = new User
    user.code = "alice"
    user.password = "secret"

    val account = new DefaultAccount("alice", "Alice")
    account.credentialExpired = true

    val userService = new StubUserService(user, account)
    val store = new DefaultCredentialStore
    store.userService = userService
    val checker = new DBLdapCredentialChecker
    checker.dbStore = store

    val realm = new DefaultAccountRealm(new DaoAccountStore(userService), checker)
    intercept[CredentialExpiredException] {
      realm.getAccount(new UsernamePasswordToken("alice", "secret"))
    }
    intercept[BadCredentialException] {
      realm.getAccount(new UsernamePasswordToken("alice", "wrong"))
    }
  }

  private class StubUserService(user: User, account: DefaultAccount) extends UserService {
    override def get(code: String): Option[User] = Option.when(code == user.code)(user)
    override def getAccount(code: String): Option[DefaultAccount] = Option.when(code == user.code)(account)
    override def getIgnoreCase(code: String): Option[User] = ???
    override def get(id: Long): User = ???
    override def getRoles(user: User, ship: MemberShip): collection.Seq[RoleMember] = ???
    override def getRoles(user: User, domain: Domain, env: Option[Env]): Seq[Role] = ???
    override def create(creator: User, user: User): Unit = ???
    override def remove(creator: User, user: User): Unit = ???
    override def isRoot(user: User): Boolean = ???
    override def getCategories(): Seq[Category] = ???
    override def enable(manager: User, accountIds: Iterable[Long], enabled: Boolean): Int = ???
    override def getActivePassword(code: String): Option[String] = ???
    override def getPasswordAge(code: String): Option[CredentialAge] = ???
    override def updatePassword(code: String, rawPassword: String): Unit = ???
  }
}
