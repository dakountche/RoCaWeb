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
package com.rocaweb.learning.grammatical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.common.collect.Lists;
import com.rocaweb.learning.algorithms.Algorithms;
import com.rocaweb.learning.algorithms.grammatical.StructuralInference;
import com.rocaweb.learning.data.grammatical.StructuralGrammar;

/**
 * k-TSS structural inference: exact membership semantics, noise filtering,
 * bounded regex emission (superset property) and registry/config integration.
 */
public class StructuralInferenceTest {

	private final String[] sequences = { "login", "logs", "edit_event", "delete_event", "add_event", "users", "logout",
			"log", "mats" };

	private StructuralInference inference() {
		return new StructuralInference();
	}

	@Test
	public void trainingWordsAreAccepted() {
		StructuralGrammar grammar = inference().process(Lists.newArrayList(sequences));
		for (String word : sequences) {
			assertTrue(grammar.validate(word), "training word rejected: " + word);
		}
	}

	@Test
	public void unseenStructureIsRejected() {
		StructuralGrammar grammar = inference().process(Lists.newArrayList(sequences));
		assertFalse(grammar.validate("xyzzy"), "unseen prefix accepted");
		assertFalse(grammar.validate("logon"), "unseen suffix accepted");
		// novel combination of observed windows: prefix lo, suffix ut, but
		// the trigrams ogx/gxu/xut were never observed
		assertFalse(grammar.validate("logxut"), "unseen factor accepted");
		assertFalse(grammar.validate(""), "empty word accepted");
		assertFalse(grammar.validate(null), "null accepted");
	}

	@Test
	public void shortWordsAreMemorized() {
		StructuralInference si = inference();
		StructuralGrammar grammar = si.process(Lists.newArrayList("a", "ab", "login"));
		assertTrue(grammar.validate("a"), "short training word rejected");
		assertTrue(grammar.validate("ab"), "k-1 length training word rejected");
		assertFalse(grammar.validate("b"), "unseen short word accepted");
		assertFalse(grammar.validate("ba"), "unseen k-1 word accepted");
	}

	@Test
	public void minCountFiltersRareFactors() {
		List<String> training = Lists.newArrayList("abcde", "abcdf");
		StructuralInference si = inference();
		si.getParameters().setMinCount(1);
		assertTrue(si.process(training).validate("abcde"), "minCount=1 must keep rare factors");
		si.getParameters().setMinCount(2);
		assertFalse(si.process(training).validate("abcde"), "minCount=2 must drop the rare factor cde");
		assertFalse(si.process(training).validate("abcd"), "unseen suffix must still be rejected");
	}

	@Test
	public void k2IsABigramLanguage() {
		StructuralInference si = inference();
		si.getParameters().setK(2);
		StructuralGrammar grammar = si.process(Lists.newArrayList("ab", "bc"));
		assertTrue(grammar.validate("ab"));
		assertTrue(grammar.validate("bc"));
		assertTrue(grammar.validate("abc"), "k=2 chains observed bigrams");
		assertFalse(grammar.validate("ac"), "unobserved bigram accepted");
	}

	@Test
	public void emittedRegexIsASupersetOfTheLanguage() {
		StructuralInference si = inference();
		List<String> training = Lists.newArrayList(sequences);
		StructuralGrammar grammar = si.process(training);
		Pattern pattern = Pattern.compile(si.getContract().createRule(grammar));
		for (String word : sequences) {
			assertTrue(pattern.matcher(word).matches(), "regex rejects training word: " + word);
		}
		Random random = new Random(42);
		// words constructed inside the language must pass BOTH the exact
		// model and the emitted approximation (no false positives)
		for (int i = 0; i < 200; i++) {
			String word = inLanguageProbe(random, grammar, training);
			assertTrue(grammar.validate(word), "constructed word left the language: " + word);
			assertTrue(pattern.matcher(word).matches(), "regex false positive against the exact model: " + word);
		}
		// random probes: whenever the exact model accepts, the regex must too
		for (int i = 0; i < 500; i++) {
			String probe = probe(random, 1 + random.nextInt(15));
			if (grammar.validate(probe)) {
				assertTrue(pattern.matcher(probe).matches(), "regex false positive: " + probe);
			}
		}
		assertFalse(pattern.matcher("!!!!").matches(), "regex must not accept out-of-alphabet values");
	}

	@Test
	public void regexDepthCapBoundsTheRule() {
		StructuralInference si = inference();
		si.getParameters().setRegexDepth(2);
		List<String> training = Lists.newArrayList(sequences);
		StructuralGrammar grammar = si.process(training);
		String rule = si.getContract().createRule(grammar);
		// memorized short-word branches + one prefix-constrained branch
		assertTrue(rule.split("\\|").length <= 3, "too many branches: " + rule);
		Pattern pattern = Pattern.compile(rule);
		Random random = new Random(7);
		for (int i = 0; i < 200; i++) {
			String word = inLanguageProbe(random, grammar, training);
			assertTrue(grammar.validate(word));
			assertTrue(pattern.matcher(word).matches(), "capped regex false positive: " + word);
		}
	}

	/**
	 * Builds a word of the inferred language: start at an observed (k-1)-prefix,
	 * extend only through observed k-factors, stop on an observed suffix.
	 */
	private String inLanguageProbe(Random random, StructuralGrammar grammar, List<String> training) {
		int k = grammar.getK();
		String word = training.get(random.nextInt(training.size()));
		StringBuilder sb = new StringBuilder(word.substring(0, k - 1));
		for (int step = 0; step < 20; step++) {
			String tail = sb.substring(sb.length() - (k - 1));
			if (sb.length() >= k && grammar.getSuffixes().contains(tail)) {
				return sb.toString();
			}
			List<Character> next = new java.util.ArrayList<>();
			for (String factor : grammar.getFactors()) {
				if (factor.startsWith(tail)) {
					next.add(factor.charAt(k - 1));
				}
			}
			if (next.isEmpty()) {
				break;
			}
			sb.append(next.get(random.nextInt(next.size())));
		}
		return word;
	}

	@Test
	public void registryResolvesSimpleNameAndJsonConfig() {
		Object algorithm = Algorithms.createAlgorithm("StructuralInference", "src/test/resources/json/si.json");
		assertTrue(algorithm instanceof StructuralInference);
		StructuralInference si = (StructuralInference) algorithm;
		assertEquals(4, si.getParameters().getK());
		assertEquals(2, si.getParameters().getMinCount());
		assertEquals(6, si.getParameters().getRegexDepth());
	}

	@Test
	public void inferenceIsDeterministic() {
		StructuralGrammar first = inference().process(Lists.newArrayList(sequences));
		StructuralGrammar second = inference().process(Lists.newArrayList(sequences));
		assertEquals(first.toString(), second.toString());
		Random random = new Random(3);
		for (int i = 0; i < 100; i++) {
			String probe = probe(random, 1 + random.nextInt(12));
			assertEquals(first.validate(probe), second.validate(probe), probe);
		}
	}

	@Test
	public void emptyTrainingAcceptsNothing() {
		StructuralInference si = inference();
		StructuralGrammar grammar = si.process(List.of());
		assertFalse(grammar.validate("x"));
		assertEquals("", si.getContract().createRule(grammar));
	}

	private String probe(Random random, int len) {
		String alphabet = "abcdefghijklmnopqrstuvwxyz_";
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
		}
		return sb.toString();
	}
}