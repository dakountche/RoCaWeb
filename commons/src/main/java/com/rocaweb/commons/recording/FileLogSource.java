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
package com.rocaweb.commons.recording;

import java.io.File;
import java.util.List;

import org.apache.commons.vfs2.FileObject;

import com.google.common.collect.Lists;

/**
 * Offline log source: PDML captures stored in a directory (roadmap Phase 3).
 *
 * Provides the same {@link LogSource} contract as {@link ElasticLogSource} so
 * the learning pipeline can run without an Elasticsearch server.
 */
public class FileLogSource implements LogSource {

	private final File directory;

	/**
	 * @param directoryPath
	 *            the directory holding the PDML files
	 */
	public FileLogSource(String directoryPath) {
		this.directory = new File(directoryPath);
	}

	@Override
	public String[] getAllIndices() {
		File[] files = directory.listFiles();
		if (files == null) {
			return new String[0];
		}
		List<String> names = Lists.newArrayList();
		for (File file : files) {
			if (file.isFile()) {
				names.add(file.getName());
			}
		}
		return names.toArray(new String[0]);
	}

	@Override
	public List<String> getIndexFromPattern(String pattern) {
		List<String> matching = Lists.newArrayList();
		for (String name : getAllIndices()) {
			if (name.matches(pattern)) {
				matching.add(name);
			}
		}
		return matching;
	}

	@Override
	public void parseByUrlBySite(String source, FileObject root) {
		PDMLReader.parsePostsandGetsByUrlBySiteByXPathWithSax(new File(directory, source), root);
	}

	@Override
	public void close() {
		// Nothing to release.
	}
}
