/*********************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.corrosion.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.corrosion.CorrosionPreferenceInitializer;
import org.eclipse.corrosion.edit.SmartSemicolonAutoEditStrategy;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.DocumentCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * "|" in the input is the caret where the user types ";". "|" in the expected
 * result is the caret after the edit.
 */
class TestSmartSemicolon {

	@AfterEach
	void resetPreference() {
		CorrosionPlugin.getDefault().getPreferenceStore()
				.setToDefault(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE);
	}

	@ParameterizedTest
	@CsvSource(delimiterString = " => ", quoteCharacter = '`', value = { //
			// Moves to the end of the line
			"    foo(a, b|) =>     foo(a, b);|", //
			"    foo(bar(a|)) =>     foo(bar(a));|", //
			"    let x = (a|) + b =>     let x = (a) + b;|", //
			"    foo(|x| x + 1|) =>     foo(|x| x + 1);|", //
			"    foo(a|)   // note =>     foo(a);|   // note", //
			"    foo(';'|) =>     foo(';');|", //
			"    let r: &'a T = foo(x|) =>     let r: &'a T = foo(x);|", //
			"    println!(\"{}\", a|) =>     println!(\"{}\", a);|", //
			"    /* ( */ foo(a|) =>     /* ( */ foo(a);|", //
			// The line already ends with ";": only the caret moves
			"    foo(a|); =>     foo(a);|", //
			// Stays at the caret
			"    let a = [0|] =>     let a = [0;|]", //
			"    if foo(a|) { =>     if foo(a;|) {", //
			"    foo(\"a|b\") =>     foo(\"a;|b\")", //
			"    foo(r#\"a(|\"#) =>     foo(r#\"a(;|\"#)", //
			"    foo('|') =>     foo(';|')", //
			"    foo('|) =>     foo(';|)", //
			"    // foo(a|) =>     // foo(a;|)", //
			"    /* foo(a|) */ =>     /* foo(a;|) */", //
			"    foo(|x| { a|}) =>     foo(|x| { a;|})", //
			"    a| =>     a;|", //
	})
	void testSemicolon(String input, String expected) throws BadLocationException {
		assertEquals(expected, typeSemicolon(input));
	}

	@Test
	void testOpenBracketOnLineBefore() throws BadLocationException {
		assertEquals("fn main() {\n    foo(\n        a;|\n    )\n}", //$NON-NLS-1$
				typeSemicolon("fn main() {\n    foo(\n        a|\n    )\n}")); //$NON-NLS-1$
	}

	@Test
	void testStringFromLineBefore() throws BadLocationException {
		assertEquals("    let s = \"a\n    foo(b;|)\";", //$NON-NLS-1$
				typeSemicolon("    let s = \"a\n    foo(b|)\";")); //$NON-NLS-1$
	}

	@ParameterizedTest
	@CsvSource(delimiterString = " => ", quoteCharacter = '`', value = { "    foo(a, b|) =>     foo(a, b;|)" })
	void testPreferenceOff(String input, String expected) throws BadLocationException {
		CorrosionPlugin.getDefault().getPreferenceStore()
				.setValue(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE, false);
		assertEquals(expected, typeSemicolon(input));
	}

	private static String typeSemicolon(String input) throws BadLocationException {
		// The caret is the last "|": "|" can also be part of a closure
		int caret = input.lastIndexOf('|');
		final var document = new Document(input.substring(0, caret) + input.substring(caret + 1));
		final var command = new DocumentCommand() {
		};
		command.offset = caret;
		command.length = 0;
		command.text = ";"; //$NON-NLS-1$
		command.caretOffset = -1;
		command.doit = true;
		command.shiftsCaret = true;
		new SmartSemicolonAutoEditStrategy().customizeDocumentCommand(document, command);
		document.replace(command.offset, command.length, command.text);
		int newCaret = command.caretOffset == -1 ? command.offset + command.text.length() : command.caretOffset;
		String result = document.get();
		return result.substring(0, newCaret) + "|" + result.substring(newCaret); //$NON-NLS-1$
	}
}
