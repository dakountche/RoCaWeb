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

import java.nio.file.Paths

import com.rocaweb.ui.exceptions.MalformedParameterException

/**
 * Input validation for user-supplied file names and tree paths (roadmap
 * follow-up: path-traversal hardening of the data endpoints).
 */
object SafePaths {

  /** Accepts only plain file names (no directories, no traversal). */
  def requireFileName(name: String): String = {
    if (name == null || name.isEmpty) {
      throw new MalformedParameterException(name + " is not a valid parameter")
    }
    val base = Paths.get(name).getFileName.toString
    if (base != name) {
      throw new MalformedParameterException(name + " is not a valid parameter")
    }
    base
  }

  /** Accepts relative tree paths without parent-directory segments. */
  def requireSafeRelative(path: String): String = {
    if (path == null || path.split("/").contains("..")) {
      throw new MalformedParameterException(path + " is not a valid parameter")
    }
    path
  }
}
