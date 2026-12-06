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
package com.rocaweb.learning.parameters;

import com.rocaweb.commons.configuration.IConfiguration;

/**
 * Parameters of the k-TSS structural inference: the factor length k, the
 * minimum factor count (noise filter) and the depth cap of the emitted regex
 * approximation.
 *
 * @author Djibrilla Amadou Kountche
 * @since 1.0.0
 */
public class StructuralInferenceParameters extends AlgorithmParameters {

	/** Factor length of the k-testable string set (at least 2). */
	private int k = 3;

	/** Minimum occurrences for a k-factor to be kept. */
	private int minCount = 1;

	/** Depth cap of the per-position character-class regex approximation. */
	private int regexDepth = 8;

	public StructuralInferenceParameters() {

	}

	public StructuralInferenceParameters(String configFileName) {
		if (configFileName != null) {
			this.loadConfig(configFileName);
		}
	}

	public int getK() {
		return k;
	}

	public void setK(int k) {
		this.k = Math.max(2, k);
	}

	public int getMinCount() {
		return minCount;
	}

	public void setMinCount(int minCount) {
		this.minCount = Math.max(1, minCount);
	}

	public int getRegexDepth() {
		return regexDepth;
	}

	public void setRegexDepth(int regexDepth) {
		this.regexDepth = Math.max(1, regexDepth);
	}

	@Override
	public String printParameters() {
		String message = super.printParameters();
		message += String.format(format, "# k", k);
		message += String.format(format, "# minCount", minCount);
		message += String.format(format, "# regexDepth", regexDepth);
		return message;
	}

	@Override
	public String toString() {
		return super.toString() + String.format("k: %s, minCount: %s, regexDepth: %s", k, minCount, regexDepth);
	}

	@Override
	protected void specificConfig(IConfiguration config) {
		if (config.containsKey("k")) {
			setK(config.getInt("k"));
		}
		if (config.containsKey("minCount")) {
			setMinCount(config.getInt("minCount"));
		}
		if (config.containsKey("regexDepth")) {
			setRegexDepth(config.getInt("regexDepth"));
		}
	}

}