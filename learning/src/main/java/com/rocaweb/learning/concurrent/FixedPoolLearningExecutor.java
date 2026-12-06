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
package com.rocaweb.learning.concurrent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Fixed thread-pool strategy. {@link ExecutorService#invokeAll} preserves task
 * order, so results stay deterministic. Tasks must not share mutable state.
 */
public class FixedPoolLearningExecutor implements LearningExecutor, AutoCloseable {

	private final ExecutorService pool;

	public FixedPoolLearningExecutor(int parallelism) {
		this.pool = Executors.newFixedThreadPool(Math.max(1, parallelism));
	}

	@Override
	public <T> List<T> invokeAll(List<Callable<T>> tasks) throws Exception {
		List<Future<T>> futures = pool.invokeAll(tasks);
		List<T> results = new ArrayList<>(futures.size());
		for (Future<T> future : futures) {
			results.add(future.get());
		}
		return results;
	}

	@Override
	public void close() {
		pool.shutdown();
	}
}
