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
package com.rocaweb.learning.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rocaweb.learning.tools.DemoProfileGenerator.ParamProfile;
import com.rocaweb.learning.tools.DemoProfileGenerator.Profile;

/**
 * The demo profile generator must emit contracts that accept their own
 * training data (the historical demo profile did not).
 */
class DemoProfileGeneratorTest {

	@TempDir
	Path dir;

	private void writeCorpus() throws Exception {
		Random random = new Random(42);
		String[] users = { "alice", "bob", "carol", "dave", "erin", "frank", "grace", "heidi", "ivan", "judy" };
		StringBuilder emails = new StringBuilder("# demo emails\n");
		for (int i = 0; i < 30; i++) {
			emails.append(users[random.nextInt(users.length)]).append("@example.com\n");
		}
		Files.writeString(dir.resolve("email"), emails);
		String cs = "abcdefghijklmnopqrstuvwxyz0123456789";
		StringBuilder passwords = new StringBuilder();
		for (int i = 0; i < 30; i++) {
			int len = 8 + random.nextInt(5);
			for (int j = 0; j < len; j++) {
				passwords.append(cs.charAt(random.nextInt(cs.length())));
			}
			passwords.append('\n');
		}
		Files.writeString(dir.resolve("password"), passwords);
	}

	@Test
	void everyContractAcceptsItsTrainingValues() throws Exception {
		writeCorpus();
		Profile profile = DemoProfileGenerator.generate(dir);
		assertEquals(2, profile.params.size());
		for (Map.Entry<String, ParamProfile> entry : profile.params.entrySet()) {
			ParamProfile p = entry.getValue();
			for (String value : p.values) {
				assertTrue(p.regex.matcher(value).matches(), entry.getKey() + " regex rejects " + value);
				assertTrue(p.length.validate(value), entry.getKey() + " length rejects " + value);
				if (p.icd != null) {
					assertTrue(p.icd.kruegelEtAlTestModel(value) >= 0.05, entry.getKey() + " icd rejects " + value);
				}
			}
		}
	}

	@Test
	void confHasTheDeployedOperatorShape() throws Exception {
		writeCorpus();
		Profile profile = DemoProfileGenerator.generate(dir);
		String conf = profile.conf;
		assertTrue(conf.contains("SecRule ARGS:email \"!@rx "));
		assertTrue(conf.contains("SecRule ARGS:password \"!@rx "));
		assertTrue(conf.contains("@rocawebLength"));
		assertTrue(conf.contains("setvar:TX.mean="));
		assertTrue(conf.contains("setvar:TX.name=email"));
		// high-entropy passwords: ICD must be skipped, not silently broken
		assertTrue(conf.contains("# ICD skipped for password"));
		assertTrue(conf.contains("@rocawebCharDist"), "emails have a stable shape: ICD expected");
	}

	@Test
	void generationIsDeterministic() throws Exception {
		writeCorpus();
		assertEquals(DemoProfileGenerator.generate(dir).conf, DemoProfileGenerator.generate(dir).conf);
	}

	@Test
	void shippedDemoCorpusIsConsistent() throws Exception {
		// surefire runs from the module dir; also support the repo root
		Path corpus = Path.of("../docker/agent-coraza/training");
		if (!Files.isDirectory(corpus)) {
			corpus = Path.of("docker/agent-coraza/training");
		}
		org.junit.jupiter.api.Assumptions.assumeTrue(Files.isDirectory(corpus), "demo corpus not found");
		Profile profile = DemoProfileGenerator.generate(corpus);
		assertEquals(3, profile.params.size());
		assertNotNull(profile.params.get("email").icd);
		assertNotNull(profile.params.get("q").icd);
		assertNull(profile.params.get("password").icd);
		List<String> lines = profile.conf.lines().filter(l -> l.startsWith("SecRule")).toList();
		assertTrue(lines.size() >= 9, "expected regex+length+icd rules, got " + lines.size());
	}
}