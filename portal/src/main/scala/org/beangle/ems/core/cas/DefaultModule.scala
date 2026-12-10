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

package org.beangle.ems.core.cas

import org.beangle.commons.cdi.{BindModule, Binder}
import org.beangle.commons.collection.Collections
import org.beangle.commons.config.Config
import org.beangle.commons.xml.Document
import org.beangle.ems.app.{Ems, EmsApp}
import org.beangle.ems.core.security.service.MfaPolicyService
import org.beangle.ems.core.security.service.impl.OAuthServiceImpl
import org.beangle.ids.cas.CasSetting
import org.beangle.ids.cas.web.helper.CasLocalEntryPoint
import org.beangle.security.authz.ProtectedAuthorizer
import org.beangle.security.realm.cas.{CasConfig, CasEntryPoint, CasPreauthFilter, DefaultTicketValidator}
import org.beangle.security.realm.ltpa.{LtpaConfig, LtpaPreauthFilter, LtpaTokenGenerator}
import org.beangle.security.realm.openid.OpenidPreauthFilter
import org.beangle.security.web.EntryPoint
import org.beangle.security.web.access.{AuthorizationFilter, DefaultAccessDeniedHandler, SecurityInterceptor}

import java.io.FileInputStream

/**
 * @author chaostone
 */
class DefaultModule extends BindModule, Config.Provider {

  private val clients = Collections.newBuffer[String]
  private var remoteCasServer: Option[String] = None
  private var remoteOpenidServer: Option[String] = None
  private var remoteLtpa: Option[LtpaConfig] = None

  override def binding(): Unit = {
    readAppFile()
    val localLogin = "/cas/login"
    val smsLogin = "/cas/sms-login"
    val authLogin = "/cas/auth"

    //1.如果有配置CAS方式的SSO
    if (remoteCasServer.isDefined) {
      bind(classOf[CasConfig]).constructor($("remote.cas.server"))
        .property("gateway", $("remote.cas.gateway"))
        .property("localLoginUri", localLogin)
      bind("security.Filter.Preauth", classOf[CasPreauthFilter])
      bind(classOf[DefaultTicketValidator])
      bind(classOf[CasEntryPoint]).property("allowSessionIdAsParameter", false).shortName()
    } else if (remoteLtpa.isDefined) {
      remoteLtpa foreach { config =>
        bind("ltpaConfig", config)
        bind("ltpaTokenGenerator", classOf[LtpaTokenGenerator]).constructor(config.key, config.usernameDns)
        bind("security.Filter.Preauth", classOf[LtpaPreauthFilter])
        // entry point
        bind("security.EntryPoint.url", classOf[CasLocalEntryPoint]).constructor(localLogin).primaryOf(classOf[EntryPoint])
      }
    } else {
      // entry point
      bind("security.EntryPoint.url", classOf[CasLocalEntryPoint]).constructor(localLogin).primaryOf(classOf[EntryPoint])
    }

    remoteOpenidServer foreach { serverUrl =>
      bind("security.Filter.OpenidPreauth", classOf[OpenidPreauthFilter]).property("serviceUrl", serverUrl)
    }

    //interceptor and filter
    bind("security.AccessDeniedHandler.default", classOf[DefaultAccessDeniedHandler])
      .constructor($("security.access.errorPage:/403.html"))

    //Cas使用
    val interceptor = bind("web.Interceptor.cas", classOf[SecurityInterceptor])
    val filters = Collections.newBuffer[Binder.Reference]
    if remoteOpenidServer.isDefined then filters.addOne(ref("security.Filter.OpenidPreauth"))
    if remoteCasServer.isDefined || remoteLtpa.isDefined then filters.addOne(ref("security.Filter.Preauth"))
    //ProtectedAuthorizer 按 action 名精确匹配（resource 为 action 名，非方法级路径），
    //故按 action 整体放行：/cas/qrcode 与 /cas/oauth 内部的登录校验/CSRF 由各 action 自行处理。
    // /cas/safety 是登录页链接的隐私安全政策页，必须匿名可达
    bind("security.Filter.authorization_cas", new AuthorizationFilter(
      new ProtectedAuthorizer(Set(localLogin, smsLogin, authLogin, "/cas/qrcode", "/cas/oauth", "/cas/safety"))))
    filters.addOne(ref("security.Filter.authorization_cas"))
    interceptor.property("filters", filters.toList)

    //业务模块使用
    bind("web.Interceptor.security", classOf[SecurityInterceptor])
      .property("filters", list(ref("security.Filter.authorization")))

    // setting
    val setting = bind("casSetting", classOf[CasSetting])
      .property("enableCaptcha", $("login.enableCaptcha"))
      .property("forceHttps", $("login.forceHttps"))
      .property("displayLoginSwitch", $("login.displayLoginSwitch:false"))
      .property("key", $("login.key"))
      .property("origin", $("login.origin"))
      .property("checkPasswordStrength", $("login.checkPasswordStrength"))
      .property("passwordReadOnly", $("login.passwordReadOnly"))
      .property("enableSmsLogin", $("login.enableSmsLogin"))
      .property("clients", List("http://localhost","http://127.0.0.1", Ems.base) ++ clients)

    remoteCasServer foreach { casServer =>
      val remoteCasServer = new CasConfig(casServer)
      setting.property("remoteLoginUrl", remoteCasServer.loginUrl)
      setting.property("remoteLogoutUrl", remoteCasServer.logoutUrl)
    }
    remoteLtpa foreach { config =>
      setting.property("remoteLoginUrl", config.loginUrl)
      setting.property("remoteLogoutUrl", config.logoutUrl)
    }
    bind(classOf[OAuthServiceImpl]).constructor(ref("redis.Factory"))
  }

  private def readAppFile(): Unit = {
    EmsApp.getAppFile foreach { file =>
      val is = new FileInputStream(file)
      val app = Document.parse(is)
      (app \\ "config" \\ "client") foreach { c =>
        clients += c("base")
      }
      //在项目的配置文件中出现remote/cas节点的情况下才配置如下信息
      (app \\ "config" \\ "remote") foreach { r =>
        (r \ "cas") foreach { e =>
          val casServer = e.get("server", null)
          remoteCasServer = Some(casServer)
        }
        (r \ "ltpa") foreach { e =>
          val server = e.get("server", null)
          val key = e.get("key", null)
          val cookieName = e.get("cookieName", null)
          val usernameDns = e.get("usernameDns", null)
          val config = LtpaConfig(server, key, cookieName, usernameDns)
          if null != server && null != key then remoteLtpa = Some(config)
        }
        (r \ "openid") foreach { e =>
          val server = e.get("server", null)
          remoteOpenidServer = Some(server)
        }
      }
      is.close()
    }
  }

  override def properties: collection.Map[String, String] = {
    val datas = Collections.newMap[String, String]
    EmsApp.getAppFile foreach { file =>
      val is = new FileInputStream(file)
      val app = Document.parse(is)
      (app \\ "ldap") foreach { e =>
        datas += ("ldap.url" -> (e \\ "url").text.trim)
        datas += ("ldap.user" -> (e \\ "user").text.trim)
        datas += ("ldap.password" -> (e \\ "password").text.trim)
        datas += ("ldap.base" -> (e \\ "base").text.trim)
        datas += ("login.passwordReadOnly" -> "true") //本系统使用DB，一般使用LDAP即为外部密码库,禁止修改
      }
      (app \\ "config" \\ "login") foreach { e =>
        datas += ("login.enableCaptcha" -> e.get("enableCaptcha", "false"))
        datas += ("login.forceHttps" -> e.get("forceHttps", "false"))
        datas += ("login.key" -> e.get("key", Ems.base))
        datas += ("login.origin" -> e.get("origin", Ems.base))
        datas += ("login.checkPasswordStrength" -> e.get("checkPasswordStrength", "true"))
        datas += ("login.enableSmsLogin" -> e.get("enableSmsLogin", "false"))
        datas += ("login.displayLoginSwitch" -> e.get("displayLoginSwitch", "true"))
        e.get("passwordReadOnly") match {
          case Some(pronly) => datas += ("login.passwordReadOnly" -> pronly)
          case None => datas.getOrElseUpdate("login.passwordReadOnly", "false")
        }
        (e \ "mfa").headOption foreach { mfa =>
          MfaConfigReader.parseMfa(mfa) match {
            case Left(error) => throw new IllegalArgumentException(s"config/login/mfa: $error")
            case Right(config) =>
              datas += ("login.mfa.enabled" -> config.enabled.toString)
              datas += ("login.mfa.required" -> config.required.toString)
              datas += ("login.mfa.methods" -> config.methods.map(_.text).toSeq.sorted.mkString(","))
          }
        }
      }

      datas.getOrElseUpdate("login.mfa.enabled", "false")
      datas.getOrElseUpdate("login.mfa.required", "false")
      datas.getOrElseUpdate("login.mfa.methods", "totp")

      if (!datas.contains("login.origin")) {
        datas += ("login.key" -> Ems.base)
        datas += ("login.origin" -> Ems.base)
      }
      //在项目的配置文件中出现remote/cas节点的情况下才配置如下信息
      (app \\ "config" \\ "remote") foreach { r =>
        (r \ "cas") foreach { e =>
          val casServer = e.get("server", null)
          val gateway = e.get("gateway", "false")
          datas += ("remote.cas.server" -> casServer)
          datas += ("remote.cas.gateway" -> gateway)
        }
      }
      is.close()
    }
    datas.toMap
  }
}
