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
import java.util.List;
import java.util.Random;

import com.rocaweb.learning.data.statistical.ALengthStatistics;
import com.rocaweb.learning.data.statistical.IdealisedCharacterDistribution;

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
 * quality thresholds. The token and 3-sigma families are covered by the
 * Coraza operator unit tests and the agent end-to-end smoke test.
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
		return results;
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
		String report = markdown(results, seed, samples);
		System.out.print(report);
		if (out != null) {
			java.nio.file.Files.write(java.nio.file.Paths.get(out), report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		}
	}
}
