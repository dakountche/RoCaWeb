/** 
* This file is part of RoCaWeb.
*
* RoCaWeb is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.

* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>
*/

package com.rocaweb.learning.algorithms.alignment.pair;

import java.util.List;

import org.apache.commons.lang3.tuple.Pair;

import com.rocaweb.learning.data.alignment.PairAlignment;
import com.rocaweb.learning.utils.LearningUtils;

import org.hipparchus.linear.RealVector;
import org.hipparchus.linear.RealMatrix;

/**
 * Implementation of the Needleman-Wunsch algorithm.
 * 
 * This algorithm makes a global alignment of two sequences.
 * 
 * It finds the one of the optimal solutions to alignment problem.
 * 
 * This implementation can be modified to print the other solutions.
 * 
 * 
 * @author Djibrilla Amadou Kountche
 * 
 * 
 * @see http://www.sciencedirect.com/science/article/pii/0022283670900574
 * 
 * @since 1.0.0
 */

public class NeedlemanWunsch extends AbstractPairAlignmentAlgorithm {

	/**
	 * The default constructor
	 */

	public NeedlemanWunsch() {

	}

	/**
	 * Constructor
	 * 
	 * @param source
	 * @param target
	 */
	public NeedlemanWunsch(String source, String target) {
		setPairOfSequence(Pair.of(source, target));
	}

	/**
	 * Constructor
	 * 
	 * @param configFileName
	 */
	public NeedlemanWunsch(String configFileName) {
		super(configFileName);
	}

	/**
	 * Implements Needleman and Wunsch algorithm described in
	 * 
	 * @see http://www.sciencedirect.com/science/article/pii/0022283670900574
	 * 
	 * @return a list of the align sequences
	 */
	List<String> nw(int sizeFirst, int sizeSecond) {
		Pair<StringBuffer, StringBuffer> alignedStrings = initSequences(sizeFirst, sizeSecond);

		// Raw DP data + plain double comparisons: the previous BigDecimal
		// arithmetic allocated ~10 objects per traceback step and compared
		// EXACT decimal sums against rounded double matrix entries, which can
		// silently break the traceback for fractional scores (padding then
		// masked the truncation). Epsilon comparison is robust and allocation-free.
		double[][] matrix = getScoreData();
		String first = getTheFirst();
		String second = getTheSecond();
		char gap = getGapCharacter();
		double penalty = getPenalty();

		while (sizeFirst > 0 && sizeSecond > 0) {
			double currentScore = matrix[sizeFirst][sizeSecond];
			double diagonalScore = matrix[sizeFirst - 1][sizeSecond - 1];
			double leftScore = matrix[sizeFirst - 1][sizeSecond];
			double upScore = matrix[sizeFirst][sizeSecond - 1];
			double tolerance = 1e-9 * Math.max(1.0, Math.abs(currentScore));

			// The two characters matches or mismatches
			if (Math.abs(currentScore - (diagonalScore + getSimilarity(sizeFirst - 1, sizeSecond - 1))) <= tolerance) {
				alignedStrings.getLeft().append(first.charAt(sizeFirst - 1));
				alignedStrings.getRight().append(second.charAt(sizeSecond - 1));
				sizeFirst--;
				sizeSecond--;
			}
			// Insert the alignment character in the second sequence
			else if (Math.abs(currentScore - (leftScore + penalty)) <= tolerance) {
				alignedStrings.getLeft().append(first.charAt(sizeFirst - 1));
				alignedStrings.getRight().append(gap);
				sizeFirst--;
			}
			// Insert the alignment character in the first sequence
			else if (Math.abs(currentScore - (upScore + penalty)) <= tolerance) {
				alignedStrings.getLeft().append(gap);
				alignedStrings.getRight().append(second.charAt(sizeSecond - 1));
				sizeSecond--;
			} else {
				// Unreachable with a consistent DP fill; kept as a safety net.
				break;
			}
		}

		this.paddSequences(alignedStrings, sizeFirst, sizeSecond);
		// Characters were appended from the end: one O(L) reverse replaces the
		// previous O(L^2) insert(0, ...) per character.
		alignedStrings.getLeft().reverse();
		alignedStrings.getRight().reverse();
		clearScoreMatrix();

		return LearningUtils.stringBufferToString(alignedStrings);
	}

	/**
	 * Pad the sequences if necessary.
	 * 
	 * @param alignedStrings
	 * @param sizeFirst
	 * @param sizeSecond
	 */
	protected void paddSequences(Pair<StringBuffer, StringBuffer> alignedStrings, int sizeFirst, int sizeSecond) {
		char gap = getGapCharacter();
		String first = getTheFirst();
		String second = getTheSecond();
		while (sizeFirst > 0) {
			alignedStrings.getLeft().append(first.charAt(sizeFirst - 1));
			alignedStrings.getRight().append(gap);
			sizeFirst--;
		}

		while (sizeSecond > 0) {
			alignedStrings.getLeft().append(gap);
			alignedStrings.getRight().append(second.charAt(sizeSecond - 1));
			sizeSecond--;
		}

	}

	/**
	 * Initialize the sequences. Depending on the start cell the method will put
	 * remaining characters in the resulting sequences.
	 * 
	 * @param startI
	 * @param startJ
	 * @return
	 */
	private Pair<StringBuffer, StringBuffer> initSequences(int startI, int startJ) {

		return Pair.of(new StringBuffer(), new StringBuffer());
	}

	public List<String> align() {
		return nw(getScoreMatrix().getRowDimension() - 1, getScoreMatrix().getColumnDimension() - 1);
	}

	/**
	 * Align two sequences
	 * 
	 * @param theFristSequence
	 *            : the first sequence
	 * @param theSecondSequence
	 *            : the second sequence
	 * @return a list of two aligned sequences
	 */
	@Override
	public List<String> align(String theFristSequence, String theSecondSequence) {
		Pair<String, String> current = getPairOfSequence();
		if (peekScoreData() == null || current == null || !current.getLeft().equals(theFristSequence)
				|| !current.getRight().equals(theSecondSequence)) {
			clearScoreMatrix();
			setPairOfSequence(Pair.of(theFristSequence, theSecondSequence));
		}
		return this.align();
	}

	/**
	 * Optimal global-alignment score WITHOUT traceback (DP only). Used by AMAA
	 * to select the best candidate cheaply; the full alignment is computed only
	 * for the winner. Sets the pair of sequences like {@link #align}.
	 *
	 * @param firstSequence the first sequence.
	 * @param secondSequence the second sequence.
	 * @return the optimal alignment score (bottom-right DP cell).
	 */
	public double alignmentScore(String firstSequence, String secondSequence) {
		clearScoreMatrix();
		setPairOfSequence(Pair.of(firstSequence, secondSequence));
		double penalty = getPenalty();
		double[][] matrix = buildScoreData(penalty, penalty, penalty);
		return matrix[firstSequence.length()][secondSequence.length()];
	}

	@Override
	public RealMatrix getScoreMatrix() {

		return getScoreMatrix(getPenalty(), getPenalty(), getPenalty());
	}

	@Override
	public double getSimilarity(int firstChar, int secondChar) {

		return getSimilarity(firstChar, secondChar, getMatch(), getMismatch(), getPenalty(), getSpecialChars(),
				getSimilarityFactor());
	}

	@Override
	public List<PairAlignment> process(List<String> sequences) {
		return runByFunctionName(sequences);
	}

	@Override
	public double getMax(double match, double delete, double insert) {

		return Math.max(match, Math.max(delete, insert));
	}

	public List<String> beginningOfFirstString() {
		clearScoreMatrix();
		setScoreMatrix(getScoreMatrix(0, getPenalty(), getPenalty()));
		return nw(getScoreMatrix().getRowDimension() - 1, getScoreMatrix().getColumnDimension() - 1);
	}

	public List<String> beginningOfSecondSequence() {
		clearScoreMatrix();
		setScoreMatrix(getScoreMatrix(getPenalty(), 0, getPenalty()));
		return nw(getScoreMatrix().getRowDimension() - 1, getScoreMatrix().getColumnDimension() - 1);
	}

	public List<String> endOfFirstString() {
		clearScoreMatrix();
		RealVector lastRow = getScoreMatrix().getRowVector(getScoreMatrix().getRowDimension() - 1);
		int position = getThePositionOfTheMaxValue(lastRow);
		return nw(getTheFirst().length(), position);
	}

	public List<String> endOfSecondSequence() {
		clearScoreMatrix();
		RealVector lastColumn = getScoreMatrix().getColumnVector(getScoreMatrix().getColumnDimension() - 1);
		int posi = getThePositionOfTheMaxValue(lastColumn);
		return nw(lastColumn.getDimension() - 1, posi);
	}

	/**
	 * Calculate the score of the alignment.
	 *
	 * <p>
	 * Side effect: sets the pair of sequences to (source, target) so the
	 * positional similarity hook (e.g. the CSR contiguity reward) evaluates on
	 * the aligned columns. Callers in a selection loop should compute the score
	 * once per candidate.
	 *
	 * @param source
	 *            the first sequence
	 * @param target
	 *            the second sequence
	 * 
	 * @return the score
	 */
	public double getScore(String source, String target) {
		double score = 0;

		if (source.length() != target.length()) {
			logger.error("The alignment is not yet done ! ");

		} else {

			logger.trace(this.getPairOfSequence());
			this.setPairOfSequence(Pair.of(source, target));
			for (int i = 0; i < this.getTheFirst().length(); i++) {
				double value = getSimilarity(i, i);
				logger.trace(value);

				score += value;
			}
		}

		return score;
	}

	/**
	 * Determine the index of the maximum of a vector
	 * 
	 * @param values
	 *            the vector to search in
	 * @return the index of the maximum value.
	 */
	private int getThePositionOfTheMaxValue(RealVector values) {
		double max = values.getEntry(0);
		int iPosmax = 0;
		for (int i = 1; i < values.getDimension(); i++) {
			if (max <= values.getEntry(i)) {
				max = values.getEntry(i);
				iPosmax = i;
			}
		}
		return iPosmax;
	}

}
