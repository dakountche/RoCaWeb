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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;

import org.apache.commons.vfs2.FileObject;
import org.apache.http.HttpHost;
import org.elasticsearch.client.Request;
import org.elasticsearch.client.RestClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.rocaweb.commons.fs.FSManager;

/**
 * Integration tests for the REST-based Elasticsearch log source.
 *
 * They require a reachable Elasticsearch node on localhost:9200 (any version
 * from 5.6 to 9.x); otherwise they are skipped, so the unit suite stays green
 * without a server. Start one with:
 * docker run -d -p 9200:9200 -e ES_JAVA_OPTS="-Xms512m -Xmx512m" \
 * docker.elastic.co/elasticsearch/elasticsearch:5.6.3
 */
public class ElasticLogSourceTest {

	static final String ROOTPATH = "file:///tmp/rocawebdevtest/";
	final String PATTERN = "logstash_mod_security.*";
	final String HOST = "localhost";
	final int PORT = 9200;

	private FileObject root;

	private ElasticLogSource esc;

	private static boolean esReachable() {
		try (RestClient client = RestClient.builder(new HttpHost("localhost", 9200, "http")).build()) {
			client.performRequest(new Request("GET", "/"));
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	@BeforeEach
	public void setUp() {
		assumeTrue(esReachable(), "Elasticsearch is not reachable on localhost:9200");
		FSManager.createFolder(ROOTPATH);
		// resolve() is URL-aware (resolveFile() would mangle the file:/// URL).
		root = FSManager.resolve(ROOTPATH);
		esc = new ElasticLogSource(HOST, PORT);
	}

	@AfterEach
	public void tearDown() {
		if (esc != null) {
			esc.close();
		}
	}

	@Test
	public void testGetAllIndices() {
		assertNotNull(esc.getAllIndices());
	}

	@Test
	public void testGetIndexFromPattern() {
		List<String> indices = esc.getIndexFromPattern(PATTERN);
		assertNotNull(indices);
	}

	@Test
	public void testInit() throws Exception {
		List<String> indices = esc.getIndexFromPattern(PATTERN);
		assumeTrue(!indices.isEmpty(), "no index matches " + PATTERN);
		for (String index : indices) {
			esc.parseByUrlBySite(index, root);
		}
		org.junit.jupiter.api.Assertions.assertTrue(root.getChildren().length > 0, "parsing produced no VFS content");
		// Re-resolve: VFS may recycle the filesystem handle between operations.
		root = FSManager.resolve(ROOTPATH);
		FSManager.printInputDataVFS(root);
	}

	@Test
	public void testParseByScroll() throws Exception {
		List<String> indices = esc.getIndexFromPattern(PATTERN);
		assumeTrue(!indices.isEmpty(), "no index matches " + PATTERN);
		for (String index : indices) {
			esc.parseResponsesByUrlBySiteScroll(index, root);
		}
		root = FSManager.resolve(ROOTPATH);
		FSManager.printInputDataVFS(root);
	}

	@Test
	public void testParseUrlSiteFromES() throws Exception {
		List<String> indices = esc.getIndexFromPattern(PATTERN);
		assumeTrue(!indices.isEmpty(), "no index matches " + PATTERN);
		esc.parseByUrlBySite(indices.get(0), root);
	}
}
