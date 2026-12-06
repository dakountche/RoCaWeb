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
import com.rocaweb.learning.algorithms.statistical.AttributeLength;
import com.rocaweb.learning.data.statistical.ALengthStatistics;

public class AttributeLengthTest {

	private String[] strings = { "labcdefghijklogin", "edit_evazrtent", "delete_opqevent", "add_event", "users", "logs",
			"logout" };

	@Test
	public void learnedModelAcceptsEveryTrainingValue() {
		AttributeLength al = new AttributeLength();
		ALengthStatistics model = al.process(Lists.newArrayList(strings));
		for (String s : strings) {
			assertTrue(model.validate(s), "learned length model rejects its own training value: " + s);
		}
	}

	@Test
	public void thresholdSitsBelowTheMinimumTrainingProbability() {
		AttributeLength al = new AttributeLength();
		al.setSequences(Lists.newArrayList(strings));
		double best = al.determineTreshold();
		ALengthStatistics model = al.process(Lists.newArrayList(strings));
		assertTrue(model.getThreshold() < best,
				"threshold must stay below the minimum training probability: " + model.getThreshold() + " vs " + best);
		assertTrue(model.getThreshold() > 0);
	}

	@Test
	public void farOutLengthsAreAnomalous() {
		AttributeLength al = new AttributeLength();
		ALengthStatistics model = al.process(Lists.newArrayList(strings));
		StringBuilder far = new StringBuilder();
		for (int i = 0; i < 200; i++) {
			far.append('x');
		}
		assertFalse(model.validate(far.toString()), "200-char value accepted by a 3-16 char model");
	}

	@Test
	public void learningIsDeterministic() {
		ALengthStatistics first = new AttributeLength().process(Lists.newArrayList(strings));
		ALengthStatistics second = new AttributeLength().process(Lists.newArrayList(strings));
		assertEquals(first.toString(), second.toString());
	}
}