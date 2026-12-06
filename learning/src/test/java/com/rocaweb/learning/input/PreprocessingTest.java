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
package com.rocaweb.learning.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Clustering delegation and separator normalization (the two preprocessing
 * TODOs of the learning roadmap).
 */
class PreprocessingTest {

	@TempDir
	Path dir;

	private final List<String> separable = List.of("abc", "abd", "abe", "123456789012", "123456789013",
			"123456789014");

	@Test
	void createClusterPartitionsTheInput() {
		Set<Set<String>> clusters = new Preprocessing().createCluster(separable);
		assertEquals(2, clusters.size());
	}

	@Test
	void createClusterReadsTheFile() throws Exception {
		Path file = dir.resolve("values");
		Files.write(file, separable);
		Set<Set<String>> clusters = new Preprocessing().createCluster(file.toString());
		assertEquals(2, clusters.size());
	}

	@Test
	void mixedSeparatorsAreUnified() {
		List<String> normalized = new Preprocessing().normalizeSeparators(List.of("a-b", "a_b", "a_b"));
		assertEquals(List.of("a_b", "a_b", "a_b"), normalized);
	}

	@Test
	void singleSeparatorIsLeftAlone() {
		List<String> input = List.of("a-b", "c-d");
		assertEquals(input, new Preprocessing().normalizeSeparators(input));
	}

	@Test
	void alphanumericInputIsLeftAlone() {
		List<String> input = List.of("abc", "def123");
		assertEquals(input, new Preprocessing().normalizeSeparators(input));
	}

	@Test
	void separatorTieIsDeterministic() {
		// '-' (45) wins over '_' (95) when counts are equal
		List<String> normalized = new Preprocessing().normalizeSeparators(List.of("a-b_c"));
		assertEquals(List.of("a-b-c"), normalized);
		assertEquals(normalized, new Preprocessing().normalizeSeparators(List.of("a-b_c")));
	}

	@Test
	void normalizationPreservesLength() {
		List<String> input = List.of("a-b_c", "x-y_z");
		List<String> normalized = new Preprocessing().normalizeSeparators(input);
		for (int i = 0; i < input.size(); i++) {
			assertEquals(input.get(i).length(), normalized.get(i).length());
		}
		assertTrue(normalized.get(0).chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '-'));
	}

	@Test
	void structuralSeparatorsArePreserved() {
		// '@' and '.' carry meaning (emails): they must never be unified
		List<String> input = List.of("alice@example.com", "bob@example.com", "carol_mail@example.com");
		assertEquals(input, new Preprocessing().normalizeSeparators(input));
	}

	@Test
	void customSeparatorClassIsHonored() {
		List<String> normalized = new Preprocessing().normalizeSeparators(List.of("a.b", "a_b", "a_b"),
				java.util.Set.of('.', '_'));
		assertEquals(List.of("a_b", "a_b", "a_b"), normalized);
	}
}