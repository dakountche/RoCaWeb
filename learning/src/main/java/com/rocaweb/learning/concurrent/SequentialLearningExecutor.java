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

/** Default strategy: run tasks sequentially, in order. */
public class SequentialLearningExecutor implements LearningExecutor {

	@Override
	public <T> List<T> invokeAll(List<Callable<T>> tasks) throws Exception {
		List<T> results = new ArrayList<>(tasks.size());
		for (Callable<T> task : tasks) {
			results.add(task.call());
		}
		return results;
	}
}
