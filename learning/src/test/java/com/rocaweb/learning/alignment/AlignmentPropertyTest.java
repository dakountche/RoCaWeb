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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA;
import com.rocaweb.learning.algorithms.alignment.pair.NeedlemanWunsch;
import com.rocaweb.learning.parameters.AlignmentAParameters;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;

/**
 * Property-based alignment invariants (roadmap follow-up). Seeded generative
 * tests: hundreds of random inputs per property, deterministic across runs,
 * no extra dependency. Properties are the contract every alignment must
 * satisfy regardless of the scoring parameters:
 *
 * <ul>
 * <li>aligned rows have equal length;</li>
 * <li>removing gap characters recovers the original sequences;</li>
 * <li>the reported score equals an independent column-by-column
 * recomputation;</li>
 * <li>alignment score is symmetric and deterministic;</li>
 * <li>a sequence aligned with itself needs no gaps;</li>
 * <li>AMAA covers every distinct input sequence.</li>
 * </ul>
 */
class AlignmentPropertyTest {

	private static final char GAP = '\u00a4';
	private static final String ALPHABET = "abc";
	private static final int CASES = 200;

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

	private String randomWord(Random random, int maxLen) {
		int len = random.nextInt(maxLen + 1);
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
		}
		return sb.toString();
	}

	private String stripGaps(String aligned) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < aligned.length(); i++) {
			if (aligned.charAt(i) != GAP) {
				sb.append(aligned.charAt(i));
			}
		}
		return sb.toString();
	}

	/** Independent score: match/mismatch per column, penalty per gap. */
	private double recomputeScore(String a, String b, double match, double mismatch, double penalty) {
		double score = 0;
		for (int i = 0; i < a.length(); i++) {
			char x = a.charAt(i);
			char y = b.charAt(i);
			if (x == GAP || y == GAP) {
				score += penalty;
			} else if (x == y) {
				score += match;
			} else {
				score += mismatch;
			}
		}
		return score;
	}

	@Test
	void needlemanWuschInvariants() {
		double match = 1, mismatch = -1, penalty = -2;
		Random random = new Random(42);
		for (int i = 0; i < CASES; i++) {
			String a = randomWord(random, 10);
			String b = randomWord(random, 10);
			NeedlemanWunsch nw = newNW(match, mismatch, penalty);
			List<String> alignment = nw.align(a, b);
			assertEquals(2, alignment.size());
			String x = alignment.get(0);
			String y = alignment.get(1);
			assertEquals(x.length(), y.length(), "rows must have equal length: " + a + " / " + b);
			assertEquals(a, stripGaps(x), "gap removal must recover the first input: " + a + " / " + b);
			assertEquals(b, stripGaps(y), "gap removal must recover the second input: " + a + " / " + b);
			double expected = recomputeScore(x, y, match, mismatch, penalty);
			assertEquals(expected, nw.getScore(x, y), 1e-9, "score recomputation: " + a + " / " + b);
		}
	}

	@Test
	void alignmentScoreIsSymmetric() {
		Random random = new Random(7);
		for (int i = 0; i < CASES; i++) {
			String a = randomWord(random, 9);
			String b = randomWord(random, 9);
			double forward = newNW(1, -1, -2).getScore(newNW(1, -1, -2).align(a, b).get(0),
					newNW(1, -1, -2).align(a, b).get(1));
			List<String> backward = newNW(1, -1, -2).align(b, a);
			double reverse = newNW(1, -1, -2).getScore(backward.get(0), backward.get(1));
			assertEquals(forward, reverse, 1e-9, "symmetry: " + a + " / " + b);
		}
	}

	@Test
	void alignmentIsDeterministic() {
		Random random = new Random(3);
		for (int i = 0; i < CASES; i++) {
			String a = randomWord(random, 9);
			String b = randomWord(random, 9);
			assertEquals(newNW(1, -1, -2).align(a, b), newNW(1, -1, -2).align(a, b), a + " / " + b);
		}
	}

	@Test
	void selfAlignmentNeedsNoGaps() {
		Random random = new Random(11);
		for (int i = 0; i < CASES; i++) {
			String a = randomWord(random, 12);
			List<String> alignment = newNW(1, -1, -2).align(a, a);
			assertEquals(a, alignment.get(0), "self alignment must be gap-free: " + a);
			assertEquals(a, alignment.get(1), "self alignment must be gap-free: " + a);
		}
	}

	@Test
	void invariantsHoldAcrossScoringParameters() {
		Random random = new Random(19);
		double[][] scorings = { { 2, -1, -1 }, { 1, 0, -1 }, { 1, -2, -3 }, { 3, -3, -1 } };
		for (double[] s : scorings) {
			for (int i = 0; i < 50; i++) {
				String a = randomWord(random, 8);
				String b = randomWord(random, 8);
				NeedlemanWunsch nw = newNW(s[0], s[1], s[2]);
				List<String> alignment = nw.align(a, b);
				String x = alignment.get(0);
				String y = alignment.get(1);
				assertEquals(x.length(), y.length());
				assertEquals(a, stripGaps(x));
				assertEquals(b, stripGaps(y));
				assertEquals(recomputeScore(x, y, s[0], s[1], s[2]), nw.getScore(x, y), 1e-9);
			}
		}
	}

	private AMAA newAMAA() {
		NeedlemanWunsch nw = newNW(1, -1, -2);
		MultipleAlignmentParameters mp = new MultipleAlignmentParameters();
		mp.setPairAlignmentAlgorithm(nw);
		return new AMAA(nw, mp);
	}

	@Test
	void amaaCoversEveryDistinctInput() {
		Random random = new Random(23);
		for (int i = 0; i < 60; i++) {
			int n = 2 + random.nextInt(4);
			List<String> sequences = new ArrayList<>();
			for (int j = 0; j < n; j++) {
				sequences.add(randomWord(random, 7));
			}
			Set<String> aligned = newAMAA().process(new ArrayList<>(sequences));
			Set<String> recovered = new HashSet<>();
			int width = -1;
			for (String row : aligned) {
				if (width == -1) {
					width = row.length();
				}
				assertEquals(width, row.length(), "AMAA rows must have equal length: " + sequences);
				recovered.add(stripGaps(row));
			}
			for (String s : new HashSet<>(sequences)) {
				assertTrue(recovered.contains(s), "AMAA lost input " + s + " from " + sequences);
			}
		}
	}

	@Test
	void amaaIsDeterministic() {
		Random random = new Random(29);
		for (int i = 0; i < 40; i++) {
			int n = 2 + random.nextInt(4);
			List<String> sequences = new ArrayList<>();
			for (int j = 0; j < n; j++) {
				sequences.add(randomWord(random, 7));
			}
			assertEquals(newAMAA().process(new ArrayList<>(sequences)),
					newAMAA().process(new ArrayList<>(sequences)), sequences.toString());
		}
	}
}