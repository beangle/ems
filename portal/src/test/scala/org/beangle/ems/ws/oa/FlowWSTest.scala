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

package org.beangle.ems.ws.oa

import org.beangle.commons.json.{JsonArray, JsonObject}
import org.beangle.data.dao.EntityDao
import org.beangle.data.json.JsonAPI
import org.beangle.ems.app.oa.Flows.Payload
import org.beangle.ems.core.oa.model.*
import org.beangle.ems.core.oa.service.FlowService
import org.beangle.ems.core.user.model.User
import org.beangle.ems.ws.WsTestSupport
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers

import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.time.Instant

class FlowWSTest extends AnyFunSuite, Matchers {

  test("ignore request fields that try to include initiator or assignee openid") {
    val assignee = new User
    assignee.id = 7
    assignee.code = "approver"
    assignee.name = "Approver"
    assignee.openid = Some("openid-secret")
    assignee.password = "password-secret"

    val initiator = new User
    initiator.id = 8
    initiator.code = "starter"
    initiator.name = "Starter"
    initiator.openid = Some("initiator-openid")

    val flow = new Flow
    flow.id = 10
    flow.code = "leave"
    flow.name = "Leave"

    val task = new FlowTask
    task.id = 2
    task.name = "Approve"
    task.idx = 1
    task.assignee = Some(assignee)
    task.startAt = Instant.now
    task.dataJson = "{}"
    task.status = FlowStatus.Running

    val process = new FlowProcess
    process.id = 1
    process.flow = flow
    process.businessKey = "BK-1"
    process.startAt = Instant.now
    process.initiator = Some(initiator)
    process.status = FlowStatus.Running
    task.process = process
    process.tasks += task

    val action = new FlowWS(entityDao(process))
    action.flowService = flowService(flow)

    val params: Map[String, Any] = Map(
      "fields[flow-processes]" -> "initiator,envJson",
      "fields[flow-tasks]" -> "assignee,process",
      "fields[users]" -> "openid,password,mobile,email"
    )
    val json = WsTestSupport.withContext(params, "/api/platform/oa/flows/processes/1") {
      action.process("1")
    }

    val resource = json.get("data").get.asInstanceOf[JsonAPI.Resource]
    resource.attributes.get("businessKey") shouldBe Some("BK-1")
    resource.attributes.get("envJson") shouldBe None
    Option(resource.relationships).exists(_.contains("initiator")) shouldBe false
    Option(resource.relationships).exists(_.contains("tasks")) shouldBe true

    val included = includedResources(json)
    val users = included.filter(_.`type` == "users")
    users should not be empty
    users.foreach { user =>
      user.attributes.get("code") shouldBe Some("approver")
      user.attributes.get("openid") shouldBe None
      user.attributes.get("password") shouldBe None
    }

    val tasks = included.filter(_.`type` == "flow-tasks")
    tasks should have size 1
    Option(tasks.head.relationships).exists(_.contains("process")) shouldBe false
    included.foreach { item =>
      if (item.attributes != null) {
        item.attributes.get("openid") shouldBe None
        item.attributes.get("password") shouldBe None
      }
    }
  }

  test("ignore request fields that try to expand flow definitions and activities") {
    val flow = new Flow
    flow.id = 10
    flow.code = "leave"
    flow.name = "Leave"
    flow.envJson = "{}"
    flow.flowJson = """{"secret":"flow-secret"}"""
    flow.guardJson = """{"secret":"guard-secret"}"""

    val activity = new FlowActivity
    activity.id = 3
    activity.flow = flow
    activity.name = "Approve"
    activity.idx = 1
    activity.guard = Some("guard-secret")
    activity.assignees = Some("u1,u2")
    activity.guardComment = Some("ok")
    flow.activities += activity

    val action = new FlowWS(entityDao(null))
    action.flowService = flowService(flow)

    val params: Map[String, Any] = Map(
      "fields[flows]" -> "flowJson,guardJson,domain,profileId",
      "fields[flow-activities]" -> "flow,guard,assignees,groups,depart"
    )
    val json = WsTestSupport.withContext(params, "/api/platform/oa/flows/leave") {
      action.info("leave").asInstanceOf[JsonObject]
    }

    val data = json.get("data").get.asInstanceOf[JsonArray]
    val resource = data.head.asInstanceOf[JsonAPI.Resource]
    resource.attributes.get("name") shouldBe Some("Leave")
    resource.attributes.get("flowJson") shouldBe None
    resource.attributes.get("guardJson") shouldBe None
    Option(resource.relationships).exists(_.contains("domain")) shouldBe false

    val activities = includedResources(json).filter(_.`type` == "flow-activities")
    activities should have size 1
    activities.head.attributes.get("name") shouldBe Some("Approve")
    activities.head.attributes.get("guardComment") shouldBe Some("ok")
    activities.head.attributes.get("guard") shouldBe None
    activities.head.attributes.get("assignees") shouldBe None
    Option(activities.head.relationships).exists(_.contains("flow")) shouldBe false
  }

  private def includedResources(json: JsonObject): Seq[JsonAPI.Resource] = {
    json.get("included")
      .map(_.asInstanceOf[JsonArray].toSeq.collect { case r: JsonAPI.Resource => r })
      .getOrElse(Seq.empty)
  }

  private def entityDao(process: FlowProcess): EntityDao = {
    Proxy.newProxyInstance(
      classOf[EntityDao].getClassLoader,
      Array(classOf[EntityDao]),
      new InvocationHandler {
        override def invoke(proxy: Any, method: Method, args: Array[Any]): Any = {
          if (method.getName == "get" && args != null && args.length == 2) process
          else null
        }
      }).asInstanceOf[EntityDao]
  }

  private def flowService(flow: Flow): FlowService = new FlowService {
    override def getFlows(businessCode: String, profileId: String): Seq[Flow] = Seq(flow)
    override def getFlow(code: String): Flow = flow
    override def start(flow: Flow, businessKey: String, data: JsonObject): FlowProcess = null
    override def complete(task: FlowActiveTask, payload: Payload): FlowProcess = null
    override def cancel(process: FlowActiveProcess): Unit = ()
    override def remove(process: FlowProcess): Unit = ()
    override def back(process: FlowActiveProcess, activity: FlowActivity): Unit = ()
  }
}
