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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA;
import com.rocaweb.learning.rules.Contract;

/**
 * Parallel per-file learning must produce exactly the same contract as
 * sequential learning (results merged in file order).
 */
class ExecutorDeterminismTest {

	@TempDir
	Path dir;

	private String writeLearningFolder() throws Exception {
		Path a = dir.resolve("siteA");
		Files.createDirectories(a);
		Files.write(a.resolve("p1"), List.of("abcd", "abce", "abcf"));
		Files.write(a.resolve("p2"), List.of("xyz1", "xyz2", "xyz3"));
		Path b = dir.resolve("siteB");
		Files.createDirectories(b);
		Files.write(b.resolve("p3"), List.of("login", "logout", "logon"));
		return dir.toUri().toString();
	}

	@SuppressWarnings("rawtypes")
	private Map<String, ?> contractWithParallelism(int parallelism) throws Exception {
		AMAA amaa = new AMAA("src/test/resources/json/amaa.json");
		amaa.getParameters().setParallelism(parallelism);
		String folder = writeLearningFolder();
		amaa.getParameters().setLearningPathName(folder);
		amaa.getParameters().setLearningFile(folder);
		Contract<?> contract = amaa.call();
		return contract.getResultToFormat();
	}

	@Test
	void parallelMatchesSequential() throws Exception {
		assertEquals(contractWithParallelism(1), contractWithParallelism(4));
	}

	@Test
	void sequentialExecutorPreservesOrder() throws Exception {
		List<Integer> out = new SequentialLearningExecutor()
				.invokeAll(List.of(() -> 1, () -> 2, () -> 3));
		assertEquals(List.of(1, 2, 3), out);
	}

	@Test
	void fixedPoolPreservesOrder() throws Exception {
		try (FixedPoolLearningExecutor pool = new FixedPoolLearningExecutor(4)) {
			List<Integer> out = pool.invokeAll(List.of(() -> 1, () -> 2, () -> 3, () -> 4, () -> 5));
			assertEquals(List.of(1, 2, 3, 4, 5), out);
		}
	}
}
