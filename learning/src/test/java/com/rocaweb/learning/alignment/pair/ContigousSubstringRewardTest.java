/*******************************************************************************
 * This file is part of RoCaWeb.
 * 
 *  RoCaWeb is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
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
/**
 * 
 */
package com.rocaweb.learning.alignment.pair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;

import com.rocaweb.learning.algorithms.alignment.pair.ContigousSubstringReward;
import com.rocaweb.learning.data.alignment.ExtendedCharSequence;

/**
 * @author Amadou Kountché Djibrilla
 *
 */
public class ContigousSubstringRewardTest extends GlobalAlignmentTest {

	public ContigousSubstringReward getAlgorithm() {
		if (nw == null) {
			nw = new ContigousSubstringReward("src/test/resources/json/csr.json");
		}
		return (ContigousSubstringReward) nw;
	}

	public Pair<String, String> getResult() {
		if (result == null) {
			// With csr.json parameters (match 0.5, mismatch 0, penalty -1) gaps
			// can never pay: the optimal global alignment is ungapped. The old
			// gapped constants predated the current scoring and were not
			// optimal under these parameters (see UPGRADE.md, group 2).
			result = Pair.of("oxnxexzxtwox", "ytwoyoynyeyz");
		}
		return result;
	}

	public double getScore() {
		return 0.0;
	}

	public Pair<String, String> getPair() {
		if (pair == null) {
			pair = Pair.of("oxnxexzxtwox", "ytwoyoynyeyz");
		}
		return pair;
	}

	@Test
	public void testMatch() {
		assertEquals(this.getAlgorithm().getMatch(), 0.5, 0.0001);
	}

	@Test
	public void testMismaatch() {
		assertEquals(this.getAlgorithm().getMismatch(), 0.0, 0.0001);
	}

	@Test
	public void testPenalty() {
		assertEquals(this.getAlgorithm().getPenalty(), -1.0, 0.0001);
	}

	@Test
	public void testGapChar() {
		assertEquals(this.getAlgorithm().getGapCharacter(), '-');
	}

	@Test
	public void testCSR() {

		this.getAlgorithm().setPairOfSequence(this.getPair());
		List<String> result = this.getAlgorithm().align(this.getPair().getLeft(), this.getPair().getRight());
		assertEquals(Pair.of(result.get(0), result.get(1)), this.getResult());
		assertEquals(this.getAlgorithm().csr().toString(), "????????????");
	}

	@Test
	public void testLookup() {
		ExtendedCharSequence esq = new ExtendedCharSequence("oxnxexzxtwox");
		ExtendedCharSequence esp = new ExtendedCharSequence("ytwoyoynyeyz");
		ExtendedCharSequence[] seqs = new ExtendedCharSequence[2];
		seqs[0] = esp;
		seqs[1] = esq;
		assertEquals(this.getAlgorithm().lookUpSequences(seqs).toString(), "????????????");
	}

	/**
	 * With a negative mismatch and a gap penalty cheaper than a mismatch,
	 * gaps pay and the contiguous "two" substring must be aligned and rewarded.
	 */
	@Test
	public void testContiguousRewardWithBookParameters() {
		ContigousSubstringReward alg = this.getAlgorithm();
		alg.setMatch(1.0);
		alg.setMismatch(-1.0);
		alg.setPenalty(-1.0);
		alg.setPairOfSequence(this.getPair());
		List<String> al = alg.align(this.getPair().getLeft(), this.getPair().getRight());
		assertEquals(al.get(0).length(), al.get(1).length());
		assertEquals(al.get(0).replace("-", ""), this.getPair().getLeft());
		assertEquals(al.get(1).replace("-", ""), this.getPair().getRight());
		// the contiguous common substring "two" appears aligned
		assertTrue(al.get(0).contains("two") && al.get(1).contains("two"));
		double expected = recomputedScore(al.get(0), al.get(1), 1.0, -1.0, -1.0);
		assertEquals(expected, alg.alignAllPairOfSequences(
				com.google.common.collect.Lists.newArrayList(this.getPair().getLeft(), this.getPair().getRight()))
				.get(0).getScore(), 0.0001);
	}

	/** Alignment invariants + score recomputed independently of the algorithm. */
	@Test
	public void testAlignmentInvariants() {
		ContigousSubstringReward alg = this.getAlgorithm();
		alg.setPairOfSequence(this.getPair());
		List<String> al = alg.align(this.getPair().getLeft(), this.getPair().getRight());
		assertEquals(al.get(0).length(), al.get(1).length());
		assertEquals(al.get(0).replace("-", ""), this.getPair().getLeft());
		assertEquals(al.get(1).replace("-", ""), this.getPair().getRight());
		double expected = recomputedScore(al.get(0), al.get(1), alg.getMatch(), alg.getMismatch(), alg.getPenalty());
		assertEquals(expected, alg.alignAllPairOfSequences(
				com.google.common.collect.Lists.newArrayList(this.getPair().getLeft(), this.getPair().getRight()))
				.get(0).getScore(), 0.0001);
	}

	/**
	 * Independent implementation of the documented CSR scoring: per column
	 * match/mismatch/gap, plus 3*(L-1) for each cell of a contiguous match run
	 * of length L (zero when not contiguous).
	 */
	private double recomputedScore(String a, String b, double match, double mismatch, double penalty) {
		double score = 0;
		int run = 0;
		for (int i = 0; i < a.length(); i++) {
			char x = a.charAt(i);
			char y = b.charAt(i);
			if (x == '-' || y == '-') {
				score += penalty;
				run = 0;
			} else if (x == y) {
				run++;
				score += match + 3 * (run - 1);
			} else {
				score += mismatch;
				run = 0;
			}
		}
		return score;
	}

	@Test
	public void testContiguityMatrix() {
		this.getAlgorithm().setPairOfSequence(this.getPair());

		assertEquals(this.getAlgorithm().getContiguityMatrix().getEntry(10, 3), 3, 0.0001);
	}

	protected void setParametersFromTheBook() {

	}

}
