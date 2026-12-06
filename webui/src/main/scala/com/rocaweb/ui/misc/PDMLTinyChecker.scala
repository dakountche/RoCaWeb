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

package com.rocaweb.ui.misc

import javax.xml.transform.stream.StreamSource
import javax.xml.validation.SchemaFactory

import scala.util.Try

import com.rocaweb.commons.fs.FSManager
import com.rocaweb.commons.utils.Utils

object PDMLTinyChecker {

  val xsdFile: String = FSManager.read(Utils.getAbsolutePath("conf/xsd/pdml-schema.xsd"))

  /**
   * Validates a file against the PDML XML schema.
   *
   * Security fix (roadmap Phase 2): validation failures used to be swallowed
   * and reported as success, so any uploaded file was accepted. Invalid or
   * unreadable files are now rejected.
   */
  def isPDML(xmlFile: String): Boolean = {
    val schemaLang = "http://www.w3.org/2001/XMLSchema"
    Try {
      val factory = SchemaFactory.newInstance(schemaLang)
      com.rocaweb.commons.utils.SecureXml.harden(factory)
      val schema = factory.newSchema(new StreamSource(new java.io.StringReader(xsdFile)))
      val validator = schema.newValidator()
      com.rocaweb.commons.utils.SecureXml.harden(validator)
      validator.validate(new StreamSource(xmlFile))
      true
    }.getOrElse(false)
  }

}
