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
package com.rocaweb.learning.algorithms;

import java.util.List;

import de.lmu.ifi.dbs.elki.database.Database;
import de.lmu.ifi.dbs.elki.database.StaticArrayDatabase;
import de.lmu.ifi.dbs.elki.datasource.ArrayAdapterDatabaseConnection;

/**
 * Base class for algorithms backed by the embedded ELKI library. Provides the
 * feature extraction shared by the clustering algorithms and the construction
 * of an in-memory ELKI database from a feature matrix.
 *
 * @author Djibrilla Amadou Kountche
 * 
 * @since 1.0.0
 * 
 * @see http://elki.dbs.ifi.lmu.de/
 *
 */
public abstract class AbstractELKIAlgorithm {

	/**
	 * Feature vector of a sequence: normalized length followed by the
	 * frequencies of the four character classes (lowercase, uppercase, digit,
	 * other). The length is divided by the longest sequence of the data set so
	 * every feature lives in [0, 1] and a single Euclidean epsilon is
	 * meaningful across the whole vector.
	 *
	 * @param sequence
	 *            the sequence to describe.
	 * @param maxLength
	 *            the longest sequence length of the data set (at least 1).
	 * @return a 5-dimensional feature vector.
	 */
	public static double[] featureVector(String sequence, double maxLength) {
		double lower = 0, upper = 0, digit = 0, other = 0;
		for (int i = 0; i < sequence.length(); i++) {
			char c = sequence.charAt(i);
			if (Character.isLowerCase(c)) {
				lower++;
			} else if (Character.isUpperCase(c)) {
				upper++;
			} else if (Character.isDigit(c)) {
				digit++;
			} else {
				other++;
			}
		}
		double n = Math.max(1, sequence.length());
		return new double[] { sequence.length() / Math.max(1, maxLength), lower / n, upper / n, digit / n, other / n };
	}

	/**
	 * Builds the feature matrix of a data set (one row per sequence, in input
	 * order, so ELKI array DBIDs map back to input indices).
	 */
	public static double[][] featureMatrix(List<String> sequences) {
		double maxLength = 1;
		for (String s : sequences) {
			maxLength = Math.max(maxLength, s.length());
		}
		double[][] data = new double[sequences.size()][];
		for (int i = 0; i < sequences.size(); i++) {
			data[i] = featureVector(sequences.get(i), maxLength);
		}
		return data;
	}

	/**
	 * Creates and initializes an in-memory ELKI database from a feature
	 * matrix. The relation iterates the objects in row order, which callers
	 * can use to map DBIDs back to input indices.
	 */
	protected Database createDatabase(double[][] data) {
		StaticArrayDatabase database = new StaticArrayDatabase(new ArrayAdapterDatabaseConnection(data));
		database.initialize();
		return database;
	}

}