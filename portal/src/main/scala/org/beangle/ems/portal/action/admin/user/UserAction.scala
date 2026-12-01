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

package org.beangle.ems.portal.action.admin.user

import org.beangle.commons.collection.{Collections, Order}
import org.beangle.commons.lang.Strings
import org.beangle.data.dao.{Condition, Operation, OqlBuilder}
import org.beangle.ems.app.log.WebBusinessLogger
import org.beangle.ems.app.{Ems, EmsApp}
import org.beangle.ems.core.config.model.Env
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.security.service.MfaCredentialService
import org.beangle.ems.core.user.model.*
import org.beangle.ems.core.user.service.{DimensionService, UserService}
import org.beangle.ems.portal.helper.{UserDashboardHelper, UserPropertyExtractor}
import org.beangle.security.Securities
import org.beangle.security.authc.DBCredentialStore
import org.beangle.security.codec.DefaultPasswordEncoder
import org.beangle.security.context.SecurityContext
import org.beangle.she.webmvc.{ExportSupport, RestfulAction}
import org.beangle.transfer.exporter.ExportContext
import org.beangle.webmvc.annotation.mapping
import org.beangle.webmvc.context.ActionContext
import org.beangle.webmvc.view.View

import java.time.Instant
import scala.compiletime.uninitialized

/**
 * 用户管理响应处理类
 *
 * @author chaostone 2005-9-29
 */
class UserAction extends RestfulAction[User], ExportSupport[User] {

  var userService: UserService = uninitialized

  var credentialStore: DBCredentialStore = uninitialized

  var domainService: DomainService = uninitialized

  var dimensionService: DimensionService = uninitialized

  var mfaCredentialService: MfaCredentialService = uninitialized

  var businessLogger: WebBusinessLogger = uninitialized

  var userDashboardHelper: UserDashboardHelper = uninitialized

  override def indexSetting(): Unit = {
    put("categories", userService.getCategories())
    put("departs", entityDao.findBy(classOf[Depart], "org", domainService.getOrg))
    put("isRoot", SecurityContext.get.isRoot)
  }

  def saveRole(): View = {
    val user = entityDao.get(classOf[User], getLongId("user"))
    val userMembers = user.roles
    val memberMap = new collection.mutable.HashMap[Role, RoleMember]
    for (gm <- userMembers) {
      if (gm.role.domain == domainService.getDomain) {
        memberMap.put(gm.role, gm)
      }
    }
    val newMembers = Collections.newBuffer[RoleMember]
    val removedMembers = Collections.newBuffer[RoleMember]
    val manager = loginUser
    val isAdmin = userService.isRoot(manager)
    val profileEnvIds = loadUserProfileEnvIds(user)
    //查找用户可以授权的角色
    val members =
      if (isAdmin) {
        val adminRoleQuery = OqlBuilder.from(classOf[Role], "r").where("r.domain=:domain", domainService.getDomain)
        entityDao.search(adminRoleQuery).map(r => new RoleMember(manager, r, MemberShip.Granter))
      } else {
        userService.getRoles(manager, MemberShip.Granter)
      }
    for (member <- members) {
      var myMember = memberMap.getOrElse(member.role, null)
      val isMember = getBoolean("member" + member.role.id, defaultValue = false)
      val isGranter = getBoolean("granter" + member.role.id, defaultValue = false)
      val isManager = getBoolean("manager" + member.role.id, defaultValue = false)
      if (!isMember && !isGranter && !isManager) {
        if (null != myMember) {
          user.roles -= myMember
          removedMembers += myMember
        }
      } else {
        if (null == myMember) myMember = new RoleMember(user, member.role)
        myMember.updatedAt = Instant.now
        myMember.member = isMember
        myMember.granter = isGranter
        myMember.manager = isManager
        if (isMember) myMember.setEnvIdSet(resolveMemberEnvIds(member.role, profileEnvIds))
        else myMember.setEnvIdSet(Set.empty)
        newMembers += myMember
      }
    }
    val ob = new Operation.Builder()
    for (m <- newMembers) ob.saveOrUpdate(m)
    for (m <- removedMembers) ob.remove(m)
    entityDao.execute(ob)
    entityDao.refresh(user)

    //记录日志
    val newRoleNames = newMembers.map(_.role.getName).mkString(",")
    val removeRoleNames = removedMembers.map(_.role.getName).mkString(",")
    val summary1 = if newMembers.nonEmpty then s",新增了$newRoleNames" else ""
    val summary2 = if removedMembers.nonEmpty then s",删除了$removeRoleNames" else ""
    businessLogger.info(s"修改${user.name}的角色$summary1$summary2", user.id, ActionContext.current.params)

    redirect("search", "info.save.success")
  }

  /**
   * 删除一个或多个用户
   */
  override def remove(): View = {
    val userIds = getLongIds("user")
    val creator = loginUser
    val toBeRemoved = entityDao.find(classOf[User], userIds)
    val sb = new StringBuilder()
    var removed: User = null
    var success = 0
    var expected = toBeRemoved.size
    try {
      for (one <- toBeRemoved) {
        removed = one
        if (one != creator) { // 不能删除自己
          userService.remove(creator, one)
          success += 1
        } else {
          addFlashError("security.info.cannotRemoveSelf")
          expected -= 1
        }
      }
    } catch {
      case _: Exception => sb.append(',').append(removed.getName())
    }
    if (sb.nonEmpty) {
      sb.deleteCharAt(0)
      addFlashMessage("security.info.userRemovePartial", success, sb)
    } else if (expected == success && success > 0) {
      addFlashMessage("info.remove.success")
    }
    redirect("search")
  }

  /**
   * 禁用或激活一个或多个用户
   */
  def activate(): View = {
    val userIds = getLongIds("user")
    val isActivate = get("isActivate", "true")
    var successCnt: Int = 0
    val manager = loginUser
    var msg = "security.info.freeze.success"
    if (Strings.isNotEmpty(isActivate) && "false".equals(isActivate)) {
      successCnt = userService.enable(manager, userIds, false)
    } else {
      msg = "security.info.activate.success"
      successCnt = userService.enable(manager, userIds, true)
    }
    addFlashMessage(msg, successCnt)
    redirect("search")
  }

  protected override def getQueryBuilder: OqlBuilder[User] = {
    val domain = domainService.getDomain
    put("domain", domain)
    val q = OqlBuilder.from(classOf[User], "user")
    q.where("user.org=:org", domain.org)
    // 查询角色
    val sb = new StringBuilder()
    val params = new collection.mutable.ListBuffer[Object]
    val roleName = get("roleName", "").trim()
    if (Strings.isNotEmpty(roleName)) {
      sb.append("exists(from user.roles m where ")
      sb.append("m.role.name like :roleName and m.role.domain=:domain)")
      params += ("%" + roleName + "%")
      params += domain
    }

    //查询用户组
    val groupName = get("groupName", "").trim()
    if (Strings.isNotEmpty(groupName)) {
      sb.append("user.group.name like :groupName or exists(from user.groups m where ")
      sb.append("m.group.name like :groupName and m.group.org=:org)")
      params += ("%" + groupName + "%")
      params += domain.org
    }

    if (sb.nonEmpty) {
      val roleCondition = new Condition(sb.toString)
      roleCondition.params(params)
      q.where(roleCondition)
    }
    getBoolean("hasAvatar") foreach { hasAvatar =>
      q.where((if (hasAvatar) "" else " not ") + s"exists(from ${classOf[Avatar].getName} avatar where avatar.user=user)")
    }
    populateConditions(q)
    q.tailOrder("user.id")
    q.orderBy(get(Order.OrderStr).orNull).limit(getPageLimit)
  }

  /**
   * 保存用户信息
   */
  protected override def saveAndRedirect(user: User): View = {
    val user =
      if (getLong("user.id").isEmpty) {
        val code = get("user.code").head
        val org = domainService.getOrg
        val userQuery = OqlBuilder.from(classOf[User], "u")
        userQuery.where("u.code=:code and u.org=:org", code, org)
        entityDao.search(userQuery).headOption match {
          case Some(v) => v
          case None => populateEntity(classOf[User], "user")
        }
      } else {
        populateEntity(classOf[User], "user")
      }
    val groupIds = getAll("group.id", classOf[Int])
    val newGroups = entityDao.find(classOf[Group], groupIds)
    user.groups.clear()
    user.addGroups(newGroups)
    // check user exists
    if (!user.persisted) {
      userService.create(loginUser, user)
    } else {
      businessLogger.info(s"修改${user.name}的账户", user.id, ActionContext.current.params)
      entityDao.saveOrUpdate(user)
    }
    updatePassword(user)
    redirect("search", "info.save.success")
  }

  protected def updatePassword(user: User): Unit = {
    var password = get("password").orNull
    if (Strings.isBlank(password) && !user.persisted) {
      password = user.code
    }
    if (Strings.isNotBlank(password)) {
      password = DefaultPasswordEncoder.generate(password, null, "sha")
    }
    if (Strings.isNotBlank(password)) {
      credentialStore.updatePassword(user.code, password)
    }
  }

  protected override def editSetting(user: User): Unit = {
    put("categories", userService.getCategories())
    val domain = domainService.getDomain
    val manager = loginUser
    val roles = new collection.mutable.HashSet[Role]
    val mngMemberMap = new collection.mutable.HashMap[Role, RoleMember]
    val emsAdmin = userService.isRoot(manager)
    if (emsAdmin) {
      val roleQuery = OqlBuilder.from(classOf[Role], "r").orderBy("r.indexno")
      roleQuery.where("r.domain=:domain", domain)
      roles ++= entityDao.search(roleQuery)
      for (role <- roles)
        mngMemberMap.put(role, new RoleMember(manager, role, MemberShip.Granter, MemberShip.Manager))
    } else {
      val members = userService.getRoles(manager, MemberShip.Granter)
      for (gm <- members) {
        roles.add(gm.role)
        mngMemberMap.put(gm.role, gm)
      }
    }
    put("roles", roles)

    val memberMap = new collection.mutable.HashMap[Role, RoleMember]
    for (gm <- user.roles) {
      if gm.role.domain == domain then memberMap.put(gm.role, gm)
    }
    put("userGroups", user.groups.map(_.group).sortBy(_.indexno))
    put("groups", entityDao.findBy(classOf[Group], "org", domain.org).sortBy(_.indexno))
    put("mfaBindings", if (user.persisted) mfaCredentialService.bindings(user.code) else Seq.empty)

    put("user", user)
    put("memberMap", memberMap)
    put("mngMemberMap", mngMemberMap)
    put("departs", entityDao.findBy(classOf[Depart], "org", domain.org))
    val domainEnvs = dimensionService.getEnvs().sortBy(_.code)
    put("envs", domainEnvs)
    put("envById", domainEnvs.map(e => e.id.toString -> e).toMap)
    val profileEnvIds = loadUserProfileEnvIds(user)
    val roleChoiceEnvs = Collections.newMap[String, Seq[Env]]
    roles.foreach { role =>
      roleChoiceEnvs.put(role.id.toString, resolveRoleChoiceEnvs(role, profileEnvIds, domainEnvs))
    }
    put("roleChoiceEnvs", roleChoiceEnvs)
    val memberEnvIds = Collections.newMap[String, Seq[String]]
    memberMap.foreach { case (role, m) =>
      memberEnvIds.put(role.id.toString, m.envIdSet.map(_.toString).toSeq)
    }
    put("memberEnvIds", memberEnvIds)
  }

  @mapping(value = "reset-mfa", methods = "post")
  def resetMfa(): View = {
    val user = entityDao.get(classOf[User], getLongId("user"))
    val removed = mfaCredentialService.reset(user.code)
    businessLogger.info("解除用户的二次验证绑定", user.id,
      Map("target" -> user.code, "operator" -> Securities.user, "removed" -> removed, "at" -> Instant.now.toString))
    val message =
      if (removed) s"已解除${user.name}的二次验证绑定"
      else s"${user.name}没有二次验证绑定"
    redirect("edit", Map("id" -> user.id), message)
  }

  /** 用户在当前域下 EnvProfile 中的场景；无配置则视为不限制（与账号 profile 回退一致）。 */
  private def loadUserProfileEnvIds(user: User): Option[Set[Long]] = {
    if (!user.persisted) return None
    val ids = entityDao.search(
      OqlBuilder.from(classOf[EnvProfile], "up")
        .where("up.user=:user and up.domain=:domain", user, domainService.getDomain)
    ).map(_.env.id).toSet
    if (ids.isEmpty) None else Some(ids)
  }

  /** 可选场景 = 用户数据权限场景 ∩ 角色 envIds（任一侧空表示不限制）。 */
  private def resolveRoleChoiceEnvIds(role: Role, profileEnvIds: Option[Set[Long]], domainEnvIds: Set[Long]): Set[Long] = {
    val roleIds = role.envIdSet
    (profileEnvIds, roleIds.isEmpty) match {
      case (None, true) => domainEnvIds
      case (None, false) => roleIds
      case (Some(p), true) => p.intersect(domainEnvIds)
      case (Some(p), false) => p.intersect(roleIds)
    }
  }

  private def resolveRoleChoiceEnvs(role: Role, profileEnvIds: Option[Set[Long]], domainEnvs: Seq[Env]): Seq[Env] = {
    val allowed = resolveRoleChoiceEnvIds(role, profileEnvIds, domainEnvs.map(_.id).toSet)
    domainEnvs.filter(e => allowed.contains(e.id))
  }

  /** 有提交的具体场景 id 则保存；否则为不区分场景。仅允许数据权限与角色场景的交集。 */
  private def resolveMemberEnvIds(role: Role, profileEnvIds: Option[Set[Long]]): Set[Long] = {
    val selected = getLongIds("env" + role.id).distinct
    if (selected.isEmpty) return Set.empty
    val domainEnvIds = dimensionService.getEnvs().map(_.id).toSet
    val allowed = resolveRoleChoiceEnvIds(role, profileEnvIds, domainEnvIds)
    selected.filter(allowed.contains).toSet
  }

  override protected def configExport(context: ExportContext): Unit = {
    context.extractor = new UserPropertyExtractor(domainService.getDomain)
    super.configExport(context)
  }

  def dashboard(): View = {
    val managed = entityDao.get(classOf[User], getLongId("user"))
    userDashboardHelper.buildDashboard(managed)
    put("isRoot", SecurityContext.get.isRoot && managed.code != Securities.user)
    put("portal_url", Ems.portal)
    forward()
  }

  @mapping(value = "{id}")
  override def info(id: String): View = {
    val user = entityDao.get(classOf[User], id.toLong)
    put("user", user)
    put("envById", dimensionService.getEnvs().map(e => e.id.toString -> e).toMap)
    forward()
  }

  private def loginUser: User = {
    userService.get(Securities.user).head
  }

}
