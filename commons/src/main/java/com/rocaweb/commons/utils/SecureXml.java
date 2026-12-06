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
package com.rocaweb.commons.utils;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.jdom2.input.SAXBuilder;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;

/**
 * Central XXE hardening for every XML parser used on untrusted input
 * (uploaded PDML captures, configuration files).
 *
 * DOCTYPE declarations are rejected outright: neither PDML captures nor
 * RoCaWeb configuration files need them, and they are the vector for
 * external-entity and entity-expansion attacks.
 */
public final class SecureXml {

	public static final String DISALLOW_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl";
	public static final String EXTERNAL_GENERAL_ENTITIES = "http://xml.org/sax/features/external-general-entities";
	public static final String EXTERNAL_PARAMETER_ENTITIES = "http://xml.org/sax/features/external-parameter-entities";

	private SecureXml() {
	}

	/** A JDOM SAXBuilder that rejects DOCTYPEs and external entities. */
	public static SAXBuilder secureSaxBuilder() {
		SAXBuilder builder = new SAXBuilder();
		try {
			builder.setFeature(DISALLOW_DOCTYPE, true);
			builder.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
			builder.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
		} catch (Exception e) {
			throw new IllegalStateException("Unable to harden the SAXBuilder", e);
		}
		return builder;
	}

	/** A SAXParserFactory that rejects DOCTYPEs and external entities. */
	public static SAXParserFactory secureSaxParserFactory() {
		SAXParserFactory factory = SAXParserFactory.newInstance();
		try {
			factory.setFeature(DISALLOW_DOCTYPE, true);
			factory.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
			factory.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
		} catch (ParserConfigurationException | SAXNotRecognizedException | SAXNotSupportedException e) {
			throw new IllegalStateException("Unable to harden the SAXParserFactory", e);
		}
		factory.setXIncludeAware(false);
		return factory;
	}

	/** A DocumentBuilderFactory that rejects DOCTYPEs and external entities. */
	public static DocumentBuilderFactory secureDocumentBuilderFactory() {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		try {
			factory.setFeature(DISALLOW_DOCTYPE, true);
			factory.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
			factory.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
		} catch (ParserConfigurationException e) {
			throw new IllegalStateException("Unable to harden the DocumentBuilderFactory", e);
		}
		factory.setXIncludeAware(false);
		factory.setExpandEntityReferences(false);
		return factory;
	}

	/** Blocks external DTD/schema access on a SchemaFactory. */
	public static void harden(SchemaFactory factory) {
		try {
			factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
			factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
		} catch (SAXNotRecognizedException | SAXNotSupportedException e) {
			throw new IllegalStateException("Unable to harden the SchemaFactory", e);
		}
	}

	/** Blocks external DTD/schema access on a Validator. */
	public static void harden(Validator validator) {
		try {
			validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
			validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
		} catch (SAXNotRecognizedException | SAXNotSupportedException e) {
			throw new IllegalStateException("Unable to harden the Validator", e);
		}
	}
}
