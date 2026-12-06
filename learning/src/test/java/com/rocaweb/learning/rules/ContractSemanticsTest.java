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
package com.rocaweb.learning.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.algorithms.grammatical.TokenFinder;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;

/**
 * Batch-6b contract semantics: Tokens validates membership like the Go
 * operator, unsupported contracts refuse explicitly, null configs are safe.
 */
class ContractSemanticsTest {

	@Test
	void tokensValidateCaseInsensitiveMembership() {
		TokenFinder finder = new TokenFinder();
		Tokens tokens = new Tokens(finder);
		List<String> learned = List.of("login", "logout", "users");
		assertTrue(tokens.validate("login", learned));
		assertTrue(tokens.validate("LoGiN", learned), "the Go operator folds case");
		assertFalse(tokens.validate("admin", learned));
		assertFalse(tokens.validate(null, learned));
		assertFalse(tokens.validate("login", null));
	}

	@Test
	void unsupportedContractRefusesExplicitly() {
		// RawContract has no single-value semantics: it must throw, not
		// silently classify everything as anomalous
		RawContract raw = new RawContract(null);
		assertThrows(UnsupportedOperationException.class, () -> raw.validate("x", null));
	}

	@Test
	void nullConfigKeepsDefaults() {
		// previously NPE'd in FilenameUtils.getExtension(null).equals(...)
		MultipleAlignmentParameters p = new MultipleAlignmentParameters(null);
		assertNotNull(p);
	}
}