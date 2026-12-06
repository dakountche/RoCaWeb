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

import java.util.List;
import java.util.concurrent.Callable;

/**
 * Execution strategy for per-file learning tasks (roadmap TODO: "this method
 * can be adapted to MapReduce or Spark"). The abstraction keeps algorithms
 * free of concurrency concerns; distributed implementations can be added
 * later without touching them.
 *
 * Implementations must return results in task order so learning output is
 * deterministic regardless of the strategy.
 */
public interface LearningExecutor {

	<T> List<T> invokeAll(List<Callable<T>> tasks) throws Exception;
}
