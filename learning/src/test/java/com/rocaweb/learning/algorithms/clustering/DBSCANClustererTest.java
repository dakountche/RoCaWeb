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
package com.rocaweb.learning.algorithms.clustering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * ELKI DBSCAN clustering: separable groups are recovered, noise is kept as
 * singletons, and the partition always covers the input deterministically.
 */
class DBSCANClustererTest {

	private final List<String> shortWords = List.of("abc", "abd", "abe", "abf");
	private final List<String> longDigits = List.of("123456789012", "123456789013", "123456789014", "123456789015");

	private List<String> mixedInput() {
		List<String> input = new ArrayList<>(shortWords);
		input.addAll(longDigits);
		return input;
	}

	@Test
	void separableGroupsAreRecovered() {
		Set<Set<String>> clusters = new DBSCANClusterer().process(mixedInput());
		assertEquals(2, clusters.size());
		assertTrue(clusters.contains(new HashSet<>(shortWords)));
		assertTrue(clusters.contains(new HashSet<>(longDigits)));
	}

	@Test
	void noiseBecomesSingletons() {
		List<String> input = mixedInput();
		input.add("!!!!~~~~~~~~");
		Set<Set<String>> clusters = new DBSCANClusterer().process(input);
		assertEquals(3, clusters.size());
		assertTrue(clusters.contains(Set.of("!!!!~~~~~~~~")), "noise point must survive as a singleton");
	}

	@Test
	void partitionCoversEveryInput() {
		List<String> input = mixedInput();
		input.add("!!!!~~~~~~~~");
		Set<String> covered = new HashSet<>();
		for (Set<String> cluster : new DBSCANClusterer().process(input)) {
			covered.addAll(cluster);
		}
		assertEquals(new HashSet<>(input), covered);
	}

	@Test
	void tinyInputFallsBackToSingleCluster() {
		Set<Set<String>> clusters = new DBSCANClusterer().process(List.of("solo"));
		assertEquals(1, clusters.size());
		assertEquals(Set.of("solo"), clusters.iterator().next());
	}

	@Test
	void emptyInputGivesEmptyPartition() {
		assertTrue(new DBSCANClusterer().process(List.of()).isEmpty());
	}

	@Test
	void partitionIsDeterministic() {
		assertEquals(new DBSCANClusterer().process(mixedInput()), new DBSCANClusterer().process(mixedInput()));
	}

	@Test
	void largeEpsilonMergesEverything() {
		DBSCANClusterer clusterer = new DBSCANClusterer();
		clusterer.setEpsilon(10.0);
		List<String> input = mixedInput();
		input.add("!!!!~~~~~~~~");
		Set<Set<String>> clusters = clusterer.process(input);
		assertEquals(1, clusters.size());
		assertEquals(input.size(), clusters.iterator().next().size());
	}
}