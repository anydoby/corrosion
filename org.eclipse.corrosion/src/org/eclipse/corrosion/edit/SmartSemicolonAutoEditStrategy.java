/*********************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.corrosion.edit;

import java.util.ArrayDeque;
import java.util.Deque;

import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.corrosion.CorrosionPreferenceInitializer;
import org.eclipse.jface.text.DocumentCommand;
import org.eclipse.jface.text.IAutoEditStrategy;
import org.eclipse.jface.text.IDocument;

/**
 * Puts a typed ";" at the end of the line, as the Java editor does. Example:
 * {@code foo(a, b|)} becomes {@code foo(a, b);}. The semicolon moves only when
 * the innermost open bracket at the caret is a "(" on the same line, and the
 * rest of the line closes it and opens no other bracket. It does not move in
 * strings, characters and comments.
 */
public class SmartSemicolonAutoEditStrategy implements IAutoEditStrategy {

	private static final int NONE = -1;

	@Override
	public void customizeDocumentCommand(IDocument document, DocumentCommand command) {
		if (command.length != 0 || !";".equals(command.text) //$NON-NLS-1$
				|| !CorrosionPlugin.getDefault().getPreferenceStore()
						.getBoolean(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE)) {
			return;
		}
		String text = document.get();
		int target = computeSemicolonOffset(text, command.offset);
		if (target == NONE) {
			return;
		}
		if (text.charAt(target - 1) == ';') {
			// The line already ends with ";": only move the caret
			command.text = ""; //$NON-NLS-1$
			command.offset = target;
			command.caretOffset = target;
		} else {
			command.offset = target;
			command.caretOffset = target + 1;
		}
		command.shiftsCaret = false;
	}

	/**
	 * @param text   the document text
	 * @param offset the caret offset where the user types ";"
	 * @return the offset at the end of the line where ";" goes, or -1 if ";" must
	 *         stay at the caret
	 */
	public static int computeSemicolonOffset(String text, int offset) {
		int lineStart = text.lastIndexOf('\n', offset - 1) + 1;
		// Find the innermost open bracket before the caret
		Deque<int[]> brackets = new ArrayDeque<>();
		int i = 0;
		while (i < offset) {
			int end = skipNonCode(text, i);
			if (end != i) {
				// A line comment ends at the line end, so a caret there is still in it
				if (end > offset || end == offset && text.startsWith("//", i)) { //$NON-NLS-1$
					return NONE; // the caret is in a string, character or comment
				}
				i = end;
				continue;
			}
			char c = text.charAt(i);
			if (c == '(' || c == '[' || c == '{') {
				brackets.push(new int[] { c, i });
			} else if ((c == ')' || c == ']' || c == '}') && !brackets.isEmpty()) {
				brackets.pop();
			}
			i++;
		}
		if (brackets.isEmpty() || brackets.peek()[0] != '(' || brackets.peek()[1] < lineStart) {
			return NONE;
		}
		// The rest of the line must close the "(" and open no other bracket
		int lineEnd = text.indexOf('\n', offset);
		if (lineEnd < 0) {
			lineEnd = text.length();
		}
		int open = 0;
		boolean closed = false;
		int codeEnd = offset;
		i = offset;
		while (i < lineEnd) {
			if (text.startsWith("//", i)) { //$NON-NLS-1$
				break;
			}
			int end = skipNonCode(text, i);
			if (end != i) {
				if (end > lineEnd) {
					return NONE; // a string or comment continues on the next line
				}
				if (text.charAt(i) != '/') {
					codeEnd = end; // a string or character is code, a comment is not
				}
				i = end;
				continue;
			}
			char c = text.charAt(i);
			if (c == '(' || c == '[' || c == '{') {
				open++;
			} else if (c == ')' || c == ']' || c == '}') {
				if (open > 0) {
					open--;
				} else {
					closed = true;
				}
			}
			if (!Character.isWhitespace(c)) {
				codeEnd = i + 1;
			}
			i++;
		}
		if (!closed || open > 0 || codeEnd == offset) {
			return NONE;
		}
		return codeEnd;
	}

	/**
	 * @return the offset after the string, character or comment that starts at
	 *         {@code i}, {@code text.length() + 1} if it does not end, or {@code i}
	 *         if no string, character or comment starts at {@code i}
	 */
	private static int skipNonCode(String text, int i) {
		char c = text.charAt(i);
		int length = text.length();
		if (text.startsWith("//", i)) { //$NON-NLS-1$
			int end = text.indexOf('\n', i);
			return end < 0 ? length : end;
		}
		if (text.startsWith("/*", i)) { //$NON-NLS-1$
			int depth = 0;
			int j = i;
			while (j < length) {
				if (text.startsWith("/*", j)) { //$NON-NLS-1$
					depth++;
					j += 2;
				} else if (text.startsWith("*/", j)) { //$NON-NLS-1$
					depth--;
					j += 2;
					if (depth == 0) {
						return j;
					}
				} else {
					j++;
				}
			}
			return length + 1;
		}
		if (c == '"') {
			int j = i + 1;
			while (j < length) {
				char d = text.charAt(j);
				if (d == '\\') {
					j += 2;
				} else if (d == '"') {
					return j + 1;
				} else {
					j++;
				}
			}
			return length + 1;
		}
		if (c == 'r' && (i == 0 || !isIdentifierPart(text.charAt(i - 1))
				|| (i == 1 || !isIdentifierPart(text.charAt(i - 2))) && "bc".indexOf(text.charAt(i - 1)) >= 0)) { //$NON-NLS-1$
			// Raw string: r"..." or r#"..."#, also br and cr
			int j = i + 1;
			while (j < length && text.charAt(j) == '#') {
				j++;
			}
			if (j < length && text.charAt(j) == '"') {
				String close = '"' + "#".repeat(j - i - 1); //$NON-NLS-1$
				int end = text.indexOf(close, j + 1);
				return end < 0 ? length + 1 : end + close.length();
			}
			return i; // a raw identifier such as r#type, or a normal identifier
		}
		if (c == '\'') {
			// A character such as 'a' or '\n', or a lifetime such as 'a
			if (i + 1 < length && text.charAt(i + 1) == '\\') {
				int end = text.indexOf('\'', i + 3);
				return end < 0 ? length + 1 : end + 1;
			}
			if (i + 1 < length) {
				int next = i + Character.charCount(text.codePointAt(i + 1)) + 1;
				if (next < length && text.charAt(next) == '\'') {
					return next + 1;
				}
				char first = text.charAt(i + 1);
				if (Character.isLetter(first) || first == '_') {
					return i; // a lifetime or a label
				}
			}
			// A character that the user still types, such as '' or '(
			int lineEnd = text.indexOf('\n', i);
			int end = text.indexOf('\'', i + 1);
			return end >= 0 && (lineEnd < 0 || end < lineEnd) ? end + 1 : (lineEnd < 0 ? length : lineEnd) + 1;
		}
		return i;
	}

	private static boolean isIdentifierPart(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}
}
