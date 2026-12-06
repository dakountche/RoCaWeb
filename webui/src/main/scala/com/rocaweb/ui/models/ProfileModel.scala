/*******************************************************************************
 * This file is part of RoCaWeb.
 * 
 *  RoCaWeb is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 * 
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 * 
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>
 ******************************************************************************/
package com.rocaweb.ui.models

import org.apache.commons.vfs2.FileObject

import play.api.Logger
import play.api.libs.json.Json

import com.rocaweb.commons.fs.FSManager
import com.rocaweb.learning.rules.Contract
import com.rocaweb.ui.misc.SafePaths

/**
 * Registry of learned profiles.
 *
 * Profiles used to live only in memory and were lost on every restart; they
 * are now persisted as a JSON index (rule text + VFS root URL) in the working
 * directory and reloaded at startup. All state access is synchronized: the
 * registry is shared by concurrent requests and background learning jobs.
 *
 * @author Alexandre CLERISSI
 * @author Djibrilla AMADOU KOUNTCHE
 * @since 1.0.0
 */
object ProfileModel {

  private val logger: play.api.Logger = play.api.Logger(getClass)

  private var profiles: Map[String, List[Contract[_]]] = Map()
  private var storePath: String = null

  /** Binds the registry to a working directory (idempotent per directory). */
  def init(workingdir: String): Unit = synchronized {
    val path = workingdir + "/profiles.json"
    if (storePath == null || storePath != path) {
      storePath = path
      load()
    }
  }

  private def load(): Unit = {
    profiles = Map()
    val file = new java.io.File(storePath)
    if (file.exists()) {
      try {
        val json = Json.parse(scala.io.Source.fromFile(file).mkString)
        profiles = json.as[Map[String, Map[String, String]]].map { case (id, entry) =>
          id -> List(new StoredContract(entry("rootUrl"), entry("rule")))
        }
        logger.info(s"Loaded ${profiles.size} persisted profiles")
      } catch {
        case e: Exception => logger.error(s"Unable to load persisted profiles: ${e.getMessage}")
      }
    }
  }

  private def persist(): Unit = {
    if (storePath != null) {
      try {
        val entries = profiles.map { case (id, contracts) =>
          val root = contracts.head.getFileObject
          id -> Json.obj(
            "rootUrl" -> FSManager.getURL(root).toString,
            "rule" -> contracts.map(_.generateRule()).mkString)
        }
        java.nio.file.Files.write(java.nio.file.Paths.get(storePath), Json.toJson(entries).toString().getBytes("UTF-8"))
      } catch {
        case e: Exception => logger.error(s"Unable to persist profiles: ${e.getMessage}")
      }
    }
  }

  def addProfile(id: String, list: List[Contract[_]]): Unit = synchronized {
    logger.info(s"Adding $id to profiles")
    profiles += (id -> list)
    persist()
  }

  private def snapshot: Map[String, List[Contract[_]]] = synchronized(profiles)

  def getPrintedProfile(id: String): String = {
    var result: String = ""
    for (x <- snapshot(id)) {
      var tree: FileObject = x.getFileObject.getChildren()(0)
      result = FSManager.printInputDataNodeToJson(tree)
    }
    result
  }

  def getGeneratedRule(id: String): String =
    snapshot(id).map(_.generateRule()).mkString

  def getListProfile(): String = {
    val result = Json.toJson(snapshot.keySet).toString()
    logger.debug(result)
    result
  }

  def getRuleContent(id: String, path: String): String = {
    val safe = SafePaths.requireSafeRelative(path)
    var fo: FileObject = null
    for (x <- snapshot(id)) {
      fo = x.getFileObject.getChildren()(0)
    }
    logger.debug(FSManager.getURL(fo).toString())
    var file: FileObject = FSManager.resolveFromBase(fo, safe)
    logger.debug(FSManager.getURL(file).toString())
    FSManager.read(file)
  }
}

/**
 * A profile reloaded from disk: the rule text is stored verbatim and the
 * data tree is re-resolved from its VFS URL.
 */
class StoredContract(rootUrl: String, rule: String) extends Contract[Any] {
  override def generateRule(): String = rule
  override def getFileObject(): FileObject = FSManager.resolve(rootUrl)
}
