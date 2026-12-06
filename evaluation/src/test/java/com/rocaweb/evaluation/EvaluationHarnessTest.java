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
 * harness is deterministic, and both families must separate normal from
 * anomalous traffic with high precision and recall.
 */
class EvaluationHarnessTest {

	@Test
	void validatorsSeparateNormalFromAnomalous() {
		List<Result> results = new EvaluationHarness(42, 300).run();
		assertEquals(2, results.size());
		for (Result r : results) {
			assertTrue(r.recall() >= 0.95, r.family + " recall too low: " + r.recall());
			assertTrue(r.precision() >= 0.90, r.family + " precision too low: " + r.precision());
			assertTrue(r.f1() >= 0.92, r.family + " F1 too low: " + r.f1());
		}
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
