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

package com.rocaweb.learning.algorithms.alignment.multipleSequence;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.rocaweb.learning.algorithms.alignment.pair.NeedlemanWunsch;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;
import com.rocaweb.learning.utils.LearningUtils;

/**
 * Implementation the AMAA algorithm. AMAA stands for Another multiple Alignment
 * Algorithm and has been developed for the RoCaWeb project.
 * 
 * The algorithm is described as follow :
 * 
 * <p>
 * \begin{algorithm} \caption{AMAA : Another Multiple Alignment Algorithm}<br>
 * \label{alg:amaa}<br>
 * \begin{algorithmic}[1] <br>
 * \STATE Input : $S = \{s_i, i=1,\dots, n\}$ set of sequences to be aligned.
 * <br>
 * \STATE $S' = \emptyset $<br>
 * \STATE And a pair alignment algorithm
 * (Needleman-Wunsch~\cite{bckenhauer2007algorithmic})<br>
 * \STATE Output : $S' = \{a(s_i), i = 1,\dots,n\}$ the aligned sequences (with
 * the same length). Where $a(s_i)$ is the alignment of $s_i$ produce by the
 * algorithm.<br>
 * \STATE Initialization : <br>
 * \STATE Determine $n\times(n-1)$ alignments of all sequences and choose the
 * best alignment :<br>
 * \STATE $A^{*}= (s'_k, s'_p)$ such that $score(s'_k, s'_p) > score(s'_i, s'_j)
 * $<br>
 * \STATE Insert the best pair ($A^{*}$) of sequences in $S'$ and delete $(s_k,
 * s_p)$ form $S$<br>
 * \WHILE{$S$ is not empty}<br>
 * \STATE $ s \leftarrow pop(S)$<br>
 * \STATE Align $s$ with all the sequences in $S'$ and choose the best sequences
 * <br>
 * \FOR{All the sequences $s' \in S'$}<br>
 * \IF{$s'$ has been modified by the alignment}<br>
 * \STATE Replace $s'$ in $S'$ by the new sequences $s''$<br>
 * \ELSIF{the length of the a sequence changed}<br>
 * \STATE Insert padding in the position where an insertion or a deletion took
 * place<br>
 * \ENDIF<br>
 * \ENDFOR<br>
 * \STATE Add the new best alignment for the sequence $s$ in $S'$<br>
 * \ENDWHILE<br>
 * \end{algorithmic}<br>
 * 
 * \end{algorithm}
 * </p>
 * 
 * <p>
 * <h3>Examples</h3>
 * <p>
 * To illustrate how AMAA works, the GARFIELD dataset~\cite{notredame2000t},
 * described in table~\ref{tab:garfield}, is used. The parameters of AMAA are
 * the alignment algorithm and it's parameters. The configuration used is : '+'
 * as gap character, $match=1.0$, $mismatch=0.0$ and the $penalty = -1.0$.
 * </p>
 * 
 * \begin{table}<br>
 * \centering<br>
 * \texttt{\begin{tabular}{l}<br>
 * GARFIELD THE LAST FAT CAT \\<br>
 * GARFIELD THE FAST CAT \\<br>
 * GARFIELD THE VERY FAST CAT \\<br>
 * THE FAST CAT \\<br>
 * \end{tabular}}<br>
 * \caption{The GARFIELD dataset.}<br>
 * \label{tab:garfield}<br>
 * \end{table}<br>
 * </p>
 * 
 * AMAA will produce the following result.
 * <p>
 * \texttt{\begin{tabular}{l|l|}<br>
 * \cline{2-2}<br>
 * &Result of AMAA \\ \cline{2-2}<br>
 * &GARFIELD THE VERY FAST CAT \\<br>
 * &+++++++++THE+++++ FAST CAT\\<br>
 * &GARFIELD THE+++++ FAST CAT\\<br>
 * &GARFIELD THE LAST FA+T CAT \\ \cline{2-2}<br>
 * Result of BRELA&[GARFIELD ]\{0,1\}THE[ LAST]\{0,1\} FA[S]\{0,1\}T CAT \\
 * \hline <br>
 * \end{tabular}}<br>
 * \caption{The final result of AMAA on the GARFIELD data set.}<br>
 * \label{amaa:final:result}<br>
 * \end{table}
 * 
 * <p>
 * 
 * 
 * This result is the used to generate a regular expression.
 * 
 * @author Djibrilla Amadou Kountche
 *
 * @since 1.0.0
 */
public class AMAA extends AbstractMultipleAlignmentAlgorithm<String> {

	private static final int FIRST = 0;

	/**
	 * Mutable state of ONE amaa() run, local to the call: the algorithm instance
	 * itself stays stateless and re-entrant (the previous eight transient fields
	 * made concurrent reuse unsafe and leaked state between iterations).
	 */
	private static final class AlignmentState {
		/** Aligned library rows, insertion-ordered (single source of truth). */
		final LinkedHashSet<String> rows = new LinkedHashSet<>();
		/** The library row chosen as alignment partner, before alignment. */
		String originalRow = "";
		String alignedSource = "";
		String alignedTarget = "";
		/** Candidate row whose new gaps must be padded into the other rows. */
		String sequenceToPad = "";
	}

	/**
	 * Constructor
	 */
	public AMAA() {}

	/**
	 * Constructor
	 * 
	 * @param nw
	 *            An instance of <code>NeedlemanWunsch</code>
	 * 
	 * @param aParameters
	 *            the parameters of the AMAA
	 */
	public AMAA(NeedlemanWunsch nw, MultipleAlignmentParameters aParameters) {
		// parameters first: setPairAlignmentAlgorithm dereferences getParameters()
		this.setParameters(aParameters);
		this.setPairAlignmentAlgorithm(nw);
	}

	/**
	 * Constructor
	 * 
	 * @param configFile
	 *            the configuration file.
	 */
	public AMAA(String configFile) {
		super(configFile);
	}

	/**
	 * Align all of the sequences according to the algorithm described above.
	 *
	 * <p>
	 * Implementation notes (roadmap batch 6a):
	 * <ul>
	 * <li>duplicate inputs are removed up front (the result is a set; identical
	 * values produce identical rows, so duplicates only waste O(n^2) work);</li>
	 * <li>candidate selection uses the DP-only {@code alignmentScore}; the full
	 * traceback is computed for the winner only;</li>
	 * <li>tie-break is uniform: strictly greater score wins, so among equal
	 * scores the FIRST candidate (insertion order) is kept;</li>
	 * <li>all-gap columns are stripped in a single pass (the previous loop
	 * skipped consecutive gap columns).</li>
	 * </ul>
	 *
	 * @param inputsequences
	 *            the list of all the sequences.
	 * @return a set of the aligned sequences.
	 */
	public Set<String> amaa(final List<String> inputsequences) {
		// Unify mixed separator characters (e.g. '-' and '_') before aligning.
		List<String> normalized = getPreprocessing().normalizeSeparators(inputsequences);
		List<String> remaining = new ArrayList<>(new LinkedHashSet<>(normalized));
		this.setSequences(remaining);
		if (remaining.size() <= 1) {
			return new LinkedHashSet<>(remaining);
		}

		NeedlemanWunsch aligner = getPairAlignmentAlgorithm();
		AlignmentState state = new AlignmentState();
		initialize(state, remaining, aligner);
		while (!remaining.isEmpty()) {
			String sequence = remaining.remove(FIRST);
			determineTheBestAlignment(state, sequence, aligner);
			padTheOtherSequences(state, aligner.getGapCharacter());
		}
		return LearningUtils.stripAllGapColumns(state.rows, aligner.getGapCharacter());
	}

	/**
	 * Selects the best initial pair (DP scores only), aligns it, and removes the
	 * two sequences from the remaining input.
	 */
	private void initialize(AlignmentState state, List<String> remaining, NeedlemanWunsch aligner) {
		double max = Double.NEGATIVE_INFINITY;
		String bestA = null;
		String bestB = null;
		for (int i = 0; i < remaining.size() - 1; i++) {
			for (int j = i + 1; j < remaining.size(); j++) {
				double score = aligner.alignmentScore(remaining.get(i), remaining.get(j));
				if (score > max) {
					max = score;
					bestA = remaining.get(i);
					bestB = remaining.get(j);
				}
			}
		}
		List<String> alignment = aligner.align(bestA, bestB);
		state.alignedSource = alignment.get(0);
		state.alignedTarget = alignment.get(1);
		state.rows.add(state.alignedSource);
		state.rows.add(state.alignedTarget);
		remaining.remove(bestA);
		remaining.remove(bestB);
	}

	/**
	 * Compute the best alignment for a given sequence against the library rows.
	 * Selection is DP-only; the traceback runs for the winning row only.
	 *
	 * @param state the run state.
	 * @param sequence the candidate sequence.
	 * @param aligner the pair alignment algorithm.
	 */
	private void determineTheBestAlignment(AlignmentState state, String sequence, NeedlemanWunsch aligner) {
		double max = Double.NEGATIVE_INFINITY;
		String bestRow = null;
		for (String row : state.rows) {
			double score = aligner.alignmentScore(sequence, row);
			if (score > max) {
				max = score;
				bestRow = row;
			}
		}
		if (bestRow == null) {
			// empty library: the sequence stands alone
			state.rows.add(sequence);
			state.originalRow = "";
			state.sequenceToPad = "";
			return;
		}

		List<String> alignment = aligner.align(sequence, bestRow);
		state.originalRow = bestRow;
		state.alignedSource = alignment.get(0);
		state.alignedTarget = alignment.get(1);
		state.rows.remove(bestRow);
		state.rows.add(state.alignedSource);
		state.rows.add(state.alignedTarget);

		if (state.rows.contains(state.alignedTarget)) {
			state.sequenceToPad = state.alignedTarget;
		} else if (state.rows.contains(state.alignedSource)) {
			state.sequenceToPad = state.alignedSource;
		} else {
			state.sequenceToPad = "";
		}
	}

	/**
	 * Pad the sequences if necessary: when the winning alignment introduced new
	 * gaps, the other rows receive the same number of gap characters at the
	 * corresponding positions.
	 */
	private void padTheOtherSequences(AlignmentState state, char gapCharacter) {
		String toPad = state.sequenceToPad;
		String original = state.originalRow;
		if (toPad.isEmpty() || toPad.equals(original)) {
			return;
		}
		// hoisted: the pad count is the same for every row
		int numberOfPads = Math.abs(toPad.length() - original.length());
		if (numberOfPads == 0) {
			return;
		}
		LinkedHashSet<String> padded = new LinkedHashSet<>();
		for (String row : state.rows) {
			if (row.length() >= toPad.length()) {
				padded.add(row);
				continue;
			}
			StringBuilder sb = new StringBuilder(row);
			int pads = numberOfPads;
			for (int i = 0; i < toPad.length() && pads > 0; i++) {
				if (i < original.length()) {
					if (original.charAt(i) != toPad.charAt(i) && toPad.charAt(i) == gapCharacter) {
						sb.insert(i, gapCharacter);
						pads--;
					}
				} else {
					// Insert the padding at the end.
					sb.insert(i, gapCharacter);
					pads--;
				}
			}
			padded.add(sb.toString());
		}
		state.rows.clear();
		state.rows.addAll(padded);
	}

	@Override
	public Set<String> process(List<String> sequences) {
		return amaa(sequences);
	}

	public Set<String> align(List<String> sequences) {
		this.setSequences(sequences);
		return amaa(sequences);
	}

}
