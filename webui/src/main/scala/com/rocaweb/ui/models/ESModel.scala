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

import org.apache.commons.vfs2.FileObject

import com.rocaweb.commons.fs.FSManager
import com.rocaweb.commons.recording.ElasticLogSource
import com.rocaweb.commons.recording.LogSource
import com.rocaweb.ui.controllers.RocawebConfiguration

import jakarta.inject.Inject
import play.api.Logger
import scala.jdk.CollectionConverters._

/**
 * Manages the integration of Elasticsearch in RoCaWeb
 * @author Alexandre CLERICI
 * @author Djibrilla AMADOU KOUNTCHE
 */
class ESModel @Inject() (configuration: play.api.Configuration) extends RocawebConfiguration(configuration) {

  private val logger: play.api.Logger = play.api.Logger(getClass)


  /**
   * The search pattern for ModSecurity logs
   */
  val elasticpattern: String = getConfiguration("rocaweb.elastic.pattern")

  /**
   * Lists the available indexes in Elasticsearch
   */
  def listindex(): List[String] = {
    val esc: LogSource = new ElasticLogSource(elastichost, elasticport.toInt)
    val list: List[String] = esc.getIndexFromPattern(elasticpattern).asScala.toList
    esc.close()
    list
  }

  /**
   * Create a learning data set from the Elasticsearch index
   */
  def clusterizeESInputinVFS(index: String) = {

    val esc: LogSource = new ElasticLogSource(elastichost, elasticport.toInt)

    var newfold: String = "file:///" + rocaweb.getAbsolutepath(clusteringdir);

    logger.debug(s"Starting clusterizing in folder $newfold")

    // resolve() is URL-aware; resolveFile() would treat the file:/// URL as a
    // relative plain path (legacy bug: clustering wrote to a bogus directory).
    var fo: FileObject = FSManager.resolve(newfold);

    esc.parseByUrlBySite(index, fo);

    FSManager.close(fo)

    esc.close();

    logger.debug(s"Finished clusterizing $index")

  }

}
