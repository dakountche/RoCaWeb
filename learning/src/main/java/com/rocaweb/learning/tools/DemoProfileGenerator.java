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
package com.rocaweb.learning.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA;
import com.rocaweb.learning.algorithms.alignment.pair.NeedlemanWunsch;
import com.rocaweb.learning.algorithms.statistical.AttributeCharacterDistribution;
import com.rocaweb.learning.algorithms.statistical.AttributeLength;
import com.rocaweb.learning.data.statistical.ALengthStatistics;
import com.rocaweb.learning.data.statistical.IdealisedCharacterDistribution;
import com.rocaweb.learning.parameters.AlignmentAParameters;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;
import com.rocaweb.learning.rules.Regex;

/**
 * Regenerates the demo WAF contract (docker/agent-coraza/rules/rocaweb.conf)
 * from a documented training corpus: one file per parameter, one value per
 * line ('#' comments and blank lines ignored).
 *
 * <p>
 * Every model of a parameter (alignment regex, Chebychev length, chi-square
 * character distribution) is learned from the SAME values, and the generator
 * refuses to emit a profile that rejects its own training data. The historical
 * demo profile was internally inconsistent (regex minimum length 28 vs length
 * mean 7.87), so every value violated at least one rule.
 *
 * <p>
 * The ICD rule is emitted only when the whole training set passes the
 * chi-square test at alpha=0.05 (the deployed Go operator's critical value):
 * high-entropy values (e.g. random passwords) have no stable per-value shape
 * and are covered by the regex and length contracts instead.
 *
 * <p>
 * Usage: {@code DemoProfileGenerator <corpusDir> <outputConf>} (see
 * {@code make demo-rules}).
 *
 * @author Djibrilla Amadou Kountche
 * @since 1.0.0
 */
public final class DemoProfileGenerator {

	/** Learned models of one parameter, exposed for consistency tests. */
	public static final class ParamProfile {
		public final Pattern regex;
		public final ALengthStatistics length;
		/** null when the ICD model does not cover the training set. */
		public final IdealisedCharacterDistribution icd;
		public final List<String> values;

		ParamProfile(Pattern regex, ALengthStatistics length, IdealisedCharacterDistribution icd, List<String> values) {
			this.regex = regex;
			this.length = length;
			this.icd = icd;
			this.values = values;
		}
	}

	public static final class Profile {
		public final String conf;
		public final Map<String, ParamProfile> params;

		Profile(String conf, Map<String, ParamProfile> params) {
			this.conf = conf;
			this.params = params;
		}
	}

	private DemoProfileGenerator() {
	}

	public static void main(String[] args) throws IOException {
		if (args.length != 2) {
			throw new IllegalArgumentException("Usage: DemoProfileGenerator <corpusDir> <outputConf>");
		}
		Profile profile = generate(Path.of(args[0]));
		Files.writeString(Path.of(args[1]), profile.conf, StandardCharsets.UTF_8);
		System.out.println("Wrote " + args[1] + " (" + profile.params.size() + " parameters)");
	}

	/** Learns and verifies the profile; throws if any contract rejects training data. */
	public static Profile generate(Path corpusDir) throws IOException {
		List<Path> files = new ArrayList<>();
		try (Stream<Path> list = Files.list(corpusDir)) {
			list.filter(Files::isRegularFile).sorted().forEach(files::add);
		}
		if (files.isEmpty()) {
			throw new IllegalArgumentException("No parameter files in " + corpusDir);
		}

		StringBuilder conf = new StringBuilder();
		conf.append("# RoCaWeb demo contract rules (Juice Shop demo), regenerated from\n");
		conf.append("# docker/agent-coraza/training/ by DemoProfileGenerator (make demo-rules).\n");
		conf.append("# All models of a parameter are learned from the same values and verified\n");
		conf.append("# to accept the whole training set. ARGS rules run in phase:2 (request body).\n");
		conf.append("# Blocking behaviour is controlled by SEC_RULE_ENGINE (DetectionOnly by default).\n\n");

		Map<String, ParamProfile> params = new LinkedHashMap<>();
		int ruleId = 1001;
		for (Path file : files) {
			String param = file.getFileName().toString();
			List<String> values = readValues(file);
			if (values.size() < 2) {
				throw new IllegalArgumentException(param + ": need at least 2 training values");
			}

			// Alignment regex (same scoring as the reference amaa.json config).
			NeedlemanWunsch nw = new NeedlemanWunsch();
			AlignmentAParameters ap = new AlignmentAParameters();
			ap.setMatch(1.0);
			ap.setMismatch(-1.0);
			ap.setPenalty(-2.0);
			nw.setParameters(ap);
			nw.setGapCharacter('\u00a4');
			MultipleAlignmentParameters mp = new MultipleAlignmentParameters();
			mp.setPairAlignmentAlgorithm(nw);
			AMAA amaa = new AMAA(nw, mp);
			String regex = new Regex(amaa).createRule(amaa.process(new ArrayList<>(values)));
			if (regex.contains("\"")) {
				throw new IllegalStateException(param + ": regex contains a double quote, unsafe for the conf");
			}
			Pattern pattern = Pattern.compile(regex);
			for (String value : values) {
				if (!pattern.matcher(value).matches()) {
					throw new IllegalStateException(param + ": alignment regex rejects training value: " + value);
				}
			}

			// Chebychev length contract (learned threshold covers the training set).
			ALengthStatistics length = new AttributeLength().process(values);
			for (String value : values) {
				if (!length.validate(value)) {
					throw new IllegalStateException(param + ": length model rejects training value: " + value);
				}
			}

			// Chi-square ICD: emitted only with full training coverage.
			IdealisedCharacterDistribution icd = new AttributeCharacterDistribution(values).getIcd();
			boolean icdCovers = true;
			for (String value : values) {
				try {
					if (icd.kruegelEtAlTestModel(value) < 0.05) {
						icdCovers = false;
						break;
					}
				} catch (Exception e) {
					icdCovers = false;
					break;
				}
			}

			// Anchored like ModSecurityFormat's !@rx operand (^rule$):
			// unanchored @rx would match substrings of over-long values.
			conf.append(String.format(Locale.US,
					"SecRule ARGS:%s \"!@rx ^%s$\" \"phase:2,id:%d,deny,status:406,log,auditlog\"%n", param, regex,
					ruleId++));
			conf.append(String.format(Locale.US,
					"SecRule &ARGS:%s \"@ge 1\" \"phase:2,id:%d,chain,setvar:TX.mean=%.3f,setvar:TX.std=%.3f,"
							+ "setvar:TX.threshold=%.3f,setvar:TX.name=%s,deny,status:406,log,auditlog\"%n",
					param, ruleId++, length.getMean(), length.getStandarddeviation(), length.getThreshold(), param));
			conf.append("SecRule ARGS \"@rocawebLength\" \"phase:2\"\n");
			if (icdCovers) {
				StringBuilder tx = new StringBuilder();
				double[] bins = icd.getBins();
				for (int i = 0; i < bins.length; i++) {
					tx.append(String.format(Locale.US, "setvar:TX.icd%d=%.6f,", i, bins[i]));
				}
				conf.append(String.format(Locale.US,
						"SecRule &ARGS:%s \"@ge 1\" \"phase:2,id:%d,chain,%ssetvar:TX.name=%s,"
								+ "deny,status:406,log,auditlog\"%n",
						param, ruleId++, tx, param));
				conf.append("SecRule ARGS \"@rocawebCharDist\" \"phase:2\"\n");
			} else {
				conf.append(String.format(
						"# ICD skipped for %s: high-entropy values, no stable per-value character shape.%n", param));
				System.out.println("ICD skipped for " + param + " (training coverage incomplete)");
			}
			conf.append('\n');
			params.put(param, new ParamProfile(pattern, length, icdCovers ? icd : null, values));
		}
		return new Profile(conf.toString(), params);
	}

	private static List<String> readValues(Path file) throws IOException {
		List<String> values = new ArrayList<>();
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
				values.add(trimmed);
			}
		}
		return values;
	}
}