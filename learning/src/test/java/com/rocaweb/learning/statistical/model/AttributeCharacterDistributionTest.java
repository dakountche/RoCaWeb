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
package com.rocaweb.learning.statistical.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.common.collect.Lists;
import com.rocaweb.learning.algorithms.statistical.AttributeCharacterDistribution;
import com.rocaweb.learning.data.statistical.CharacterDistribution;
import com.rocaweb.learning.exceptions.CharacterDistribitonSizeException;

/**
 * Real assertions for the idealised character distribution model (replaces
 * the print-only "make the tests pass" cases).
 */
public class AttributeCharacterDistributionTest {

	private String[] strings = { "labcdefghijklogin", "edit_evazrtent", "delete_opqevent", "add_event", "users", "logs",
			"logout" };

	private AttributeCharacterDistribution acd = new AttributeCharacterDistribution(Lists.newArrayList(strings));

	@Test
	public void theSizeOfTheBinsShouldBeTheSame() {
		assertEquals(6, acd.getIcd().getBins().length);
		assertEquals(6, acd.getIcd().getBins(CharacterDistribution.createFrequency("anyvalue"), 1).length);
		assertEquals(6, acd.getIcd().getBins(CharacterDistribution.createFrequency("a"), 1).length);
	}

	@Test
	public void binsAreProportions() {
		double sum = 0;
		for (double b : acd.getIcd().getBins()) {
			assertTrue(b >= 0, "bins must be non-negative");
			sum += b;
		}
		assertEquals(1.0, sum, 1e-6);
	}

	@Test
	public void kruegelTestModelReturnsAProbability() throws CharacterDistribitonSizeException {
		double p = acd.getIcd().kruegelEtAlTestModel("logoazertiopmqutzpasuvmntk");
		assertTrue(p >= 0.0 && p <= 1.0, "p-value out of range: " + p);
	}

	@Test
	public void trainingSequencesAreNormal() {
		for (String s : strings) {
			assertTrue(acd.getIcd().validate(s), "training sequence rejected: " + s);
		}
	}

	@Test
	public void skewedSequencesAreAnomalous() {
		assertFalse(acd.getIcd().validate("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"));
		assertFalse(acd.getIcd().validate("aaaaaaaaaaaaaaaaaaaaaaaaaaaaabbbbb"));
	}

	@Test
	public void thresholdIsConfigurable() {
		// The algorithm-level threshold is computed (min p-value over the
		// training set); the configurable one lives on the ICD instance.
		double computed = acd.getTreshold();
		assertTrue(computed > 0 && computed <= 1);
		com.rocaweb.learning.data.statistical.IdealisedCharacterDistribution icd = acd.getIcd();
		icd.setTreshold(0.01);
		assertEquals(0.01, icd.getTreshold(), 1e-9);
	}

	@Test
	public void icdSerializesSixBins() {
		String s = acd.getIcd().toString();
		for (int i = 0; i < 6; i++) {
			assertTrue(s.contains("icd" + i + "="), "missing bin " + i + " in " + s);
		}
	}
}
