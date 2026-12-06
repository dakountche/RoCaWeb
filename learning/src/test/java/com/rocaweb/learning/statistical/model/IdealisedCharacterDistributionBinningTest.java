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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.algorithms.statistical.AttributeCharacterDistribution;
import com.rocaweb.learning.data.statistical.IdealisedCharacterDistribution;

/**
 * Freedman-Diaconis binning: selectable, proportion-preserving, with a
 * documented fallback to the historical fixed 6-bin Kruegel model.
 */
class IdealisedCharacterDistributionBinningTest {

	/** Varied-shape training data so the FD width is non-degenerate. */
	private List<String> variedTraining() {
		Random random = new Random(42);
		List<String> training = new ArrayList<>();
		for (int i = 0; i < 60; i++) {
			int len = 12 + random.nextInt(16);
			StringBuilder sb = new StringBuilder(len);
			for (int j = 0; j < len; j++) {
				sb.append((char) ('a' + random.nextInt(12)));
			}
			training.add(sb.toString());
		}
		return training;
	}

	@Test
	void defaultIsFixed6() {
		IdealisedCharacterDistribution icd = new IdealisedCharacterDistribution(variedTraining());
		assertEquals("fixed6", icd.getBinning());
		assertEquals(6, icd.getBins().length);
	}

	@Test
	void fdBinsArePositiveProportions() {
		IdealisedCharacterDistribution icd = new IdealisedCharacterDistribution(variedTraining());
		icd.setBinning("fd");
		double[] bins = icd.getBins();
		assertTrue(bins.length >= 1 && bins.length <= 64, "bin count out of range: " + bins.length);
		double sum = 0;
		for (double b : bins) {
			assertTrue(b > 0, "empty bin without epsilon guard");
			sum += b;
		}
		assertEquals(1.0, sum, 1e-6);
	}

	@Test
	void fdFallsBackOnFlatDistribution() {
		List<String> flat = List.of("abcdef", "abcdef", "abcdef", "abcdef");
		IdealisedCharacterDistribution fd = new IdealisedCharacterDistribution(flat);
		fd.setBinning("fd");
		IdealisedCharacterDistribution fixed = new IdealisedCharacterDistribution(flat);
		// zero IQR: FD degenerates and must reproduce the fixed6 bins exactly
		assertArrayEquals(fixed.getBins(), fd.getBins());
		assertEquals(6, fd.getBins().length);
	}

	@Test
	void fdRejectsSkewedValues() {
		IdealisedCharacterDistribution icd = new IdealisedCharacterDistribution(variedTraining());
		icd.setBinning("fd");
		icd.setTreshold(0.05);
		assertFalse(icd.validate("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"));
		assertFalse(icd.validate("aaaaaaaaaaaaaaaaaaaaaaaaaaaaabbbbb"));
	}

	@Test
	void unknownBinningFallsBackToFixed6() {
		IdealisedCharacterDistribution icd = new IdealisedCharacterDistribution(variedTraining());
		icd.setBinning("wat");
		assertEquals("fixed6", icd.getBinning());
		assertEquals(6, icd.getBins().length);
	}

	@Test
	void fdSerializesEveryBin() {
		IdealisedCharacterDistribution icd = new IdealisedCharacterDistribution(variedTraining());
		icd.setBinning("fd");
		String s = icd.toString();
		for (int i = 0; i < icd.getBins().length; i++) {
			assertTrue(s.contains("icd" + i + "="), "missing bin " + i + " in " + s);
		}
	}

	@Test
	void algorithmPassesBinningToTheModel() {
		AttributeCharacterDistribution acd = new AttributeCharacterDistribution(variedTraining());
		assertEquals("fixed6", acd.getIcd().getBinning());
		acd.setBinning("fd");
		assertEquals("fd", acd.getIcd().getBinning());
	}

	private static void assertArrayEquals(double[] expected, double[] actual) {
		assertEquals(expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertEquals(expected[i], actual[i], 1e-9, "bin " + i);
		}
	}
}