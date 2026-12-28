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

package org.beangle.ems.ws

import jakarta.servlet.http.{HttpServletRequest, HttpServletResponse}
import org.beangle.commons.lang.ScopedContext
import org.beangle.security.context.SecurityContext
import org.beangle.webmvc.context.ActionContext

import java.io.{PrintWriter, StringWriter}
import java.lang.reflect.{InvocationHandler, Method, Proxy}
import java.util as ju
import scala.collection.mutable
import scala.jdk.CollectionConverters.*

object WsTestSupport {

  class FakeRequest(params: Map[String, String] = Map.empty, requestUri: String = "/api/platform/oa") {
    val attributes = mutable.HashMap.empty[String, Any]

    val proxy: HttpServletRequest = Proxy.newProxyInstance(
      getClass.getClassLoader,
      Array(classOf[HttpServletRequest]),
      new InvocationHandler {
        override def invoke(p: Any, m: Method, args: Array[Any]): Any = m.getName match {
          case "getHeader" => null
          case "getCookies" => null
          case "getParameter" => params.getOrElse(args(0).toString, null)
          case "getParameterValues" => params.get(args(0).toString).map(Array(_)).orNull
          case "getParameterMap" => params.map((k, v) => k -> Array(v)).asJava
          case "getParameterNames" => ju.Collections.enumeration(params.keySet.asJava)
          case "getAttribute" => attributes.getOrElse(args(0).toString, null)
          case "setAttribute" => attributes.put(args(0).toString, args(1)); null
          case "removeAttribute" => attributes.remove(args(0).toString); null
          case "getMethod" => "GET"
          case "getRequestURI" => requestUri
          case "getServletPath" => requestUri
          case "getScheme" => "http"
          case "getServerName" => "localhost"
          case "getServerPort" => Int.box(80)
          case "getQueryString" => null
          case "getCharacterEncoding" => "UTF-8"
          case "getRemoteAddr" => "127.0.0.1"
          case "getContextPath" => ""
          case _ => defaultValue(m.getReturnType)
        }
      }).asInstanceOf[HttpServletRequest]
  }

  class FakeResponse {
    val body = new StringWriter
    var status = 200
    var contentType: String = null
    val headers = mutable.HashMap.empty[String, String]

    val proxy: HttpServletResponse = Proxy.newProxyInstance(
      getClass.getClassLoader,
      Array(classOf[HttpServletResponse]),
      new InvocationHandler {
        override def invoke(p: Any, m: Method, args: Array[Any]): Any = m.getName match {
          case "getWriter" => new PrintWriter(body)
          case "setStatus" => status = args(0).asInstanceOf[Int]; null
          case "sendError" => status = args(0).asInstanceOf[Int]; null
          case "setContentType" => contentType = args(0).toString; null
          case "setHeader" => headers.put(args(0).toString, args(1).toString); null
          case "addHeader" => headers.put(args(0).toString, args(1).toString); null
          case "isCommitted" => Boolean.box(false)
          case _ => defaultValue(m.getReturnType)
        }
      }).asInstanceOf[HttpServletResponse]
  }

  def withContext[T](params: Map[String, Any], uri: String, securityContext: Option[SecurityContext] = None)(body: => T): T = {
    val request = new FakeRequest(params.collect { case (k, v) => k -> v.toString }, uri).proxy
    val response = new FakeResponse().proxy
    val context = new ActionContext(request, response, null, params, false, Nil)
    ScopedContext.runWith(ActionContext.key -> context) {
      securityContext.foreach(SecurityContext.set)
      body
    }
  }

  private def defaultValue(clazz: Class[?]): AnyRef = {
    if (clazz == classOf[Boolean]) Boolean.box(false)
    else if (clazz == classOf[Int]) Int.box(0)
    else if (clazz == classOf[Long]) Long.box(0L)
    else if (clazz == classOf[Short]) Short.box(0)
    else if (clazz == classOf[Byte]) Byte.box(0)
    else if (clazz == classOf[Char]) Char.box(0)
    else if (clazz == classOf[Float]) Float.box(0)
    else if (clazz == classOf[Double]) Double.box(0)
    else null
  }
}
