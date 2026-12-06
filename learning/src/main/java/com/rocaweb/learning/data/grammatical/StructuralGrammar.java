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
package com.rocaweb.learning.data.grammatical;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.rocaweb.learning.data.statistical.Validation;

/**
 * A k-testable string set (k-TSS) language inferred from positive examples
 * (Garcia &amp; Vidal, 1990). Membership of a word is decided by three local
 * windows: its (k-1)-prefix, its (k-1)-suffix and every k-factor it contains.
 * Words shorter than k-1 are memorized explicitly.
 *
 * <p>
 * The model also carries emission metadata (per-position character classes,
 * length range, alphabet) used by the contract to render a bounded regular
 * expression approximation; validation itself is exact k-TSS membership.
 *
 * @author Djibrilla Amadou Kountche
 * @since 1.0.0
 */
public final class StructuralGrammar implements Validation {

	private final int k;
	private final Set<String> prefixes;
	private final Set<String> suffixes;
	private final Set<String> factors;
	private final Set<String> shortWords;

	/** Emission metadata: characters observed at each position. */
	private final List<Set<Character>> positionClasses;
	private final Set<Character> alphabet;
	private final int minLen;
	private final int maxLen;
	private final int regexDepth;

	private StructuralGrammar(int k, Set<String> prefixes, Set<String> suffixes, Set<String> factors,
			Set<String> shortWords, List<Set<Character>> positionClasses, Set<Character> alphabet, int minLen,
			int maxLen, int regexDepth) {
		this.k = k;
		this.prefixes = prefixes;
		this.suffixes = suffixes;
		this.factors = factors;
		this.shortWords = shortWords;
		this.positionClasses = positionClasses;
		this.alphabet = alphabet;
		this.minLen = minLen;
		this.maxLen = maxLen;
		this.regexDepth = regexDepth;
	}

	/**
	 * Infers the k-TSS language of a positive sample.
	 *
	 * @param sequences
	 *            the training words.
	 * @param k
	 *            the factor length (at least 2).
	 * @param minCount
	 *            minimum occurrences for a k-factor to be kept; values above 1
	 *            filter noise but may reject rare training words themselves.
	 * @param regexDepth
	 *            depth cap of the emitted regex approximation.
	 * @return the inferred grammar.
	 */
	public static StructuralGrammar infer(List<String> sequences, int k, int minCount, int regexDepth) {
		int kk = Math.max(2, k);
		int mc = Math.max(1, minCount);
		Set<String> prefixes = new HashSet<>();
		Set<String> suffixes = new HashSet<>();
		Set<String> shortWords = new HashSet<>();
		Map<String, Integer> factorCounts = new HashMap<>();
		Set<Character> alphabet = new TreeSet<>();
		int minLen = Integer.MAX_VALUE;
		int maxLen = 0;

		for (String word : sequences) {
			if (word == null) {
				continue;
			}
			minLen = Math.min(minLen, word.length());
			maxLen = Math.max(maxLen, word.length());
			for (int i = 0; i < word.length(); i++) {
				alphabet.add(word.charAt(i));
			}
			if (word.length() < kk - 1) {
				shortWords.add(word);
				continue;
			}
			prefixes.add(word.substring(0, kk - 1));
			suffixes.add(word.substring(word.length() - (kk - 1)));
			for (int i = 0; i + kk <= word.length(); i++) {
				factorCounts.merge(word.substring(i, i + kk), 1, Integer::sum);
			}
		}

		Set<String> factors = new HashSet<>();
		for (Map.Entry<String, Integer> entry : factorCounts.entrySet()) {
			if (entry.getValue() >= mc) {
				factors.add(entry.getKey());
			}
		}

		List<Set<Character>> positionClasses = new ArrayList<>();
		for (int pos = 0; pos < maxLen; pos++) {
			Set<Character> chars = new TreeSet<>();
			for (String word : sequences) {
				if (word != null && word.length() > pos) {
					chars.add(word.charAt(pos));
				}
			}
			positionClasses.add(chars);
		}

		if (sequences.isEmpty()) {
			minLen = 0;
		}
		return new StructuralGrammar(kk, prefixes, suffixes, factors, shortWords, positionClasses, alphabet, minLen,
				maxLen, Math.max(1, regexDepth));
	}

	/**
	 * Exact k-TSS membership: true = the word belongs to the inferred language
	 * (the Validation contract is true = normal).
	 */
	@Override
	public boolean validate(String sequence) {
		if (sequence == null) {
			return false;
		}
		int n = sequence.length();
		if (n < k - 1) {
			return shortWords.contains(sequence);
		}
		if (!prefixes.contains(sequence.substring(0, k - 1))) {
			return false;
		}
		if (!suffixes.contains(sequence.substring(n - (k - 1)))) {
			return false;
		}
		for (int i = 0; i + k <= n; i++) {
			if (!factors.contains(sequence.substring(i, i + k))) {
				return false;
			}
		}
		return true;
	}

	public int getK() {
		return k;
	}

	public Set<String> getPrefixes() {
		return prefixes;
	}

	public Set<String> getSuffixes() {
		return suffixes;
	}

	public Set<String> getFactors() {
		return factors;
	}

	public Set<String> getShortWords() {
		return shortWords;
	}

	public List<Set<Character>> getPositionClasses() {
		return positionClasses;
	}

	public Set<Character> getAlphabet() {
		return alphabet;
	}

	public int getMinLen() {
		return minLen;
	}

	public int getMaxLen() {
		return maxLen;
	}

	public int getRegexDepth() {
		return regexDepth;
	}

	@Override
	public String toString() {
		return String.format(java.util.Locale.US,
				"k=%d,prefixes=%d,suffixes=%d,factors=%d,short=%d,minLen=%d,maxLen=%d", k, prefixes.size(),
				suffixes.size(), factors.size(), shortWords.size(), minLen, maxLen);
	}
}