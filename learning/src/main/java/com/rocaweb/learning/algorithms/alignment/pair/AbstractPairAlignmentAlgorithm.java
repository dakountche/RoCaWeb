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

import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.apache.commons.lang3.tuple.Pair;

import com.google.common.collect.Lists;
import com.rocaweb.learning.algorithms.Algorithm;
import com.rocaweb.learning.data.alignment.PairAlignment;
import com.rocaweb.learning.parameters.AbstractAlgorithmParameters;
import com.rocaweb.learning.parameters.AlignmentAParameters;
import com.rocaweb.learning.parameters.DefaultLearningAParameters;
import com.rocaweb.learning.rules.Contract;
import com.rocaweb.learning.rules.RawContract;

import org.hipparchus.linear.RealMatrix;
import org.hipparchus.linear.Array2DRowRealMatrix;

/**
 * The <code> AbstractPairAlignmentAlgorithm </code> class summaries all the
 * functionalities present in a pair alignment algorithm.
 * 
 * Pair alignment is the process of inserting a gap characters in the first or
 * the second character in order that commons characters holds in the same
 * column.
 * 
 * <p>
 * Pair sequences alignment algorithms can be categorised in :
 * <ul>
 * <li>Global : sequences of similar length
 * <li>Local : sub-sequences and
 * <li>Multi-sequences : alignment algorithms usually aligns two sequences.
 * These algorithms can align \f[ $N$ \f] ( with \f[ $N >= 2$\f]) sequences.
 * </ul>
 * </p>
 * 
 * 
 * 
 * @see COULSON, A. (1998). Algorithms on Strings, Trees and Sequences by 
 * Dan Gusfield, Cambridge University Press 1997, ISBN 0 521 58519 8, 534 xviii pages. -. Genetical Research, 71(1), 91-95.

 * 
 *
 * @author Djibrilla Amadou Kountche
 * 
 * @since 1.0.0
 */

public abstract class AbstractPairAlignmentAlgorithm extends Algorithm<Iterable<PairAlignment>> {

	/** The score matrix **/
	private transient RealMatrix scoreMatrix = null;

	/** Raw DP data backing the score matrix (hot loops use this, no bounds checks). */
	private transient double[][] scoreData = null;

	/** the parameters of the algorithm */
	protected AlignmentAParameters parameters;

	/** This contract is for algorithms which does not have a special formating */
	private transient RawContract contract = null;

	/**
	 * Constructor
	 */
	public AbstractPairAlignmentAlgorithm() {
	}

	/**
	 * Constructor
	 * 
	 * @param configFileName
	 *            the configuration file.
	 */
	AbstractPairAlignmentAlgorithm(String configFileName) {
		super(configFileName);
	}

	/**
	 * Align two sequences.
	 * 
	 * @param source
	 * 
	 * @param target
	 * 
	 * @return a list of aligned sequences.
	 */
	public abstract List<String> align(String source, String target);

	/**
	 * Determine the n*(n-1) possible alignments pairs.
	 * 
	 * @param sequences
	 *            the sequences to be aligned.
	 * @return aligned sequences with duplicated pairs removed.
	 */
	public List<PairAlignment> alignAllPairOfSequences(final List<String> sequences) {

		List<PairAlignment> alignedSequences = Lists.newArrayList();

		for (int i = 0; i < sequences.size() - 1; i++) {
			for (int j = i + 1; j < sequences.size(); j++) {
				alignedSequences.add((createPair(sequences.get(i), sequences.get(j))));
			}
		}

		return alignedSequences;
	}

	/**
	 * Align all the sequences to the longest sequence.
	 * 
	 * @param sequences the list of sequences
	 * @return the aligned sequences
	 */
	public List<PairAlignment> alignAllTheSequencesToTheLongest(final List<String> sequences) {
		List<PairAlignment> alignedSequences = Lists.newArrayList();
		// work on a copy: removing the longest must not mutate the caller's list
		List<String> remaining = Lists.newArrayList(sequences);
		int maxIndex = indexOfLongestSequence(remaining);
		String longestSequence = remaining.remove(maxIndex);
		for (String sequence : remaining) {
			alignedSequences.add(createPair(longestSequence, sequence));
		}

		return alignedSequences;
	}

	/**
	 * Align randomly all the sequences. The behavior is the same as the preceding
	 * <code> alignAllPairOfSequence </code> as it produces (n-1)*n pairs of
	 * sequences. However, the pair of sequences is taken randomly.
	 * 
	 * This method used the default Java Collections.shuffle() function.
	 * 
	 * @param sequences the list of sequences
	 * @return the aligned sequences
	 */

	public List<PairAlignment> alignRandomlyAllThePairOfSequence(final List<String> sequences) {
		List<String> alignedSequences = Lists.newArrayList(sequences);
		Collections.shuffle(alignedSequences);
		return alignAllPairOfSequences(alignedSequences);

	}

	/**
	 * Seeded variant of {@link #alignRandomlyAllThePairOfSequence} for
	 * reproducible experiments.
	 *
	 * @param sequences the input sequences (not mutated).
	 * @param seed the shuffle seed.
	 */
	public List<PairAlignment> alignRandomlyAllThePairOfSequence(final List<String> sequences, long seed) {
		List<String> alignedSequences = Lists.newArrayList(sequences);
		Collections.shuffle(alignedSequences, new java.util.Random(seed));
		return alignAllPairOfSequences(alignedSequences);
	}

	public char getGapCharacter() {
		return this.getParameters().getGapCharacter();
	}

	public Set<Character> getAlphabet() {
		return this.getParameters().getAlphabet();
	}

	public double getMatch() {
		return this.getParameters().getMatch();
	}

	public double getMismatch() {
		return this.getParameters().getMismatch();
	}

	public Pair<String, String> getPairOfSequence() {
		return this.getParameters().getPairOfSequence();
	}

	public double getPenalty() {
		return this.getParameters().getPenalty();
	}

	/**
	 * This abstract method will be implemented to adapt the scoreMatrix to the
	 * particular alignment algorithm.
	 */
	public abstract RealMatrix getScoreMatrix();

	/**
	 * Determine the score matrix based of the common step between all the sequence
	 * alignment methods. However, in the case of Smith and Waterman algorithm the
	 * values can not be negative. Therefore the return value is is the maximum
	 * between the current, diagonal, left values and 0. This method also deals with
	 * the case of semi-global initialization cases.
	 * 
	 * @param initRow
	 *            the value used to initialize the first row.
	 * @param initColumn
	 *            the value used to initialize the first column.
	 * @param penalty
	 *            the penalty.
	 * @param isSmithWaterman
	 *            indicates if the method is SW based.
	 * @return the score matrix.
	 */
	protected RealMatrix getScoreMatrix(double initRow, double initColumn, double penalty) {

		if (scoreMatrix == null) {
			scoreData = computeScoreData(initRow, initColumn, penalty);
			// no-copy wrapper: the RealMatrix API stays available while the
			// DP fill and traceback work on the raw array
			scoreMatrix = new Array2DRowRealMatrix(scoreData, false);
		}
		return scoreMatrix;
	}

	/**
	 * Raw DP fill on a double[][] (no bounds-checked accessor in the hot loop).
	 * Char-based algorithms (NW, SW) take the fast path with hoisted scoring
	 * parameters; positional-similarity algorithms (CSR) keep the polymorphic
	 * per-cell hook. Both paths share {@link #charSimilarity} semantics.
	 */
	protected double[][] computeScoreData(double initRow, double initColumn, double penalty) {
		String firstStr = getTheFirst();
		String secondStr = getTheSecond();
		int n = firstStr.length();
		int m = secondStr.length();
		double[][] data = new double[n + 1][m + 1];
		for (int i = 0; i <= n; i++) {
			data[i][0] = initRow * i;
		}
		for (int j = 0; j <= m; j++) {
			data[0][j] = initColumn * j;
		}
		if (isPositionalSimilarity()) {
			for (int i = 1; i <= n; i++) {
				for (int j = 1; j <= m; j++) {
					double match = data[i - 1][j - 1] + this.getSimilarity(i - 1, j - 1);
					double insert = data[i][j - 1] + penalty;
					double delete = data[i - 1][j] + penalty;
					data[i][j] = getMax(match, delete, insert);
				}
			}
			return data;
		}
		char[] a = firstStr.toCharArray();
		char[] b = secondStr.toCharArray();
		char gap = getGapCharacter();
		double matchScore = getMatch();
		double mismatchScore = getMismatch();
		Set<Character> special = getSpecialChars();
		double factor = getSimilarityFactor();
		for (int i = 1; i <= n; i++) {
			char x = a[i - 1];
			for (int j = 1; j <= m; j++) {
				double sim = charSimilarity(x, b[j - 1], gap, matchScore, mismatchScore, penalty, special, factor);
				double match = data[i - 1][j - 1] + sim;
				double insert = data[i][j - 1] + penalty;
				double delete = data[i - 1][j] + penalty;
				data[i][j] = clampScore(Math.max(match, Math.max(delete, insert)));
			}
		}
		return data;
	}

	/**
	 * True when the similarity depends on the cell position (e.g. the CSR
	 * contiguity reward), forcing the generic DP path.
	 */
	protected boolean isPositionalSimilarity() {
		return false;
	}

	/** Hook to clamp DP cells (SmithWaterman clamps to zero). */
	protected double clampScore(double value) {
		return value;
	}

	/**
	 * Single source of truth for char-based similarity: match (with the
	 * special-char factor), mismatch, or gap penalty. Static and side-effect
	 * free so the DP fast path can inline it.
	 */
	protected static double charSimilarity(char x, char y, char gap, double match, double mismatch, double penalty,
			Set<Character> specialChars, double factor) {
		if (x == y && x != gap) {
			if (specialChars != null && !specialChars.isEmpty() && specialChars.contains(x)) {
				return match * factor;
			}
			return match;
		}
		if (x != gap && y != gap) {
			return mismatch;
		}
		return penalty;
	}

	/** Raw DP data, building the matrix through the subclass hook if needed. */
	protected double[][] getScoreData() {
		if (scoreData == null) {
			scoreData = getScoreMatrix().getData();
		}
		return scoreData;
	}

	/** The cached raw data without building anything (null when absent). */
	protected double[][] peekScoreData() {
		return scoreData;
	}

	/**
	 * Builds the raw DP data WITHOUT the RealMatrix wrapper: the selection
	 * path (alignmentScore) never needs the wrapper, so it skips that
	 * allocation and the virtual getScoreMatrix() chain.
	 */
	protected double[][] buildScoreData(double initRow, double initColumn, double penalty) {
		scoreMatrix = null;
		scoreData = computeScoreData(initRow, initColumn, penalty);
		return scoreData;
	}

	/**
	 * Determine the max between the parameters.
	 * 
	 * @param match
	 * @param delete
	 * @param insert
	 * @return a maximum.
	 */
	public abstract double getMax(double match, double delete, double insert);

	/**
	 * Abstract method used to adapt the similarity function to the particular case.
	 */
	public abstract double getSimilarity(int firstChar, int secondChar);

	/**
	 * Determine the similarity between two characters.
	 * 
	 * @param firstChar
	 *            the index of the first character.
	 * @param secondChar
	 *            the index of the second character.
	 * @param match
	 *            the match
	 * @param mismatch
	 *            the mismatch
	 * @param specialChars
	 *            The set of special characters which will be given match*factor
	 *            match value.
	 * @param factor
	 *            the factor for special characters.
	 * @return the match, penalty or match*factor.
	 */

	protected double getSimilarity(int firstChar, int secondChar, double match, double mismatch, double penalty,
			Set<Character> specialChars, double factor) {
		return charSimilarity(getTheFirst().charAt(firstChar), getTheSecond().charAt(secondChar), getGapCharacter(),
				match, mismatch, penalty, specialChars, factor);
	}

	/**
	 * Get the similarity factor.
	 * 
	 */
	public double getSimilarityFactor() {
		return this.getParameters().getSimilarityFactor();
	}

	/**
	 * Get the special characters. A special char had a particular match value. This
	 * values corresponds to match*similatiyFactor.
	 * 
	 * @return the special characters.
	 */
	public Set<Character> getSpecialChars() {
		return this.getParameters().getSpecialChars();
	}

	/**
	 * Get the first sequence
	 * 
	 * @return theFirstSequence
	 */
	public String getTheFirst() {

		return getPairOfSequence().getLeft();
	}

	/**
	 * Get the second sequence
	 * 
	 * @return theSecondSequence
	 */
	public String getTheSecond() {

		return getPairOfSequence().getRight();
	}

	/**
	 * Search the longest sequence
	 * 
	 * @param sequeces
	 *            the list of sequences
	 * @return the index of the longest sequence
	 */
	private int indexOfLongestSequence(List<String> sequeces) {
		int indexOfTheLongestSequence = 0;
		for (int j = 0; j < sequeces.size(); j++) {
			if (sequeces.get(indexOfTheLongestSequence).length() < sequeces.get(j).length()) {
				indexOfTheLongestSequence = j;
			}
		}
		return indexOfTheLongestSequence;
	}

	/**
	 * Determines if a characters is special or not.
	 */
	/**
	 * Set the alphabet
	 * 
	 */
	public void setAlphabet(Set<Character> pAlphabet) {
		this.getParameters().setAlphabet(pAlphabet);
	}

	/**
	 * Set the match
	 * 
	 */
	public void setMatch(double match) {
		this.getParameters().setMatch(match);
	}

	/**
	 * Set the mismatch
	 * 
	 */
	public void setMismatch(double mismatch) {
		this.getParameters().setMismatch(mismatch);
	}

	/**
	 * Set the pair of sequences
	 * 
	 */
	public void setPairOfSequence(Pair<String, String> pairOfSequence) {
		this.getParameters().setPairOfSequence(pairOfSequence);
	}

	/**
	 * Set the penalty
	 * 
	 */
	public void setPenalty(double penalty) {
		this.getParameters().setPenalty(penalty);
	}

	/**
	 * Set the scoreMatrix
	 * 
	 */
	public void setScoreMatrix(RealMatrix scoreMatrix) {
		this.scoreMatrix = scoreMatrix;
		this.scoreData = null;
	}

	/** The cached matrix without building it (null when absent). */
	protected RealMatrix peekScoreMatrix() {
		return scoreMatrix;
	}

	/** Invalidates the cached matrix and its raw data. */
	protected void clearScoreMatrix() {
		this.scoreMatrix = null;
		this.scoreData = null;
	}

	/**
	 * Set the similarity factor
	 * 
	 */
	public void setSimilarityFactor(double similarityFactor) {
		this.getParameters().setSimilarityFactor(similarityFactor);
	}

	/**
	 * Run an algorithm based on the chosen function.
	 * 
	 * <p>
	 * Three of such functions are defined :
	 * <ol>
	 * <li>Align all the sequence</li>
	 * <li>Align to the longest</li>
	 * <li>Align randomly.</li>
	 * </ol>
	 * </p>
	 * 
	 * @param sequences
	 *            the list of sequence to be aligned
	 * @return a list of PairAlignment objects.
	 */
	protected List<PairAlignment> runByFunctionName(List<String> sequences) {
		List<PairAlignment> result = null;
		String functionName = getParameters().getFunctionName();
		switch (functionName.toLowerCase()) {
		case "complete":
			result = alignAllPairOfSequences(sequences);
			break;
		case "longest":
			result = alignAllTheSequencesToTheLongest(sequences);
			break;
		case "random":
			result = alignRandomlyAllThePairOfSequence(sequences);
			break;
		default:
			throw new IllegalArgumentException("Unknown alignment function: " + functionName);
		}

		return result;
	}

	@Override
	public AlignmentAParameters getParameters() {
		if (parameters == null) {
			parameters = new AlignmentAParameters(this.getConfigFileName());
		}
		return parameters;
	}

	public void setParameters(AlignmentAParameters parameters) {
		this.parameters = parameters;
	}

	public void setGapCharacter(char c) {
		this.getParameters().setGapCharacter(c);

	}

	@SuppressWarnings("unchecked")
	@Override
	public Contract<Iterable<PairAlignment>> getContract() {
		if (this.contract == null) {
			contract = new RawContract(this);
		}
		return contract;
	}

	@Override
	public void setDefaultParameters() {
		this.setParameters(DefaultLearningAParameters.getDefaultAlignmentParams());
	}

	public char getFormatChar() {
		return 'a';
	}

	public PairAlignment createPair(String source, String target) {
		return new PairAlignment(this, source, target);

	}

	@Override
	public void setParameters(AbstractAlgorithmParameters parameters) {
		this.parameters = (AlignmentAParameters) parameters;

	}

}
