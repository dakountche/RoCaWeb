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

import jakarta.inject._
import play.api.Logger
import play.api.libs.json.Json

import com.rocaweb.ui.controllers.RocawebConfiguration

/**
 * Registry of learning jobs.
 *
 * Job state is persisted to the working directory so running/finished jobs
 * survive restarts, and all mutations are synchronized (the registry is
 * shared by concurrent requests and background job threads).
 */
class LearningModel @Inject() (configuration: play.api.Configuration) extends RocawebConfiguration(configuration) {

  private val logger: play.api.Logger = play.api.Logger(getClass)

  private val storePath: String = rocawebworkingdir + "/jobs.json"

  private var jobs: Map[String, Map[String, String]] = load()

  private var index: Int = jobs.keys.map(_.toInt).maxOption.getOrElse(0)

  private def load(): Map[String, Map[String, String]] = {
    val file = new File(storePath)
    if (file.exists()) {
      try {
        return Json.parse(scala.io.Source.fromFile(file).mkString).as[Map[String, Map[String, String]]]
      } catch {
        case e: Exception => logger.error(s"Unable to load persisted jobs: ${e.getMessage}")
      }
    }
    Map()
  }

  private def persist(): Unit = {
    try {
      java.nio.file.Files.write(java.nio.file.Paths.get(storePath), Json.toJson(jobs).toString().getBytes("UTF-8"))
    } catch {
      case e: Exception => logger.error(s"Unable to persist jobs: ${e.getMessage}")
    }
  }

  /**
   * Creates a lists of the algorithms available
   */
  def listAlgorithms(): List[File] = {
    val algorithmsconfigdir = new File("public/json")
    algorithmsconfigdir.listFiles.filter(_.isFile).toList
  }

  /**
   * Populates the jobs
   */
  def getListJob(): String = synchronized {
    Json.toJson(jobs).toString()
  }

  /**
   * Add a new Job
   */
  def addNewJob(conf: String, input: String, node: String): String = synchronized {
    index += 1
    val id = index.toString
    jobs += (id -> Map(
      "node" -> node,
      "input" -> input,
      "configuration" -> conf,
      "status" -> "running"))
    persist()
    id
  }

  def finishJob(id: String): Unit = synchronized {
    jobs.get(id) match {
      case Some(job) =>
        jobs += (id -> job.updated("status", "finish"))
        persist()
      case None => throw new Exception("Unknown Job")
    }
  }

  def failJob(id: String, message: String): Unit = synchronized {
    jobs.get(id) match {
      case Some(job) =>
        jobs += (id -> job.updated("status", "error").updated("message", message))
        persist()
      case None => logger.error(s"Unknown Job $id")
    }
  }

  def deleteJob(id: String): Unit = synchronized {
    jobs -= id
    persist()
  }

}
