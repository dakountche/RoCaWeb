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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rocaweb.commons.utils.SecureXml;

/**
 * XXE hardening regression tests: untrusted XML must never resolve external
 * entities or DOCTYPEs.
 */
public class XXEProtectionTest {

	private static final String XXE = "<?xml version=\"1.0\"?>\n"
			+ "<!DOCTYPE pdml [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>\n"
			+ "<pdml>&xxe;</pdml>\n";

	private static final String BILLION_LAUGHS = "<?xml version=\"1.0\"?>\n"
			+ "<!DOCTYPE pdml [<!ENTITY a \"aaaaaaaaaa\" <!ENTITY b \"&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;\">]>\n"
			+ "<pdml>&b;</pdml>\n";

	@TempDir
	Path temp;

	private File write(String name, String content) throws Exception {
		File f = temp.resolve(name).toFile();
		Files.write(f.toPath(), content.getBytes("UTF-8"));
		return f;
	}

	@Test
	public void jdomRejectsExternalEntities() throws Exception {
		assertNull(PDMLReader.readDocument(write("xxe.pdml", XXE)),
				"DOCTYPE/external entity must be rejected, not resolved");
	}

	@Test
	public void jdomRejectsEntityExpansion() throws Exception {
		assertNull(PDMLReader.readDocument(write("laughs.pdml", BILLION_LAUGHS)));
	}

	@Test
	public void saxParserRejectsDoctype() throws Exception {
		assertThrows(Exception.class, () -> SecureXml.secureSaxParserFactory().newSAXParser()
				.parse(write("xxe2.pdml", XXE), new org.xml.sax.helpers.DefaultHandler()));
	}

	@Test
	public void validPdmlStillParses() throws Exception {
		String valid = "<?xml version=\"1.0\"?>\n<pdml><packet num=\"1\">"
				+ "<proto name=\"http\"><field name=\"http.request\" showname=\"GET /\"/></proto>"
				+ "</packet></pdml>";
		assertNotNull(PDMLReader.readDocument(write("valid.pdml", valid)));
	}
}
