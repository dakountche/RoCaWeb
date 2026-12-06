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
package com.rocaweb.learning.parameters;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.parameters.AlgorithmParameters;
import com.rocaweb.learning.utils.LearningUtils;

/**
 * @author Amadou Kountché Djibrilla
 *
 */
public class AlgorithmParametersTest extends AbstractAlgorithmParametersTest {

	private AlgorithmParameters params = null;
	protected AlgorithmParameters source = null;
	protected AlgorithmParameters target = null;

	public void testSpecificParameters() {
		// Nothing to do here

	}

	@Override
	public AlgorithmParameters getAlgoParam() {
		if (this.params == null) {
			this.params = new AlgorithmParameters(LearningUtils.DEFAULT_CONFIG_FILE);
		}
		return params;
	}

	@Override
	@Test
	public void testJsonConfig() {
		this.params = getJSon();

		this.testAllParameters();
	}

	@Override
	public String getDefaultJSonConfig() {
		return "src/test/resources/json/default.json";
	}

	@Override
	@Test
	public void testXMLConfig() throws IOException {
		this.testAllParameters();

	}

	@Override
	@Test
	public void testXMLandJSON() {

		// Equivalence check must compare two representations of the SAME
		// configuration; algorithm-specific JSON examples (e.g. nw.json with
		// casse=true) are not mirrors of the XML default config.
		AlgorithmParameters jsonSource = new AlgorithmParameters(getXmlJsonConfig());

		assertEquals(jsonSource.getBase(), getTarget().getBase());
		assertEquals(jsonSource.getClusterNumber(), getTarget().getClusterNumber());
		assertEquals(jsonSource.hasClustering(), getTarget().hasClustering());
		assertEquals(jsonSource.getLearningFile(), getTarget().getLearningFile());
		assertEquals(jsonSource.hasCleanning(), getTarget().hasCleanning());
		assertEquals(jsonSource.hasDecode(), getTarget().hasDecode());
		assertEquals(jsonSource.hasCasse(), getTarget().hasCasse());
		assertEquals(jsonSource.getLearningFile(), getTarget().getLearningFile());
		assertEquals(jsonSource.getMahoutConfigFilePath(), getTarget().getMahoutConfigFilePath());
		assertEquals(jsonSource.getRuleType(), getTarget().getRuleType());

	}

	/** JSON fixture used for the XML/JSON equivalence check. */
	protected String getXmlJsonConfig() {
		return getDefaultJSonConfig();
	}

	private void testAllParameters() {
		this.testDefaultConfig();
		this.testSpecificParameters();
	}

	public AlgorithmParameters getJSon() {
		return new AlgorithmParameters(this.getDefaultJSonConfig());
	}

	public AlgorithmParameters getSource() {
		if (source == null) {
			source = new AlgorithmParameters(this.getDefaultJSonConfig());
		}
		return source;
	}

	public AlgorithmParameters getTarget() {
		if (target == null) {
			target = new AlgorithmParameters(LearningUtils.DEFAULT_CONFIG_FILE);
		}
		return target;
	}

}
