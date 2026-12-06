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
package com.rocaweb.learning.data.statistical;

import java.util.List;
import java.util.Locale;

import org.hipparchus.stat.Frequency;
import org.hipparchus.stat.inference.InferenceTestUtils;

import com.rocaweb.learning.exceptions.CharacterDistribitonSizeException;
import com.rocaweb.learning.validation.statistical.ChiSquare;

/**
 * 
 * Represents a the "normal" characters distribution. It is assume that all the
 * sequences are driven from a grammar. If we have all the production of this
 * grammar the IdelisedCharater distribution will represent them.
 *
 * @author Djibrilla Amadou Kountche
 * 
 * @since 1.0.0
 */

public final class IdealisedCharacterDistribution extends AbstractDistribution {

	private int numberOfBins = 6;

	private double epsilon = 0.000001;

	private double threshold = 0.25;

	/** Binning strategy: "fixed6" (Kruegel et al.) or "fd" (Freedman-Diaconis). */
	private String binning = "fixed6";

	/** Freedman-Diaconis parameters, derived from the training distribution. */
	private double fdMin;
	private double fdWidth;
	private int fdBinCount;
	private boolean fdReady;

	public IdealisedCharacterDistribution(List<String> sequences) {
		super(sequences);
	}

	/**
	 * Selects the binning strategy. "fd" bins the sorted character proportions by
	 * value width (h = 2*IQR*n^(-1/3)) instead of the fixed rank ranges of
	 * Kruegel et al.; degenerate training distributions (fewer than 4 distinct
	 * characters, zero IQR) fall back to "fixed6". The default stays "fixed6"
	 * so emitted rules keep their historical semantics.
	 *
	 * @param binning
	 *            "fixed6" or "fd".
	 */
	public void setBinning(String binning) {
		this.binning = "fd".equalsIgnoreCase(binning) ? "fd" : "fixed6";
		this.fdReady = false;
	}

	public String getBinning() {
		return binning;
	}

	public double[] getBins() {
		return getBins(getFrequency(), 1);
	}

	/**
	 * Create bins for a given character distribution.
	 * 
	 * @param characterDistribution
	 *            the frequencies of the characters.
	 * @param k
	 *            is the number of sequences.
	 * @return an array of k values corresponding to the mean value of the element
	 *         of each bin.
	 */
	public double[] getBins(Frequency characterDistribution, int k) {

		List<Double> values = CharacterDistribution.getValues(characterDistribution, k);

		if ("fd".equals(binning)) {
			if (!fdReady) {
				initializeFreedmanDiaconis();
			}
			if (fdBinCount > 0) {
				return freedmanDiaconisBins(values);
			}
			// degenerate training distribution: historical fixed6 fallback
		}
		return fixed6Bins(values);
	}

	private double[] fixed6Bins(List<Double> values) {
		double[] bins = new double[numberOfBins];

		if (values.size() == numberOfBins) {

			for (int i = 0; i < values.size(); i++) {
				bins[i] = values.get(i);
			}
		} else {
			bins[0] = values.get(0);
			bins[1] = sum(values, 1, 3);
			bins[2] = sum(values, 4, 6);
			bins[3] = sum(values, 7, 11);
			bins[4] = sum(values, 12, 15);
			bins[5] = sum(values, 16, values.size());
		}

		return bins;
	}

	/**
	 * Bins proportions by value width using the Freedman-Diaconis rule. The bin
	 * edges come from the training distribution so expected and observed vectors
	 * stay comparable; out-of-range observed values are clamped to the edge bins.
	 */
	private double[] freedmanDiaconisBins(List<Double> values) {
		double[] bins = new double[fdBinCount];
		for (double value : values) {
			int index = (int) Math.floor((value - fdMin) / fdWidth);
			index = Math.max(0, Math.min(fdBinCount - 1, index));
			bins[index] += value;
		}
		for (int i = 0; i < bins.length; i++) {
			if (bins[i] == 0.0) {
				bins[i] = epsilon;
			}
		}
		return bins;
	}

	/** Derives the FD width and bin count from the training proportions. */
	private void initializeFreedmanDiaconis() {
		fdReady = true;
		fdBinCount = 0;
		List<Double> modelValues = CharacterDistribution.getValues(getFrequency(), 1);
		int n = modelValues.size();
		if (n < 4) {
			return;
		}
		double[] array = new double[n];
		for (int i = 0; i < n; i++) {
			array[i] = modelValues.get(i);
		}
		org.hipparchus.stat.descriptive.rank.Percentile percentile = new org.hipparchus.stat.descriptive.rank.Percentile();
		double iqr = percentile.evaluate(array, 75) - percentile.evaluate(array, 25);
		double width = 2 * iqr * Math.pow(n, -1.0 / 3.0);
		double max = modelValues.get(0);
		double min = modelValues.get(n - 1);
		if (width <= 0 || max <= min) {
			return;
		}
		fdMin = min;
		fdWidth = width;
		fdBinCount = Math.min(64, Math.max(1, (int) Math.ceil((max - min) / width)));
	}

	/**
	 * Realizes the test as describe by {@see Kruegel et al.}
	 * 
	 * @param observedValue
	 *            the sequence to test
	 * @return the p-value of the KHI2 test representing the probability that the
	 *         observed value is normal.
	 * 
	 * @throws CharacterDistribitonSizeException
	 */
	public double kruegelEtAlTestModel(String observedValue) throws CharacterDistribitonSizeException {

		double[] expected = getBins();
		double[] observed = getBins(CharacterDistribution.createFrequency(observedValue), 1);
		int multi = observedValue.length();

		expected = this.getLengths(expected, multi);
		observed = this.getLengths(observed, multi);

		return ChiSquare.chiSquareTest(expected, observed);
	}

	private double[] getLengths(double[] values, int multi) {
		double[] occurencies = new double[values.length];

		for (int i = 0; i < values.length; i++) {
			occurencies[i] = values[i] * multi;
		}
		return occurencies;

	}

	private double sum(List<Double> values, int i, int j) {
		double sumOfValues = 0;
		double value = 0;
		for (int k = i; k <= j; k++) {
			if (k >= values.size())
				value = 0;
			else
				value = values.get(k);
			sumOfValues += value;
		}
		if (sumOfValues == 0.0)
			sumOfValues = epsilon;
		return sumOfValues;
	}

	@Override
	public String toString() {
		StringBuilder chaine = new StringBuilder();

		int i = 0;
		for (double value : getBins()) {
			String formetedValue = String.format(Locale.US, "icd%d=%f", i++, value);
			if (chaine.toString().isEmpty())
				chaine.append(formetedValue);
			else
				chaine.append("," + formetedValue);
		}

		logger.trace(this.getCharacterDistribution().getFrequency());
		logger.info(this.getTreshold());
		return chaine.toString();

	}

	@Override
	public boolean validate(String sequence) {
		try {
			double[] expected = getBins();
			double[] observed = getBins(CharacterDistribution.createFrequency(sequence), 1);
			int multi = sequence.length();

			expected = this.getLengths(expected, multi);
			observed = this.getLengths(observed, multi);

			// chiSquareTest(expected, observed, alpha) returns true when the
			// null hypothesis (same distribution) is REJECTED, i.e. when the
			// sequence is anomalous. The Validation contract is true=normal,
			// so negate it (this was inverted before).
			return !InferenceTestUtils.chiSquareTest(expected, ChiSquare.getLong(observed), this.getAlpha());
		} catch (Exception e) {
			logger.error(e.getMessage());
			return false;
		}

	}

	/**
	 * @param treshold
	 */
	public void setTreshold(double treshold) {
		this.threshold = treshold;

	}

	public double getTreshold() {
		return this.threshold;
	}

}
