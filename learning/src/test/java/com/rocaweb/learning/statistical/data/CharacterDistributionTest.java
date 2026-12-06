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
package com.rocaweb.learning.statistical.data;

import org.junit.jupiter.api.Test;

import com.rocaweb.learning.data.statistical.CharacterDistribution;

public class CharacterDistributionTest {

	private String chaine = "abcdefghijklmnopqrstuvwxyz";

	@Test
	public void testInitialisation() {
		CharacterDistribution cd = new CharacterDistribution(chaine);
		System.out.println(cd);
	}

}
