/*******************************************************************************
 * This file is part of RoCaWeb.
 * 
 *  RoCaWeb is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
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
/**
 * 
 */
package com.rocaweb.learning.metalearning;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.common.base.Charsets;
import com.google.common.collect.Lists;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rocaweb.learning.algorithms.metalearning.CrossValidation;
import com.rocaweb.learning.parameters.CrossValidationParam;
import com.rocaweb.learning.rules.Contract;
import com.rocaweb.learning.serialization.json.CrossValidationJSD;

/**
 * @author Amadou Kountché Djibrilla
 *
 */
public class CrossValidationTest {

	String learningConfig = null;

	GsonBuilder gb = null;
	String file = null;
	String[] strings = { "AAA", "BBBBBB22", "CCCCCCCCCCCC2", "Ali", "Mali", "Kali", "ALLAM", "SHASAM", "LAAM", "NAMMA",
			"MMMMM" };
	List<String> list = Lists.newArrayList(strings);

	Gson gson = null;
	CrossValidationParam cvp = null;
	CrossValidation cv = null;

	public void init() throws IOException {
		learningConfig = (new File("src/test/resources/json/cv.json")).getAbsolutePath();
		gb = new GsonBuilder();
		cv = new CrossValidation();
		cv.loadConfiguration(learningConfig);
		cvp = cv.getParameters();
		gb.registerTypeAdapter(CrossValidationParam.class, new CrossValidationJSD());
		file = org.apache.commons.io.FileUtils.readFileToString(new File("src/test/resources/json/cv.json"),
				Charsets.UTF_8);
		gson = gb.create();

	}



	@Test
	public void testSerialization() throws IOException {

		init();
		// cv.setParameters(cvp);
		// cv.json fixture defines k=10 (the old assertion expected 5).
		assertEquals(10, cv.getParameters().getK());
		assertEquals(false, cv.getParameters().isShuffle());
		assertEquals(0.8, cv.getParameters().getRatio(), 0.0001);
		assertEquals(2, cv.getParameters().getAlgorithms().size());

		System.out.println(cvp.printParameters());
		System.out.println(gson.toJson(cvp, CrossValidationParam.class));
		System.out.println(cv.crossValidation(list));
		System.out.println(cv.getContract().getContracts().size());

		for (Contract<?> contract : cv.getContract().getContracts()) {

			System.out.println(contract.getResultToFormat());
		}
	}

	@Test
	public void testDeserialiazition() throws IOException {
		init();
		// The serializer normalizes (simple algorithm names, defaults filled
		// in), so raw fixture equality is not the contract. The contract is:
		// serialize -> deserialize preserves the configuration semantically,
		// and the flat base fields round-trip verbatim.
		CrossValidationParam original = cv.getParameters();
		CrossValidationParam roundTripped = gson.fromJson(cv.toJSon(), CrossValidationParam.class);

		assertEquals(original.getK(), roundTripped.getK());
		assertEquals(original.isShuffle(), roundTripped.isShuffle());
		assertEquals(original.getRatio(), roundTripped.getRatio(), 0.0001);
		assertEquals(original.getAlgorithms().size(), roundTripped.getAlgorithms().size());
		for (int i = 0; i < original.getAlgorithms().size(); i++) {
			assertEquals(original.getAlgorithms().get(i).getClass(), roundTripped.getAlgorithms().get(i).getClass());
		}

		JsonObject source = JsonParser.parseString(file).getAsJsonObject();
		JsonObject target = JsonParser.parseString(cv.toJSon()).getAsJsonObject();
		for (String key : new String[] { "base", "clustering", "decode", "casse", "clean", "clusterNumber", "ruleType",
				"learningPath", "learningFileName", "k", "shuffle", "ratio" }) {
			assertEquals(source.get(key), target.get(key), "field " + key);
		}

		// Nested alignment parameters survive the (re-wrapped) serialization.
		JsonObject srcAlgo = source.getAsJsonArray("algorithms").get(0).getAsJsonObject()
				.getAsJsonObject("com.rocaweb.learning.algorithms.alignment.multipleSequence.AMAA")
				.getAsJsonObject("pairAlignmentAlgorithm");
		JsonObject tgtAlgo = target.getAsJsonArray("algorithms").get(0).getAsJsonObject().getAsJsonObject("AMAA")
				.getAsJsonObject("pairAlignmentAlgorithm").getAsJsonObject("parameters");
		for (String key : new String[] { "match", "mismatch", "penalty", "gapCharacter", "functionName" }) {
			assertEquals(srcAlgo.get(key), tgtAlgo.get(key), "nested field " + key);
		}
	}

	@Test
	public void testXvalidate() throws IOException {
		init();
		 cv.setParameters(cvp);
		
		System.out.println(cv.getContract().generateRule());

	}

}
