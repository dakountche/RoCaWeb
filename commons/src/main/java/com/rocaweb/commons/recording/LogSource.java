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

import java.util.List;

import org.apache.commons.vfs2.FileObject;

/**
 * A source of HTTP traffic logs used as learning input (roadmap Phase 3).
 *
 * Decouples the learning pipeline from Elasticsearch: implementations are
 * {@link ElasticLogSource} (REST API, port 9200) and {@link FileLogSource}
 * (offline PDML captures). The former TransportClient-based connector was
 * removed because the transport protocol disappeared in Elasticsearch 8.
 */
public interface LogSource extends AutoCloseable {

	/**
	 * @return all available sources (Elasticsearch indices, or PDML file names).
	 */
	String[] getAllIndices();

	/**
	 * @param pattern
	 *            a regular expression matched against source names
	 * @return the sources whose name matches the pattern
	 */
	List<String> getIndexFromPattern(String pattern);

	/**
	 * Parses the requests of a source and writes them, grouped by url/site,
	 * into the given virtual filesystem.
	 *
	 * @param source
	 *            the index or file name to parse
	 * @param root
	 *            the filesystem to write to
	 */
	void parseByUrlBySite(String source, FileObject root);

	@Override
	void close();
}
