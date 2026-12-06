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
package com.rocaweb.learning.alignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA;
import com.rocaweb.learning.algorithms.alignment.pair.ContigousSubstringReward;
import com.rocaweb.learning.algorithms.alignment.pair.NeedlemanWunsch;
import com.rocaweb.learning.algorithms.alignment.pair.SmithWaterman;
import com.rocaweb.learning.parameters.AlignmentAParameters;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;
import com.rocaweb.learning.utils.LearningUtils;

/**
 * Regression tests for the batch-6a alignment fixes: gap-column stripping,
 * DP-only selection consistency (incl. fractional scores), instance reuse
 * (stale caches), input immutability, and AMAA dedup/empty-input behavior.
 */
class AlignmentRegressionTest {

	private static final char GAP = '\u00a4';

	private NeedlemanWunsch newNW(double match, double mismatch, double penalty) {
		NeedlemanWunsch nw = new NeedlemanWunsch();
		AlignmentAParameters p = new AlignmentAParameters();
		p.setMatch(match);
		p.setMismatch(mismatch);
		p.setPenalty(penalty);
		nw.setParameters(p);
		nw.setGapCharacter(GAP);
		return nw;
	}

	private AMAA newAMAA(NeedlemanWunsch nw) {
		MultipleAlignmentParameters mp = new MultipleAlignmentParameters();
		mp.setPairAlignmentAlgorithm(nw);
		return new AMAA(nw, mp);
	}

	@Test
	void consecutiveAllGapColumnsAreAllRemoved() {
		// the old loop skipped every second consecutive gap column
		Set<String> rows = new LinkedHashSet<>(List.of(GAP + "" + GAP + GAP + "x", GAP + "" + GAP + GAP + "y"));
		Set<String> stripped = LearningUtils.stripAllGapColumns(rows, GAP);
		assertEquals(Set.of("x", "y"), stripped);
	}

	@Test
	void stripAllGapColumnsKeepsMixedColumns() {
		Set<String> rows = new LinkedHashSet<>(List.of(GAP + "a", "b" + GAP));
		assertEquals(rows, LearningUtils.stripAllGapColumns(rows, GAP));
		assertTrue(LearningUtils.stripAllGapColumns(Set.of(), GAP).isEmpty());
	}

	@Test
	void dpOnlyScoreMatchesTracebackScore() {
		Random random = new Random(42);
		// integer AND fractional scorings: the epsilon traceback must follow
		// an optimal path, so its score equals the DP bottom-right cell
		double[][] scorings = { { 1, -1, -2 }, { 1.0, -0.7, -1.3 }, { 2.5, -1.1, -0.9 } };
		for (double[] s : scorings) {
			for (int i = 0; i < 100; i++) {
				String a = word(random, 1 + random.nextInt(10));
				String b = word(random, 1 + random.nextInt(10));
				NeedlemanWunsch nw = newNW(s[0], s[1], s[2]);
				double dp = nw.alignmentScore(a, b);
				List<String> aligned = nw.align(a, b);
				double traced = nw.getScore(aligned.get(0), aligned.get(1));
				assertEquals(dp, traced, 1e-6, "scoring " + java.util.Arrays.toString(s) + " a=" + a + " b=" + b);
			}
		}
	}

	@Test
	void fractionalScoresWithSpecialCharsStayOptimal() {
		Random random = new Random(9);
		for (int i = 0; i < 100; i++) {
			NeedlemanWunsch nw = newNW(1.0, -0.7, -1.3);
			nw.getParameters().setSimilarityFactor(0.3);
			nw.getParameters().getSpecialChars().add('a');
			String a = word(random, 1 + random.nextInt(10));
			String b = word(random, 1 + random.nextInt(10));
			double dp = nw.alignmentScore(a, b);
			List<String> aligned = nw.align(a, b);
			assertEquals(dp, nw.getScore(aligned.get(0), aligned.get(1)), 1e-6, a + " / " + b);
		}
	}

	@Test
	void smithWatermanInstanceReuseDoesNotLeakThePreviousPair() {
		SmithWaterman sw = new SmithWaterman();
		AlignmentAParameters p = new AlignmentAParameters();
		sw.setParameters(p);
		sw.setGapCharacter(GAP);
		List<String> first = sw.align("aaaaabbbbb", "bbbbb");
		List<String> second = sw.align("xxxxx", "yyyyy");
		SmithWaterman fresh = new SmithWaterman();
		AlignmentAParameters p2 = new AlignmentAParameters();
		fresh.setParameters(p2);
		fresh.setGapCharacter(GAP);
		assertEquals(fresh.align("xxxxx", "yyyyy"), second, "reused SW instance must not reuse the stale matrix");
		assertEquals(2, first.size());
	}

	@Test
	void csrInstanceReuseDoesNotLeakTheContiguityMatrix() {
		ContigousSubstringReward csr = new ContigousSubstringReward();
		AlignmentAParameters p = new AlignmentAParameters();
		csr.setParameters(p);
		csr.setGapCharacter(GAP);
		csr.align("abcabc", "abcabc");
		List<String> second = csr.align("xyzxyz", "xyzwyz");
		ContigousSubstringReward fresh = new ContigousSubstringReward();
		AlignmentAParameters p2 = new AlignmentAParameters();
		fresh.setParameters(p2);
		fresh.setGapCharacter(GAP);
		assertEquals(fresh.align("xyzxyz", "xyzwyz"), second, "reused CSR must rebuild the contiguity matrix");
	}

	@Test
	void alignToLongestDoesNotMutateTheInput() {
		NeedlemanWunsch nw = newNW(1, -1, -2);
		List<String> input = new ArrayList<>(List.of("a", "longer", "bb"));
		nw.alignAllTheSequencesToTheLongest(input);
		assertEquals(List.of("a", "longer", "bb"), input);
	}

	@Test
	void unknownFunctionNameThrows() {
		NeedlemanWunsch nw = newNW(1, -1, -2);
		nw.getParameters().setFunctionName("bogus");
		assertThrows(IllegalArgumentException.class, () -> nw.process(List.of("a", "b")));
	}

	@Test
	void seededRandomPairingIsReproducible() {
		NeedlemanWunsch nw = newNW(1, -1, -2);
		List<String> input = List.of("abc", "abd", "abe", "abf");
		assertEquals(nw.alignRandomlyAllThePairOfSequence(input, 42).size(),
				nw.alignRandomlyAllThePairOfSequence(input, 42).size());
		assertEquals(6, nw.alignRandomlyAllThePairOfSequence(input, 42).size());
	}

	@Test
	void amaaEmptyInputGivesEmptyOutput() {
		assertTrue(newAMAA(newNW(1, -1, -2)).process(List.of()).isEmpty());
	}

	@Test
	void amaaDedupDoesNotChangeTheResult() {
		Random random = new Random(5);
		List<String> unique = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			unique.add(word(random, 3 + random.nextInt(5)));
		}
		List<String> withDuplicates = new ArrayList<>(unique);
		withDuplicates.addAll(unique);
		withDuplicates.add(unique.get(0));
		Set<String> a = newAMAA(newNW(1, -1, -2)).process(new ArrayList<>(withDuplicates));
		Set<String> b = newAMAA(newNW(1, -1, -2)).process(new ArrayList<>(unique));
		assertEquals(b, a);
	}

	@Test
	void amaaOutputHasNoAllGapColumns() {
		Random random = new Random(17);
		for (int t = 0; t < 20; t++) {
			List<String> input = new ArrayList<>();
			for (int i = 0; i < 5; i++) {
				input.add(word(random, 1 + random.nextInt(8)));
			}
			Set<String> aligned = newAMAA(newNW(1, -1, -2)).process(input);
			if (aligned.isEmpty()) {
				continue;
			}
			int width = aligned.iterator().next().length();
			for (int c = 0; c < width; c++) {
				boolean allGap = true;
				for (String row : aligned) {
					if (row.charAt(c) != GAP) {
						allGap = false;
						break;
					}
				}
				assertTrue(!allGap, "all-gap column survived in " + aligned);
			}
		}
	}

	@Test
	void parallelScoringMatchesSequential() {
		Random random = new Random(31);
		String[] alphabets = { "abc", "abcdefghijklmnopqrstuvwxyz0123456789" };
		for (String alphabet : alphabets) {
			for (int t = 0; t < 3; t++) {
				List<String> input = new ArrayList<>();
				for (int i = 0; i < 40; i++) {
					StringBuilder sb = new StringBuilder();
					int len = 4 + random.nextInt(8);
					for (int j = 0; j < len; j++) {
						sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
					}
					input.add(sb.toString());
				}
				Set<String> sequential = newAMAA(newNW(1, -1, -2)).process(new ArrayList<>(input));
				NeedlemanWunsch nw = newNW(1, -1, -2);
				MultipleAlignmentParameters mp = new MultipleAlignmentParameters();
				mp.setPairAlignmentAlgorithm(nw);
				mp.setParallelism(4);
				Set<String> parallel = new AMAA(nw, mp).process(new ArrayList<>(input));
				assertEquals(sequential, parallel, "parallel scoring must not change the alignment");
			}
		}
	}

	private String word(Random random, int len) {
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append("abc".charAt(random.nextInt(3)));
		}
		return sb.toString();
	}
}