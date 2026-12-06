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
package com.rocaweb.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.rocaweb.evaluation.EvaluationHarness.Result;

/**
 * Quality gates for the learned contract validators: with a fixed seed the
 * harness is deterministic, and every family must separate normal from
 * anomalous traffic with high precision and recall.
 */
class EvaluationHarnessTest {

	@Test
	void validatorsSeparateNormalFromAnomalous() {
		List<Result> results = new EvaluationHarness(42, 300).run();
		assertEquals(6, results.size());
		for (Result r : results) {
			assertTrue(r.recall() >= 0.95, r.family + " recall too low: " + r.recall());
			assertTrue(r.precision() >= 0.90, r.family + " precision too low: " + r.precision());
			assertTrue(r.f1() >= 0.92, r.family + " F1 too low: " + r.f1());
		}
	}

	/**
	 * Report-only comparisons: both strategies must keep normal traffic
	 * (recall), and the structural k-TSS model must be at least as precise as
	 * the positional AMAA contract on novel-combination anomalies.
	 */
	@Test
	void strategyComparisonsAreInformative() {
		List<Result> comparison = new EvaluationHarness(42, 300).comparison();
		assertEquals(4, comparison.size());
		Result ktss = comparison.get(0);
		Result amaa = comparison.get(1);
		assertTrue(ktss.recall() >= 0.95, "ktss recall too low: " + ktss.recall());
		assertTrue(amaa.recall() >= 0.95, "amaa recall too low: " + amaa.recall());
		assertTrue(ktss.precision() >= amaa.precision(),
				"k-TSS should be at least as precise as AMAA: " + ktss.precision() + " vs " + amaa.precision());
		// icd-fixed6 / icd-fd are report-only: on the mixed-shape corpus the
		// strategies trade precision against recall differently; no gate.
		assertEquals("icd-fixed6", comparison.get(2).family);
		assertEquals("icd-fd", comparison.get(3).family);
	}

	@Test
	void deterministicForFixedSeed() {
		List<Result> a = new EvaluationHarness(7, 100).run();
		List<Result> b = new EvaluationHarness(7, 100).run();
		for (int i = 0; i < a.size(); i++) {
			assertEquals(a.get(i).tp, b.get(i).tp);
			assertEquals(a.get(i).fp, b.get(i).fp);
			assertEquals(a.get(i).tn, b.get(i).tn);
			assertEquals(a.get(i).fn, b.get(i).fn);
		}
	}
}
