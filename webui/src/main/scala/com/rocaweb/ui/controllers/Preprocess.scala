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
package com.rocaweb.ui.controllers

import scala.concurrent.Future

import jakarta.inject._
import java.io.File
import com.rocaweb.ui.models.PreprocessedDataModel
import com.rocaweb.ui.models.TreeViews
import play.api.mvc._
import play.api.libs.json._
import play.api.Logger
import com.rocaweb.ui.models.PreprocessedDataModel

/**
 * @author Alexandre CLERISSI
 * @author Djibrilla AMADOU KOUNTCHE
 */
class Preprocess @Inject() (cc: ControllerComponents, config: play.api.Configuration, env: play.api.Environment, lifecycle: play.api.inject.ApplicationLifecycle) extends RocawebController(cc, config, env, lifecycle) {

  private val logger: play.api.Logger = play.api.Logger(getClass)


  def index(idwww: String, rule: String) = Action.async { (request: Request[AnyContent]) =>
    Future {
    val path = request.path
    // logger.info("Trying to fetch: " + path + " with params id: [" + idwww + "] and rule: [" + rule.toString + "]")

    logger.info("Clusterization in progress:" + idwww + ":" + rule);
    try {
      (idwww, rule) match {
        case (null, null) => Ok(Json.parse(rocaweb.getClusterized())).as(JSON)
        case (s, null) => Ok(Json.parse(rocaweb.getClusterized(idwww))).as(JSON)
        case (s, a) => Ok(Json.parse(rocaweb.getClusterized(idwww, rule))).as(JSON)

      }
    } catch {
      case e @ (_: java.net.MalformedURLException | _: java.io.FileNotFoundException) =>
        logger.error(e.toString + ":" + e.getMessage); NotFound(Json.toJson("Bad URI given")).as(JSON)
      case e: java.net.UnknownHostException =>
        logger.error("Unable to call ares"); InternalServerError(Json.toJson(e.getMessage + " not reachable")).as(JSON)
      case e: Throwable => logger.error(e.toString + ":" + e.getMessage); InternalServerError(Json.toJson(e.toString + ":" + e.getMessage)).as(JSON)
    }
  }(blockingEc)
  }

  def list = Action.async {
    Future {

    val files = preprocesseddatamodel.list().map(_.getName)

    Ok(Json.toJson((0 until files.length).map(_.toString).zip(files).toMap)).as(JSON)
  }(blockingEc)
  }

  def get(name: String, rule: String) = Action.async {
    Future {
    try {

      Ok(treeviews.getInputDataTreeView("test")).as("application/octet-stream")
    } catch {
      case e: Throwable => logger.error(e.getMessage); NotFound(e.getMessage)
    }
  }(blockingEc)
  }

  def setTree = Action.async { (request: Request[AnyContent]) =>
    Future {

    val filename: String = getFromRequestBody(request, "file")

    logger.info(s"Clusterizing input data $filename")

    treeviews.importNewTreeView(filename)
    Ok(Json.toJson(true)).as(JSON)

  }(blockingEc)
  }

  def getNode = Action.async { (request: Request[AnyContent]) =>
    Future {

    val path: String = getFromRequestBody(request, "node")

    logger.info(s"Getting node $path")

    val result: String = treeviews.getNodeContent(path)
    Ok(Json.toJson(result)).as(JSON)

  }(blockingEc)
  }

  def saveNode = Action { (request: Request[AnyContent]) =>
    val body = request.body
    // val path :String = body.get("node").get(0)

    logger.info("Saving Node")

    //var result :String= TreeViews.getNodeContent(path)
    Ok(Json.toJson("OK")).as(JSON)

  }

  def removePreprocessed = Action.async { (request: Request[AnyContent]) =>
    Future {

    val file: String = getFromRequestBody(request, "file")

    logger.info("Removing preprocessed data")
    preprocesseddatamodel.removePreprocessed(file)
    Ok(Json.toJson("OK")).as(JSON)

  }(blockingEc)
  }

}
