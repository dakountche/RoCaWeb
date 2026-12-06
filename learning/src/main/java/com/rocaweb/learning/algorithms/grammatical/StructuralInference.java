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
package com.rocaweb.learning.algorithms.grammatical;

import java.util.List;

import com.rocaweb.learning.data.grammatical.StructuralGrammar;
import com.rocaweb.learning.parameters.AbstractAlgorithmParameters;
import com.rocaweb.learning.parameters.StructuralInferenceParameters;
import com.rocaweb.learning.rules.Contract;
import com.rocaweb.learning.rules.StructuralContract;

/**
 * Grammatical inference of a k-testable string set (k-TSS) language from
 * positive parameter values (Garcia &amp; Vidal, 1990; the k-TSS family is the
 * classical identifiable-in-the-limit class of regular languages).
 *
 * <h3>Model</h3>
 * A word belongs to the language iff its (k-1)-prefix was observed, its
 * (k-1)-suffix was observed, and every k-factor it contains was observed at
 * least {@code minCount} times. Words shorter than k-1 are memorized. Inference
 * is linear in the total input length; validation is linear in the word length
 * with hash-set lookups.
 *
 * <h3>Examples</h3>
 * 
 * <pre>
 * StructuralInference si = new StructuralInference();
 * si.getParameters().setK(3);
 * StructuralGrammar g = si.process(List.of("login", "logout", "logs", "edit_event"));
 * g.validate("login");      // true  - all trigrams observed
 * g.validate("logon");      // false - "gon" / "on" suffix unseen
 * g.validate("xyzzy");      // false - prefix unseen
 * String rule = si.getContract().createRule(g); // bounded regex approximation
 * </pre>
 *
 * <h3>Comparison with AMAA</h3>
 * AMAA (multiple sequence alignment) generalizes values positionally: it
 * aligns the training words and emits character classes per column, so it
 * accepts novel combinations of observed characters (high recall, permissive).
 * k-TSS generalizes structurally: it accepts only words whose local windows
 * were all observed, so it rejects novel combinations (stricter, higher
 * precision on structured values, at the cost of rejecting legitimate unseen
 * values). The evaluation harness quantifies this trade-off:
 * {@code EvaluationHarness.comparison()} runs both on the same labelled corpus
 * and reports precision/recall side by side (see {@code make eval}).
 *
 * <h3>Rule emission</h3>
 * The exact k-TSS language is regular but its DFA can be exponential; the
 * emitted WAF rule is therefore a bounded approximation: the first
 * min(regexDepth, k-1) positions are constrained by the observed character
 * classes (sound, because every long enough word starts with an observed
 * prefix), the tail only by the observed alphabet, and short words are
 * memorized. The approximation is a superset of the language: it never rejects
 * what the exact model accepts. See {@link StructuralContract}.
 *
 * @author Djibrilla Amadou Kountche
 * @since 1.0.0
 * 
 * @see StructuralGrammar
 * @see com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA
 */
public class StructuralInference extends AbstractGrammaticalAlgorithm<StructuralGrammar> {

	private StructuralInferenceParameters parameters = null;

	private transient StructuralContract contract = null;

	public StructuralInference() {

	}

	public StructuralInference(String configFileName) {
		super(configFileName);
	}

	@Override
	public StructuralGrammar process(List<String> sequences) {
		return StructuralGrammar.infer(sequences, getParameters().getK(), getParameters().getMinCount(),
				getParameters().getRegexDepth());
	}

	@Override
	public StructuralInferenceParameters getParameters() {
		if (parameters == null) {
			parameters = new StructuralInferenceParameters(getConfigFileName());
		}
		return parameters;
	}

	@Override
	public void setParameters(AbstractAlgorithmParameters parameters) {
		this.parameters = (StructuralInferenceParameters) parameters;
	}

	@Override
	public Contract<StructuralGrammar> getContract() {
		if (contract == null) {
			contract = new StructuralContract(this);
		}
		return contract;
	}

}