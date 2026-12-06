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
package com.rocaweb.evaluation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.rocaweb.learning.algorithms.AbstractELKIAlgorithm;
import com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA;
import com.rocaweb.learning.algorithms.alignment.pair.NeedlemanWunsch;
import com.rocaweb.learning.algorithms.clustering.DBSCANClusterer;
import com.rocaweb.learning.algorithms.grammatical.StructuralInference;
import com.rocaweb.learning.algorithms.grammatical.TokenFinder;
import com.rocaweb.learning.data.grammatical.StructuralGrammar;
import com.rocaweb.learning.data.statistical.ALengthStatistics;
import com.rocaweb.learning.data.statistical.IdealisedCharacterDistribution;
import com.rocaweb.learning.data.statistical.QLengthStatistics;
import com.rocaweb.learning.parameters.AlignmentAParameters;
import com.rocaweb.learning.parameters.MultipleAlignmentParameters;
import com.rocaweb.learning.rules.Regex;

/**
 * Reproducible evaluation harness for the learned contract validators
 * (roadmap follow-up: make the science trustworthy).
 *
 * Generates labelled synthetic traffic from each learned model (normal
 * samples drawn from the model, abnormal samples drawn outside it plus
 * classic attack payloads), runs the real Java validators over it and
 * reports precision / recall / F1 / accuracy per family.
 *
 * Deterministic for a given seed, so runs are comparable and CI can assert
 * quality thresholds. Families: Chebychev length, chi-square character
 * distribution (fixed6 and Freedman-Diaconis), clustered per-cluster length,
 * 3-sigma quality control and token-list membership — the latter two mirror
 * the Go rocawebQuality/rocawebTokens operators deployed in the Coraza agent.
 */
public final class EvaluationHarness {

	/** Confusion counts and derived metrics for one validator family. */
	public static final class Result {
		public final String family;
		public final long tp, fp, tn, fn;

		Result(String family, long tp, long fp, long tn, long fn) {
			this.family = family;
			this.tp = tp;
			this.fp = fp;
			this.tn = tn;
			this.fn = fn;
		}

		public double precision() {
			return tp + fp == 0 ? 1.0 : (double) tp / (tp + fp);
		}

		public double recall() {
			return tp + fn == 0 ? 1.0 : (double) tp / (tp + fn);
		}

		public double f1() {
			double p = precision(), r = recall();
			return p + r == 0 ? 0.0 : 2 * p * r / (p + r);
		}

		public double accuracy() {
			long n = tp + fp + tn + fn;
			return n == 0 ? 1.0 : (double) (tp + tn) / n;
		}
	}

	private static final String[] ATTACKS = {
			"' OR '1'='1", "<script>alert(1)</script>", "../../etc/passwd",
			"admin'--", "%3Cscript%3Ealert(1)%3C/script%3E", "1; DROP TABLE users",
			"<img src=x onerror=alert(1)>", "....//....//etc/shadow",
	};

	private final Random random;
	private final int samples;

	public EvaluationHarness(long seed, int samples) {
		this.random = new Random(seed);
		this.samples = samples;
	}

	public List<Result> run() {
		List<Result> results = new ArrayList<>();
		results.add(lengthFamily());
		results.add(charDistFamily());
		results.add(clusteredFamily());
		results.add(charDistFdFamily());
		results.add(qualityFamily());
		results.add(tokensFamily());
		return results;
	}

	/**
	 * Quality control: two-sided 3-sigma length check (QLengthStatistics,
	 * matching the Go rocawebQuality operator: anomalous iff |len-mean| > 3*std).
	 */
	private Result qualityFamily() {
		QLengthStatistics model = new QLengthStatistics(10.0, 2.0);

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			// normal: within 2.5 sigma (margin inside the 3-sigma window)
			int len = (int) Math.round(10 + random.nextGaussian() * 2);
			len = Math.max(5, Math.min(15, len));
			String normal = randomString(len);
			if (model.validate(normal)) {
				tn++;
			} else {
				fp++;
			}
			// abnormal: beyond 3.5 sigma on either side, or long attack payloads
			String abnormal;
			if (i % 2 == 0) {
				int deviation = 7 + random.nextInt(40);
				int alen = i % 4 == 0 ? 10 + deviation : Math.max(1, 10 - deviation);
				abnormal = randomString(alen);
			} else {
				abnormal = ATTACKS[random.nextInt(ATTACKS.length)] + randomString(40 + random.nextInt(40));
			}
			if (model.validate(abnormal)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("quality-3sigma", tp, fp, tn, fn);
	}

	/**
	 * Token finder: the learned token list (TokenFinder on a repeating
	 * vocabulary) with case-insensitive membership, matching the Go
	 * rocawebTokens operator. Anomalies use a disjoint alphabet so they can
	 * never collide with the vocabulary.
	 */
	private Result tokensFamily() {
		String[] vocabulary = { "login", "logout", "users", "logs", "edit_event", "delete_event", "add_event" };
		List<String> training = new ArrayList<>();
		for (int r = 0; r < 8; r++) {
			for (String word : vocabulary) {
				training.add(word);
			}
		}
		java.util.Collections.shuffle(training, random);
		List<String> tokens = new TokenFinder().process(training);
		if (tokens.isEmpty()) {
			throw new IllegalStateException("TokenFinder discovered no tokens on a repeating vocabulary");
		}

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			// normal: a vocabulary word with random casing (the operator folds case)
			String word = vocabulary[random.nextInt(vocabulary.length)];
			StringBuilder normal = new StringBuilder();
			for (int c = 0; c < word.length(); c++) {
				char ch = word.charAt(c);
				normal.append(random.nextBoolean() ? Character.toUpperCase(ch) : ch);
			}
			if (containsIgnoreCase(tokens, normal.toString())) {
				tn++;
			} else {
				fp++;
			}
			// abnormal: out-of-vocabulary values over a disjoint alphabet, or attacks
			String abnormal = i % 2 == 0 ? disjointString(3 + random.nextInt(10))
					: ATTACKS[random.nextInt(ATTACKS.length)];
			if (containsIgnoreCase(tokens, abnormal)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("tokens-membership", tp, fp, tn, fn);
	}

	private boolean containsIgnoreCase(List<String> tokens, String value) {
		for (String token : tokens) {
			if (token.equalsIgnoreCase(value)) {
				return true;
			}
		}
		return false;
	}

	/** Digits and x/y/z: cannot collide with the action-word vocabulary. */
	private String disjointString(int len) {
		String alphabet = "0123456789xyz";
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
		}
		return sb.toString();
	}

	/**
	 * Report-only comparisons (not subject to the quality gates): structural
	 * inference (k-TSS) vs multiple-sequence alignment (AMAA) on the same
	 * labelled corpus, and fixed6 vs Freedman-Diaconis ICD binning on the same
	 * varied-shape corpus. The point is the precision/recall trade-off, not a
	 * pass/fail verdict: alignment generalizes positionally (permissive),
	 * k-TSS generalizes structurally (strict).
	 */
	public List<Result> comparison() {
		List<Result> results = new ArrayList<>();

		String[] words = { "login", "logs", "edit_event", "delete_event", "add_event", "users", "logout", "log",
				"mats" };
		List<String> training = new ArrayList<>();
		for (int r = 0; r < 5; r++) {
			for (String w : words) {
				training.add(w);
			}
		}
		StructuralGrammar grammar = new StructuralInference().process(training);

		// AMAA without a config file: default pair-alignment parameters
		NeedlemanWunsch nw = new NeedlemanWunsch();
		nw.setParameters(new AlignmentAParameters());
		MultipleAlignmentParameters mp = new MultipleAlignmentParameters();
		mp.setPairAlignmentAlgorithm(nw);
		AMAA amaa = new AMAA(nw, mp);
		Iterable<String> aligned = amaa.process(new ArrayList<>(training));
		Regex regex = new Regex(amaa);

		long ktp = 0, kfp = 0, ktn = 0, kfn = 0;
		long atp = 0, afp = 0, atn = 0, afn = 0;
		for (int i = 0; i < samples; i++) {
			String normal = words[random.nextInt(words.length)];
			if (grammar.validate(normal)) {
				ktn++;
			} else {
				kfp++;
			}
			if (regex.validate(normal, aligned)) {
				atn++;
			} else {
				afp++;
			}
			String abnormal = i % 2 == 0 ? randomString(3 + random.nextInt(10))
					: ATTACKS[random.nextInt(ATTACKS.length)];
			if (grammar.validate(abnormal)) {
				kfn++;
			} else {
				ktp++;
			}
			if (regex.validate(abnormal, aligned)) {
				afn++;
			} else {
				atp++;
			}
		}
		results.add(new Result("ktss-structural", ktp, kfp, ktn, kfn));
		results.add(new Result("amaa-alignment", atp, afp, atn, afn));

		// Single-shape corpus with small count jitter: the two strategies bin
		// proportions differently (rank ranges vs value widths), so their
		// false-positive behavior on near-model traffic differs (report-only).
		List<String> varied = new ArrayList<>();
		for (int i = 0; i < samples; i++) {
			varied.add(jitteredPatternedString(2 + random.nextInt(3)));
		}
		IdealisedCharacterDistribution fixed = new IdealisedCharacterDistribution(varied);
		IdealisedCharacterDistribution fd = new IdealisedCharacterDistribution(varied);
		fd.setBinning("fd");
		long ftp = 0, ffp = 0, ftn = 0, ffn = 0;
		long dtp = 0, dfp = 0, dtn = 0, dfn = 0;
		for (int i = 0; i < samples; i++) {
			String normal = jitteredPatternedString(2 + random.nextInt(3));
			if (fixed.validate(normal)) {
				ftn++;
			} else {
				ffp++;
			}
			if (fd.validate(normal)) {
				dtn++;
			} else {
				dfp++;
			}
			String abnormal = i % 2 == 0 ? repeat('a', 30 + random.nextInt(40))
					: repeat('a', 30 + random.nextInt(20)) + randomString(5);
			if (fixed.validate(abnormal)) {
				ffn++;
			} else {
				ftp++;
			}
			if (fd.validate(abnormal)) {
				dfn++;
			} else {
				dtp++;
			}
		}
		results.add(new Result("icd-fixed6", ftp, ffp, ftn, ffn));
		results.add(new Result("icd-fd", dtp, dfp, dtn, dfn));
		return results;
	}

	/**
	 * Chi-square ICD with Freedman-Diaconis binning. The corpus has a stable
	 * unequal character shape (proportions 0.3/0.2/0.2/0.1/0.1/0.1) so the FD
	 * width is non-degenerate (unlike flat distributions, which fall back to
	 * fixed6) while normals keep the trained shape, as in the fixed6 family.
	 */
	private Result charDistFdFamily() {
		List<String> training = new ArrayList<>();
		for (int i = 0; i < samples; i++) {
			training.add(patternedString(2 + random.nextInt(3)));
		}
		IdealisedCharacterDistribution model = new IdealisedCharacterDistribution(training);
		model.setBinning("fd");

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			String normal = patternedString(2 + random.nextInt(3));
			if (model.validate(normal)) {
				tn++;
			} else {
				fp++;
			}
			String abnormal = i % 2 == 0 ? repeat('a', 30 + random.nextInt(40))
					: repeat('a', 30 + random.nextInt(20)) + randomString(5);
			if (model.validate(abnormal)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("chardist-fd", tp, fp, tn, fn);
	}

	/** Fixed unequal shape: a×6, b×4, c×4, d×2, e×2, f×2, repeated. */
	private String patternedString(int reps) {
		StringBuilder sb = new StringBuilder();
		for (int r = 0; r < reps; r++) {
			sb.append(repeat('a', 6)).append(repeat('b', 4)).append(repeat('c', 4)).append(repeat('d', 2))
					.append(repeat('e', 2)).append(repeat('f', 2));
		}
		return sb.toString();
	}

	/**
	 * Patterned shape with 1-3 random +/-1 count transfers between characters:
	 * normals stay close to the trained shape without being identical to it.
	 */
	private String jitteredPatternedString(int reps) {
		int[] counts = { 6 * reps, 4 * reps, 4 * reps, 2 * reps, 2 * reps, 2 * reps };
		int transfers = 1 + random.nextInt(3);
		for (int t = 0; t < transfers; t++) {
			int donor = random.nextInt(counts.length);
			int receiver = random.nextInt(counts.length);
			if (donor == receiver || counts[donor] < 2) {
				continue;
			}
			counts[donor]--;
			counts[receiver]++;
		}
		StringBuilder sb = new StringBuilder();
		for (int c = 0; c < counts.length; c++) {
			sb.append(repeat((char) ('a' + c), counts[c]));
		}
		return sb.toString();
	}

	/** Chebychev length contract (demo model: mean 7.87, std 2.502, thr 0.1). */
	private Result lengthFamily() {
		ALengthStatistics model = new ALengthStatistics(7.87, 2.502);
		model.setTreshold(0.1);

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			// normal: lengths within 3 sigma of the mean
			int len = Math.max(1, (int) Math.round(7.87 + random.nextGaussian() * 2.502));
			len = Math.min(len, (int) Math.round(7.87 + 3 * 2.502));
			String normal = randomString(len);
			if (model.validate(normal)) {
				tn++;
			} else {
				fp++;
			}
			// abnormal: far-out lengths and attack payloads
			String abnormal = i % 2 == 0
					? randomString((int) Math.round(7.87 + (4 + random.nextInt(30)) * 2.502))
					: ATTACKS[random.nextInt(ATTACKS.length)] + randomString(40 + random.nextInt(40));
			if (model.validate(abnormal)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("length-chebychev", tp, fp, tn, fn);
	}

	/** Chi-square idealised character distribution contract. */
	private Result charDistFamily() {
		List<String> training = new ArrayList<>();
		for (int i = 0; i < samples; i++) {
			training.add(balancedString(6));
		}
		IdealisedCharacterDistribution model = new IdealisedCharacterDistribution(training);
		model.setTreshold(0.05);

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			String normal = balancedString(6);
			if (model.validate(normal)) {
				tn++;
			} else {
				fp++;
			}
			// abnormal: skewed character distributions. The ICD model compares
			// distribution SHAPE (binned sorted counts), so uniform-random
			// payloads are out of its design scope (CRS/other families cover
			// those); anomalies here are single-char or heavily biased strings
			// with >= 30 chars for statistical power.
			String abnormal = i % 2 == 0
					? repeat('a', 30 + random.nextInt(40))
					: repeat('a', 30 + random.nextInt(20)) + randomString(5);
			if (model.validate(abnormal)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("chardist-chi2", tp, fp, tn, fn);
	}

	/**
	 * Clustered traffic: two planted traffic groups (short lowercase words,
	 * long digit strings) are partitioned with ELKI DBSCAN, a Chebychev length
	 * contract is learned per cluster, and test values are routed to the
	 * nearest cluster centroid in the DBSCAN feature space. Measures the
	 * clustering + per-cluster validation pipeline end to end.
	 */
	private Result clusteredFamily() {
		int n = Math.min(samples, 200);
		List<String> groupA = new ArrayList<>();
		List<String> groupB = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			groupA.add(randomString(clampedLength(4, 1)));
			groupB.add(digitString(clampedLength(12, 1)));
		}
		List<String> training = new ArrayList<>(groupA);
		training.addAll(groupB);

		Set<Set<String>> clusters = new DBSCANClusterer().process(training);
		if (clusters.size() != 2 || !clusters.contains(new HashSet<>(groupA))
				|| !clusters.contains(new HashSet<>(groupB))) {
			throw new IllegalStateException("DBSCAN did not recover the planted traffic clusters");
		}

		double maxLength = 1;
		for (String s : training) {
			maxLength = Math.max(maxLength, s.length());
		}
		List<double[]> centroids = new ArrayList<>();
		List<ALengthStatistics> models = new ArrayList<>();
		for (Set<String> cluster : clusters) {
			double[] centroid = new double[5];
			double mean = 0;
			for (String s : cluster) {
				double[] f = AbstractELKIAlgorithm.featureVector(s, maxLength);
				for (int d = 0; d < centroid.length; d++) {
					centroid[d] += f[d] / cluster.size();
				}
				mean += (double) s.length() / cluster.size();
			}
			double variance = 0;
			for (String s : cluster) {
				variance += (s.length() - mean) * (s.length() - mean) / cluster.size();
			}
			ALengthStatistics model = new ALengthStatistics(mean, Math.sqrt(variance));
			model.setTreshold(0.1);
			centroids.add(centroid);
			models.add(model);
		}

		long tp = 0, fp = 0, tn = 0, fn = 0;
		for (int i = 0; i < samples; i++) {
			int group = i % 2;
			String normal = group == 0 ? randomString(clampedLength(4, 1)) : digitString(clampedLength(12, 1));
			if (routeAndValidate(normal, centroids, models, maxLength)) {
				tn++;
			} else {
				fp++;
			}
			// abnormal: far-out lengths for the planted group, or attack
			// payloads with a long suffix (rejected by every length contract)
			String abnormal;
			if (i % 4 < 2) {
				int mean = group == 0 ? 4 : 12;
				int len = mean + 4 + random.nextInt(30);
				abnormal = group == 0 ? randomString(len) : digitString(len);
			} else {
				abnormal = ATTACKS[random.nextInt(ATTACKS.length)] + randomString(40 + random.nextInt(40));
			}
			if (routeAndValidate(abnormal, centroids, models, maxLength)) {
				fn++;
			} else {
				tp++;
			}
		}
		return new Result("clustered-length", tp, fp, tn, fn);
	}

	/** Routes a value to the nearest cluster centroid and validates it there. */
	private boolean routeAndValidate(String value, List<double[]> centroids, List<ALengthStatistics> models,
			double maxLength) {
		double[] f = AbstractELKIAlgorithm.featureVector(value, maxLength);
		int best = 0;
		double bestDistance = Double.MAX_VALUE;
		for (int c = 0; c < centroids.size(); c++) {
			double distance = 0;
			for (int d = 0; d < f.length; d++) {
				double delta = f[d] - centroids.get(c)[d];
				distance += delta * delta;
			}
			if (distance < bestDistance) {
				bestDistance = distance;
				best = c;
			}
		}
		return models.get(best).validate(value);
	}

	/** Length ~ N(mean, std), clamped to +/- 2 sigma (estimation-safe). */
	private int clampedLength(int mean, int std) {
		int len = (int) Math.round(mean + random.nextGaussian() * std);
		return Math.max(mean - 2 * std, Math.min(mean + 2 * std, len));
	}

	private String digitString(int len) {
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append((char) ('0' + random.nextInt(10)));
		}
		return sb.toString();
	}

	private String randomString(int len) {
		StringBuilder sb = new StringBuilder(len);
		for (int i = 0; i < len; i++) {
			sb.append((char) ('a' + random.nextInt(26)));
		}
		return sb.toString();
	}

	/** k distinct characters, equally frequent: matches a flat ICD model. */
	private String balancedString(int k) {
		StringBuilder sb = new StringBuilder();
		int reps = 2 + random.nextInt(4);
		for (int r = 0; r < reps; r++) {
			for (int c = 0; c < k; c++) {
				sb.append((char) ('a' + c));
			}
		}
		return sb.toString();
	}

	private static String repeat(char c, int n) {
		StringBuilder sb = new StringBuilder(n);
		for (int i = 0; i < n; i++) {
			sb.append(c);
		}
		return sb.toString();
	}

	public static String markdown(List<Result> results, long seed, int samples) {
		StringBuilder sb = new StringBuilder();
		sb.append("# RoCaWeb validator evaluation\n\n");
		sb.append("seed=").append(seed).append(", samples per class=").append(samples).append("\n\n");
		sb.append("| family | precision | recall | F1 | accuracy | TP | FP | TN | FN |\n");
		sb.append("|---|---|---|---|---|---|---|---|---|\n");
		for (Result r : results) {
			sb.append(String.format("| %s | %.4f | %.4f | %.4f | %.4f | %d | %d | %d | %d |%n",
					r.family, r.precision(), r.recall(), r.f1(), r.accuracy(), r.tp, r.fp, r.tn, r.fn));
		}
		return sb.toString();
	}

	/** Report-only comparison section (k-TSS vs AMAA, fixed6 vs FD binning). */
	public static String comparisonMarkdown(List<Result> comparison, long seed, int samples) {
		StringBuilder sb = new StringBuilder();
		sb.append("\n## Strategy comparisons (report-only, not gated)\n\n");
		sb.append("Same labelled corpora, seed=").append(seed).append(", samples per class=").append(samples)
				.append(". k-TSS accepts only observed local structure; AMAA generalizes positionally.\n\n");
		sb.append("| family | precision | recall | F1 | accuracy | TP | FP | TN | FN |\n");
		sb.append("|---|---|---|---|---|---|---|---|---|\n");
		for (Result r : comparison) {
			sb.append(String.format("| %s | %.4f | %.4f | %.4f | %.4f | %d | %d | %d | %d |%n",
					r.family, r.precision(), r.recall(), r.f1(), r.accuracy(), r.tp, r.fp, r.tn, r.fn));
		}
		return sb.toString();
	}

	public static void main(String[] args) throws Exception {
		long seed = 42;
		int samples = 500;
		String out = null;
		for (int i = 0; i < args.length; i++) {
			switch (args[i]) {
			case "--seed":
				seed = Long.parseLong(args[++i]);
				break;
			case "--samples":
				samples = Integer.parseInt(args[++i]);
				break;
			case "--out":
				out = args[++i];
				break;
			default:
				throw new IllegalArgumentException("Unknown option: " + args[i]);
			}
		}
		List<Result> results = new EvaluationHarness(seed, samples).run();
		List<Result> comparison = new EvaluationHarness(seed, samples).comparison();
		String report = markdown(results, seed, samples) + comparisonMarkdown(comparison, seed, samples);
		System.out.print(report);
		if (out != null) {
			java.nio.file.Files.write(java.nio.file.Paths.get(out), report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		}
	}
}
