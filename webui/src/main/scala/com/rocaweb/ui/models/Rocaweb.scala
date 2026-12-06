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

import java.io.File

import org.apache.commons.vfs2.FileObject
import play.api.Logger
import play.api.libs.json.Json

import com.rocaweb.commons.fs.FSManager

/**
 * Local view over the RoCaWeb working directory.
 *
 * The former implementation forwarded some calls to a hardcoded remote
 * service (http://sein.rocaweb.com:8085) that no longer exists; every view
 * is now served from the local VFS tree.
 */
class Rocaweb(workingdir: String) {

  private val logger: play.api.Logger = play.api.Logger(getClass)

  val globaltmpfolder: FileObject = FSManager.resolve("tmp://" + workingdir)

  val globalpersistentfolder: FileObject = FSManager.resolveFile(getAbsolutepath(workingdir))

  private def clusterizedFolder: FileObject =
    FSManager.resolveFile(getAbsolutepath(workingdir + "/clusterized"))

  /** Names of the clusterized sites. */
  def getClusterized(): String = {
    val children = Option(clusterizedFolder.getChildren).getOrElse(Array.empty[FileObject])
    Json.toJson(children.filter(_.getType == org.apache.commons.vfs2.FileType.FOLDER).map(_.getName.getBaseName).toList).toString()
  }

  /** Tree view of one clusterized site. */
  def getClusterized(site: String): String = {
    val safe = com.rocaweb.ui.misc.SafePaths.requireFileName(site)
    val tree = clusterizedFolder.resolveFile(safe)
    FSManager.printInputDataNodeToJson(tree)
  }

  def getClusterized(site: String, rule: String): String = getClusterized(site)

  /** Ids of the stored profiles. */
  def getProfile(): String = ProfileModel.getListProfile()

  /** Tree view of one profile. */
  def getProfile(id: String): String = ProfileModel.getPrintedProfile(id)

  /** Content of one node of a profile rule tree. */
  def getProfile(id: String, node: String): String = ProfileModel.getRuleContent(id, node)

  /**
   * Determines the absolutes path of a File
   */
  def getAbsolutepath(path: String): String = {
    var file: File = new File(path);
    file.getAbsolutePath()
  }

}
