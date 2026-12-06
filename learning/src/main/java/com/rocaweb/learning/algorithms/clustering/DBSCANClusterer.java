/** 
* This file is part of RoCaWeb.
*
* RoCaWeb is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.

* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>
*/

package com.rocaweb.learning.algorithms.clustering;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rocaweb.learning.algorithms.AbstractELKIAlgorithm;

import de.lmu.ifi.dbs.elki.algorithm.clustering.DBSCAN;
import de.lmu.ifi.dbs.elki.data.Cluster;
import de.lmu.ifi.dbs.elki.data.Clustering;
import de.lmu.ifi.dbs.elki.data.NumberVector;
import de.lmu.ifi.dbs.elki.data.type.TypeUtil;
import de.lmu.ifi.dbs.elki.database.Database;
import de.lmu.ifi.dbs.elki.database.ids.DBID;
import de.lmu.ifi.dbs.elki.database.ids.DBIDIter;
import de.lmu.ifi.dbs.elki.database.ids.DBIDUtil;
import de.lmu.ifi.dbs.elki.database.relation.Relation;
import de.lmu.ifi.dbs.elki.distance.distancefunction.minkowski.EuclideanDistanceFunction;

/**
 * Density-based clustering of parameter values with the embedded ELKI
 * DBSCAN implementation. Sequences are described by the feature vectors of
 * {@link AbstractELKIAlgorithm} (normalized length + character-class
 * frequencies) and grouped with Euclidean DBSCAN.
 *
 * <p>
 * Semantics:
 * <ul>
 * <li>data sets smaller than {@code minPts} fall back to a single cluster
 * containing every input (density estimation is meaningless there);</li>
 * <li>DBSCAN noise points are returned as singleton clusters, so no input
 * value is ever dropped from the partition;</li>
 * <li>clusters and members keep input order (LinkedHashSet), making the
 * partition deterministic for a given input list.</li>
 * </ul>
 *
 * @author Djibrilla Amadou Kountche
 *
 */
public class DBSCANClusterer extends AbstractELKIAlgorithm {

	/** Neighborhood radius in the normalized feature space. */
	private double epsilon = 0.25;

	/** Minimum number of points required to form a dense region. */
	private int minPts = 2;

	/**
	 * Partitions the sequences into clusters.
	 *
	 * @param sequences
	 *            the learning set.
	 * @return a partition of the input; never drops a value.
	 */
	public Set<Set<String>> process(List<String> sequences) {
		Set<Set<String>> clusters = new LinkedHashSet<>();
		if (sequences == null || sequences.isEmpty()) {
			return clusters;
		}
		if (sequences.size() < minPts) {
			clusters.add(new LinkedHashSet<>(sequences));
			return clusters;
		}

		Database database = createDatabase(featureMatrix(sequences));
		// Map DBIDs back to input rows: the array-backed relation iterates in
		// row order. internalGetIndex() is an internal ELKI index, not the row.
		Relation<NumberVector> relation = database.getRelation(TypeUtil.NUMBER_VECTOR_FIELD);
		Map<DBID, Integer> rows = new HashMap<>();
		int row = 0;
		for (DBIDIter it = relation.iterDBIDs(); it.valid(); it.advance()) {
			rows.put(DBIDUtil.deref(it), row++);
		}

		DBSCAN<NumberVector> dbscan = new DBSCAN<>(EuclideanDistanceFunction.STATIC, epsilon, minPts);
		Clustering<?> result = dbscan.run(database);

		for (Cluster<?> cluster : result.getAllClusters()) {
			if (cluster.isNoise()) {
				// Noise is not a cluster: keep each outlier as a singleton so
				// the partition still covers the whole input.
				for (DBIDIter it = cluster.getIDs().iter(); it.valid(); it.advance()) {
					Set<String> singleton = new LinkedHashSet<>();
					singleton.add(sequences.get(rows.get(DBIDUtil.deref(it))));
					clusters.add(singleton);
				}
			} else {
				Set<String> members = new LinkedHashSet<>();
				for (DBIDIter it = cluster.getIDs().iter(); it.valid(); it.advance()) {
					members.add(sequences.get(rows.get(DBIDUtil.deref(it))));
				}
				clusters.add(members);
			}
		}
		return clusters;
	}

	/**
	 * @return the neighborhood radius (normalized feature space).
	 */
	public double getEpsilon() {
		return epsilon;
	}

	/**
	 * @param epsilon
	 *            the neighborhood radius to use.
	 */
	public void setEpsilon(double epsilon) {
		this.epsilon = epsilon;
	}

	/**
	 * @return the minimum number of points of a dense region.
	 */
	public int getMinPts() {
		return minPts;
	}

	/**
	 * @param minPts
	 *            the minimum number of points of a dense region.
	 */
	public void setMinPts(int minPts) {
		this.minPts = Math.max(1, minPts);
	}

}