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
package com.rocaweb.learning.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.rocaweb.learning.algorithms.Algorithm;
import com.rocaweb.learning.data.grammatical.StructuralGrammar;

/**
 * Contract of the structural inference: validation is exact k-TSS membership;
 * rule emission is a bounded regular-expression approximation derived from the
 * k-TSS structure itself.
 *
 * <p>
 * Every word of the language of length &ge; k-1 starts with an observed
 * (k-1)-prefix, so constraining the first min(regexDepth, k-1) positions with
 * the observed per-position character classes and leaving the tail to the
 * observed alphabet yields a TRUE SUPERSET of the language (words shorter than
 * k-1 are memorized and emitted as escaped literals). The approximation can
 * therefore miss attacks (false negatives) but never rejects a value the exact
 * model accepts (no false positives) — the safe direction for a WAF rule.
 * Per-position classes beyond the prefix region would NOT be sound: k-TSS
 * recombination can shift characters to new positions and loop factors beyond
 * any training length.
 *
 * @author Djibrilla Amadou Kountche
 * @since 1.0.0
 */
public class StructuralContract extends Statistic<StructuralGrammar> {

	public StructuralContract() {

	}

	public StructuralContract(Algorithm<StructuralGrammar> algorithm) {
		super(algorithm);
	}

	@Override
	public String createRule(StructuralGrammar grammar) {
		List<Set<Character>> positions = grammar.getPositionClasses();
		if (positions.isEmpty() && grammar.getShortWords().isEmpty()) {
			return "";
		}
		List<String> branches = new ArrayList<>();
		// memorized short words (length < k-1), escaped literally
		for (String shortWord : new java.util.TreeSet<>(grammar.getShortWords())) {
			branches.add(escapeLiteral(shortWord));
		}
		// prefix-constrained branch: sound for every length >= k-1
		int constrained = Math.min(Math.min(grammar.getRegexDepth(), grammar.getK() - 1), positions.size());
		if (constrained > 0) {
			StringBuilder prefix = new StringBuilder();
			for (int i = 0; i < constrained; i++) {
				prefix.append('[').append(charClass(positions.get(i))).append(']');
			}
			branches.add(prefix + "[" + charClass(grammar.getAlphabet()) + "]*");
		}
		if (branches.isEmpty()) {
			return "";
		}
		return "^(?:" + String.join("|", branches) + ")$";
	}

	/** Escapes the characters that are special inside a regex [...] class. */
	private String charClass(Set<Character> chars) {
		StringBuilder sb = new StringBuilder();
		for (char c : chars) {
			if (c == '\\' || c == ']' || c == '^' || c == '-' || c == '[') {
				sb.append('\\');
			}
			sb.append(c);
		}
		return sb.toString();
	}

	/** Escapes regex metacharacters outside character classes (RE2-safe). */
	private String escapeLiteral(String word) {
		StringBuilder sb = new StringBuilder();
		for (char c : word.toCharArray()) {
			if ("\\.[]{}()^$|?*+-".indexOf(c) >= 0) {
				sb.append('\\');
			}
			sb.append(c);
		}
		return sb.toString();
	}

}