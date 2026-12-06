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
package com.rocaweb.learning.validation.statistical;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Implement the Chebychev inequality.
 * 
 * This inequality put a bound between a value and the mean of observed values.
 * 
 *
 * @author Djibrilla Amadou Kountche
 * 
 * @since 1.0.0
 *
 */

public class Chebychev {

	private static Logger logger = LogManager.getLogger(Chebychev.class);

	/**
	 * 
	 * @return
	 */
	public static double getAnomalyProbability(double mean, double std, double current) {

		// Chebychev upper bound on the probability of observing a deviation
		// this large: P(|X-mean| >= d) <= std^2 / d^2. Small value => the
		// length is anomalous. One-sided like the Lua/Go validators: values
		// at or below the mean are always considered normal.
		// (The previous ((current-mean)/std)^2 form was inverted: it flagged
		// near-mean lengths as anomalous and let outliers pass.)
		if (current <= mean) {
			return 1.0;
		}
		double bound = std / (current - mean);
		double proba = bound * bound;
		logger.trace(proba);
		return proba;
	}

}
