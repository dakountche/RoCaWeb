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
package com.rocaweb.learning.rules.format;

import com.rocaweb.learning.rules.Contract;

/** Test-only formatter registered via META-INF/services (test classpath). */
public class DummyFormat extends Format {

	@Override
	public String[] aliases() {
		return new String[] { "dummy" };
	}

	@Override
	public String format(String learningPathName, String currentFile, String rule, Contract contract) {
		return "dummy:" + rule;
	}
}
