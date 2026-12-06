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

import java.io.IOException;
import java.util.List;
import java.util.Map.Entry;

import org.apache.commons.vfs2.FileObject;
import org.apache.http.HttpHost;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.elasticsearch.client.Request;
import org.elasticsearch.client.Response;
import org.elasticsearch.client.RestClient;

import com.google.common.collect.Lists;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rocaweb.commons.fs.FSManager;
import com.rocaweb.commons.utils.Utils;

/**
 * Elasticsearch log source using the low-level REST client (roadmap Phase 3).
 *
 * Replaces the former TransportClient-based ElasticSearchConnector: the
 * transport protocol (port 9300) was removed in Elasticsearch 8, and mapping
 * types disappeared in Elasticsearch 7. The low-level REST client speaks plain
 * JSON over HTTP (port 9200) and works against Elasticsearch 5.6 through 9.x,
 * which matters while the bundled Docker stack is still on 5.6 (Phase 5).
 */
public class ElasticLogSource implements LogSource {

	private Logger logger = LogManager.getLogger(ElasticLogSource.class);

	private static final String MODSEC_ES_PREFIX = "rawSection";

	/**
	 * Native-format audit log entries (ModSecurity 2.x lineage, as emitted by
	 * the Coraza agent) always begin with the header part.
	 *
	 * @see https://github.com/SpiderLabs/ModSecurity/wiki/ModSecurity-2-Data-Formats#audit-log-header-a
	 */
	public static final String MODSEC_AUDIT_LOG_HEADER = "A";

	/**
	 * The request headers part contains the request line and the request headers.
	 */
	public static final String MODSEC_REQUEST_HEADERS = "B";

	/**
	 * This part contains the request body of the transaction, after dechunking and
	 * decompression (if applicable).
	 */
	public static final String MODSEC_REQUEST_BODY = "C";

	/**
	 * The status line and the response headers that would have been delivered to
	 * the client had ModSecurity not intervened.
	 */
	public static final String MODSEC_INTENDED_RESPONSE_HEADERS = "D";

	/**
	 * Contains the transaction response body (before compression and chunking).
	 */
	public static final String MODSEC_INTENDED_RESPONSE_BODY = "E";

	/**
	 * The actual response headers sent to the client.
	 */
	public static final String MODSEC_RESPONSE_HEADERS = "F";

	/**
	 * When implemented, this part will contain the actual response body.
	 */
	public static final String MODSEC_RESPONSE_BODY = "G";

	private final RestClient client;

	/**
	 * @param host
	 *            the hostname of the Elasticsearch server
	 * @param port
	 *            the HTTP port of the server (9200 by default)
	 */
	public ElasticLogSource(String host, int port) {
		this.client = RestClient.builder(new HttpHost(host, port, "http")).build();
	}

	private String perform(Request request) throws IOException {
		Response response = client.performRequest(request);
		return EntityUtils.toString(response.getEntity());
	}

	@Override
	public String[] getAllIndices() {
		try {
			Request request = new Request("GET", "/_cat/indices");
			request.addParameter("format", "json");
			request.addParameter("h", "index");
			JsonArray indices = JsonParser.parseString(perform(request)).getAsJsonArray();
			String[] names = new String[indices.size()];
			for (int i = 0; i < indices.size(); i++) {
				names[i] = indices.get(i).getAsJsonObject().get("index").getAsString();
			}
			return names;
		} catch (IOException e) {
			logger.error("Unable to list Elasticsearch indices: " + e.getMessage());
			return new String[0];
		}
	}

	@Override
	public List<String> getIndexFromPattern(String pattern) {
		List<String> index = Lists.newArrayList();
		for (String name : getAllIndices()) {
			if (name.matches(pattern)) {
				index.add(name);
			}
		}
		return index;
	}

	private JsonObject search(String index, String body, String scroll) throws IOException {
		Request request = new Request("POST", "/" + index + "/_search");
		if (scroll != null) {
			request.addParameter("scroll", scroll);
		}
		request.setJsonEntity(body);
		return JsonParser.parseString(perform(request)).getAsJsonObject();
	}

	private long getTotalHits(String index) throws IOException {
		JsonObject hits = search(index, "{\"size\":0}", null).getAsJsonObject("hits");
		JsonElement total = hits.get("total");
		// ES 5.x/6.x return a number; ES 7+ returns {value, relation}.
		return total.isJsonObject() ? total.getAsJsonObject().get("value").getAsLong() : total.getAsLong();
	}

	private JsonArray getAllHits(String index) throws IOException {
		long total = getTotalHits(index);
		if (total == 0) {
			return new JsonArray();
		}
		return search(index, "{\"size\":" + total + "}", null).getAsJsonObject("hits").getAsJsonArray("hits");
	}

	@Override
	public void parseByUrlBySite(String index, final FileObject root) {
		try {
			JsonArray hits = getAllHits(index);
			logger.debug("Number of event:" + hits.size());
			for (JsonElement hit : hits) {
				parseHit(hit.getAsJsonObject().getAsJsonObject("_source"), root);
			}
		} catch (IOException e) {
			logger.error("Unable to parse index " + index + ": " + e.getMessage());
		}
	}

	private void parseHit(JsonObject source, FileObject root) {
		try {
			String httpMethod = getSourceByName(source, "httpMethod");
			String requestedUri = getSourceByName(source, "requestedUri");
			String host = getSourceByName(source, "host");
			logger.debug("The HTTP method is : " + httpMethod);

			if (httpMethod.equals("GET")) {
				parseGET(source, requestedUri, host, root);
			} else if (httpMethod.equals("POST")) {
				parse(source, requestedUri, host, root, "POST");
			} else {
				logger.error("The HTTP method : " + httpMethod + " is not yet supported.");
			}
		} catch (Exception e) {
			logger.error(e.getMessage());
			logger.error("Event not added!");
		}
	}

	private void parseGET(JsonObject source, String requestedUri, String host, FileObject root) {
		if (requestedUri.contains("?")) {
			parse(source, requestedUri, host, root, "GET");
		}
	}

	private void parse(JsonObject source, String requestedUri, String host, FileObject root, String method) {
		java.util.Map<String, List<String>> listget = Utils.parseURI(requestedUri);
		for (Entry<String, List<String>> entry : listget.entrySet()) {
			String murl = Utils.moduloUrl(requestedUri);
			String content = Utils.listToString(entry.getValue());
			FSManager.putUrlMethodValue(host + "/" + murl, entry.getKey(), content, root, method);
		}
	}

	/**
	 * Writes the intended response bodies of an index into the filesystem.
	 */
	public void parseResponsesByUrlBySite(String index, final FileObject root) {
		try {
			for (JsonElement hit : getAllHits(index)) {
				writeToVFS(hit.getAsJsonObject().getAsJsonObject("_source"), root,
						MODSEC_ES_PREFIX + MODSEC_INTENDED_RESPONSE_BODY);
			}
		} catch (IOException e) {
			logger.error("Unable to parse index " + index + ": " + e.getMessage());
		}
	}

	/**
	 * Scroll-based variant of {@link #parseResponsesByUrlBySite}, for indices
	 * larger than the search result window.
	 */
	public void parseResponsesByUrlBySiteScroll(String index, final FileObject root) {
		String scrollId = null;
		try {
			JsonObject response = search(index, "{\"size\":100}", "1m");
			scrollId = response.get("_scroll_id").getAsString();
			while (true) {
				JsonArray hits = response.getAsJsonObject("hits").getAsJsonArray("hits");
				if (hits.size() == 0) {
					break;
				}
				for (JsonElement hit : hits) {
					writeToVFS(hit.getAsJsonObject().getAsJsonObject("_source"), root,
							MODSEC_ES_PREFIX + MODSEC_INTENDED_RESPONSE_BODY);
				}
				Request request = new Request("POST", "/_search/scroll");
				request.setJsonEntity("{\"scroll\":\"1m\",\"scroll_id\":\"" + scrollId + "\"}");
				response = JsonParser.parseString(perform(request)).getAsJsonObject();
				scrollId = response.get("_scroll_id").getAsString();
			}
		} catch (IOException e) {
			logger.error("Unable to scroll index " + index + ": " + e.getMessage());
		} finally {
			if (scrollId != null) {
				try {
					Request request = new Request("DELETE", "/_search/scroll");
					request.setJsonEntity("{\"scroll_id\":[\"" + scrollId + "\"]}");
					perform(request);
				} catch (IOException e) {
					logger.debug("Unable to clear scroll context: " + e.getMessage());
				}
			}
		}
	}

	private void writeToVFS(JsonObject source, FileObject root, String modSecType) {
		String requestedUri = getSourceByName(source, "requestedUri");
		String host = getSourceByName(source, "host");
		String httpMethod = getSourceByName(source, "httpMethod");
		String responsebody = getSourceByName(source, modSecType);

		String murl = Utils.moduloUrl(requestedUri);

		FSManager.putUrlMethodResponseValue(host + "/" + murl, responsebody, root, httpMethod);
		// Note: the caller owns the root filesystem lifecycle (LogSource contract);
		// the former connector closed it here per hit, breaking subsequent reads.
	}

	private String getSourceByName(JsonObject source, String name) {
		JsonElement result = source.get(name);
		if (result == null || result.isJsonNull()) {
			return "NOTFOUND";
		}
		if (result.isJsonArray()) {
			JsonArray array = result.getAsJsonArray();
			return array.size() > 0 ? array.get(0).getAsString() : "NOTFOUND";
		}
		return result.getAsString();
	}

	@Override
	public void close() {
		try {
			client.close();
		} catch (IOException e) {
			logger.debug("Unable to close the Elasticsearch REST client: " + e.getMessage());
		}
	}
}
