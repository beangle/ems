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

package org.beangle.ems.portal.action.admin.oa

import jakarta.servlet.http.Part
import org.beangle.commons.activation.MediaTypes
import org.beangle.commons.collection.Collections
import org.beangle.commons.file.zip.Zipper
import org.beangle.commons.io.{Files, IOs}
import org.beangle.commons.lang.{Strings, SystemInfo}
import org.beangle.ems.app.EmsApp
import org.beangle.ems.core.config.service.DomainService
import org.beangle.ems.core.oa.model.Signature
import org.beangle.ems.core.user.model.{Depart, User}
import org.beangle.ems.core.user.service.UserService
import org.beangle.she.webmvc.RestfulAction
import org.beangle.webmvc.view.{Stream, View}

import java.io.{File, FileOutputStream, InputStream}
import java.time.{Instant, LocalDate}
import scala.compiletime.uninitialized

class SignatureAction extends RestfulAction[Signature] {

  var domainService: DomainService = uninitialized
  var userService: UserService = uninitialized

  override protected def indexSetting(): Unit = {
    super.indexSetting()
    put("categories", userService.getCategories())
    put("departs", entityDao.findBy(classOf[Depart], "org", domainService.getOrg))
  }

  override def search(): View = {
    val signatures = entityDao.search(getQueryBuilder)
    put("signatures", signatures)
    val blob = EmsApp.getBlobRepository(true)
    val paths = signatures.map { s => (s, blob.uri(s.filePath)) }.toMap
    put("paths", paths)
    forward()
  }

  override def saveAndRedirect(s: Signature): View = {
    val parts = getAll("signature_file", classOf[Part])
    if (parts.nonEmpty && parts.head.getSize > 0) {
      val exists = entityDao.findBy(classOf[Signature], "user", s.user)
      val sig = if exists.isEmpty then s else exists.head
      sig.user = entityDao.get(classOf[User], sig.user.id)
      val part = parts.head
      val ext = Strings.substringAfterLast(part.getSubmittedFileName, ".")
      upload(sig, part.getInputStream, ext)
      entityDao.saveOrUpdate(sig)
    }
    super.saveAndRedirect(s)
  }

  override protected def removeAndRedirect(entities: Seq[Signature]): View = {
    val blob = EmsApp.getBlobRepository()
    entities.foreach { sig =>
      if (Strings.isNotBlank(sig.filePath)) {
        blob.remove(sig.filePath)
      }
    }
    super.removeAndRedirect(entities)
  }

  private def upload(sig: Signature, is: InputStream, ext: String): Unit = {
    val user = sig.user
    val blob = EmsApp.getBlobRepository(true)
    if (Strings.isNotBlank(sig.filePath)) {
      blob.remove(sig.filePath)
    }
    val rs = blob.upload("/oa/signature/",
      is, user.code + "_" + LocalDate.now().toString + s".${ext}", user.code + " " + user.name)
    if (Strings.isEmpty(rs.mediaType)) {
      rs.mediaType = MediaTypes.Defaults.getOrElse(ext, MediaTypes.png).toString
    } else {
      rs.mediaType = rs.mediaType
    }
    sig.filePath = rs.filePath
    sig.mediaType = rs.mediaType
    sig.fileSize = rs.fileSize
    sig.updatedAt = Instant.now
  }

  /** 批量下载
   *
   * @return
   */
  def download(): View = {
    val signatures = entityDao.find(classOf[Signature], getLongIds("signature"))
    val blob = EmsApp.getBlobRepository(true)
    val docRoot = new File(SystemInfo.tmpDir + "/signatures" + System.currentTimeMillis())
    docRoot.mkdirs()
    val innerFiles = Collections.newBuffer[File]
    signatures foreach { sig =>
      val uri = blob.uri(sig.filePath)
      val user = sig.user
      val fileName = user.code + "_" + user.name + "." + Strings.substringAfterLast(sig.mediaType, "/")
      val localFile = new File(docRoot.getAbsolutePath + Files./ + fileName)
      IOs.copy(uri.toURL.openStream(), new FileOutputStream(localFile))
      if (localFile.exists()) innerFiles.addOne(localFile)
    }
    val zipFile = new File(SystemInfo.tmpDir + Files./ + s"签名${innerFiles.size}人.zip")
    Zipper.zip(docRoot, innerFiles, zipFile, "utf-8")
    Files.travel(docRoot, f => f.delete())
    docRoot.delete()
    Stream(zipFile).cleanup { () => zipFile.delete() }
  }
}
