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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Formatters are discovered via ServiceLoader; a test-classpath registration
 * proves adding a formatter needs no switch edits.
 */
class FormatDiscoveryTest {

	@Test
	void discoversTestRegisteredFormatter() {
		Format f = Format.getFormater("dummy");
		assertTrue(f instanceof DummyFormat, "ServiceLoader registration not discovered: " + f.getClass());
		assertEquals("dummy:x", f.format("", "", "x", null));
	}

	@Test
	void historicalAliasesStillResolve() {
		assertTrue(Format.getFormater("ms") instanceof ModSecurityFormat);
		assertTrue(Format.getFormater("modsecurity") instanceof ModSecurityFormat);
		assertTrue(Format.getFormater("ro") instanceof RocawebFormat);
		assertTrue(Format.getFormater("rocaweb") instanceof RocawebFormat);
	}

	@Test
	void unknownTypesFallBackToRocaweb() {
		assertTrue(Format.getFormater("br") instanceof RocawebFormat);
		assertTrue(Format.getFormater("whatever") instanceof RocawebFormat);
	}
}
