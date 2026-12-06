/*******************************************************************************
 * This file is part of RoCaWeb.
 * 
 *  RoCaWeb is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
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

import jakarta.inject._
import java.io.File
import java.io.IOException
import java.nio.file.Paths
import java.text.SimpleDateFormat;
import java.util.Calendar;

import com.rocaweb.ui.misc.PDMLTinyChecker
import play.api.Logger
import org.apache.commons.vfs2.VFS;
import org.apache.commons.vfs2.FileObject;
import com.rocaweb.commons.recording.PDMLReader
import com.rocaweb.commons.fs.FSManager
import com.rocaweb.ui.controllers.RocawebConfiguration
import com.rocaweb.ui.exceptions._

/**
 * @author Alexandre CLERISSI
 * @author Djibrilla AMADOU KOUNTCHE
 */

class PDMLCrudModel @Inject() (configuration: play.api.Configuration) extends RocawebConfiguration(configuration) {

  private val logger: play.api.Logger = play.api.Logger(getClass)


  def save(content: File, filename: String) = {
    if (PDMLTinyChecker.isPDML(content.getAbsolutePath) == false) {
      logger.warn(s"Uploaded file $filename does not match pdml schema, removing file")
      content.delete()
      throw new NotPDMLException("Invalid pdml file")
    }

    // Client-supplied names may contain directories: keep only the base name.
    val safeName = com.rocaweb.ui.misc.SafePaths.requireFileName(filename)
    // DateTimeFormatter is thread-safe (SimpleDateFormat was not); HH = 24h.
    val stamp = java.time.LocalDateTime.now()
      .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HH.mm.ss.S_"))
    val newFileName = stamp + safeName

    // Files.move works across filesystems; renameTo silently failed there.
    java.nio.file.Files.move(content.toPath, new File(pdmldir + "/" + newFileName).toPath,
      java.nio.file.StandardCopyOption.REPLACE_EXISTING)

    logger.info(s"moved $filename to " + pdmldir + "/" + newFileName)
  }

  def list(): List[File] = {
    val d = new File(pdmldir)
    return d.listFiles.filter(_.isFile).toList
  }

  def get(file: String): File = {
    var f = Paths.get(file).getFileName.toString
    logger.debug(s"Getting file $file")
    if (!f.equals(file)) {
      throw new MalformedParameterException(file + " is not a valid parameter")
    }
    var res = new File(pdmldir + f)
    if (!res.exists || !res.isFile || !res.canRead) { throw new IOException(f + " does not exist") }

    return res
  }

  def clusterizeFileInputinVFS(filename: String) = {

    var newfold: String = "file:///" + rocaweb.getAbsolutepath(clusteringdir);

    logger.debug(s"Starting clusterizing in folder $newfold")

    var filein = get(filename)

    // resolve() is URL-aware; resolveFile() would treat the file:/// URL as a
    // relative plain path (legacy bug: clustering wrote to a bogus directory).
    var fo: FileObject = FSManager.resolve(newfold);

    PDMLReader.parsePostsandGetsByUrlBySiteByXPathWithSax(filein, fo);

    FSManager.close(fo)

    logger.debug(s"Finished clusterizing $filein")

  }

  def removeInput(file: String): Unit = {
    val safe = com.rocaweb.ui.misc.SafePaths.requireFileName(file)
    var fo: FileObject = rocaweb.globalpersistentfolder.resolveFile("pdml/" + safe)
    fo.delete()
    logger.info(s"removing input data $file")
  }

}
