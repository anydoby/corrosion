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
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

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
 * <p>
 * In a struct literal, the semicolon moves to the end of the statement, also
 * when the statement continues on the next lines. Example: in
 * {@code let a = Foo { b: c(d|), }} the semicolon goes after the last "}".
 */
public class SmartSemicolonAutoEditStrategy implements IAutoEditStrategy {

	private static final int NONE = -1;
	private static final int NOT_IN_STRUCT_LITERAL = -2;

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
		int structTarget = computeStructLiteralOffset(text, offset, new ArrayList<>(brackets));
		if (structTarget != NOT_IN_STRUCT_LITERAL) {
			return structTarget;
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
	 * @param brackets the open brackets at the caret, the innermost first
	 * @return the offset at the end of the statement where ";" goes, -1 if ";"
	 *         must stay at the caret, or -2 if the caret is not in a struct literal
	 */
	private static int computeStructLiteralOffset(String text, int offset, List<int[]> brackets) {
		// Find the outermost bracket of the expression: stop at a block
		int outermost = NONE;
		boolean inStructLiteral = false;
		for (int k = 0; k < brackets.size() && isExpressionBracket(text, brackets, k); k++) {
			outermost = k;
			inStructLiteral |= brackets.get(k)[0] == '{';
		}
		if (!inStructLiteral) {
			return NOT_IN_STRUCT_LITERAL;
		}
		// Find the bracket that closes the outermost bracket
		int depth = outermost + 1;
		int i = offset;
		while (depth > 0) {
			if (i >= text.length()) {
				return NONE; // the user did not type the closing bracket yet
			}
			int end = skipNonCode(text, i);
			if (end != i) {
				i = end;
				continue;
			}
			char c = text.charAt(i);
			if (c == '(' || c == '[' || c == '{') {
				depth++;
			} else if (c == ')' || c == ']' || c == '}') {
				depth--;
			}
			i++;
		}
		// The rest of the line must open no bracket that it does not close
		int lineEnd = text.indexOf('\n', i);
		if (lineEnd < 0) {
			lineEnd = text.length();
		}
		int open = 0;
		int codeEnd = i;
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
			} else if ((c == ')' || c == ']' || c == '}') && --open < 0) {
				return NONE;
			}
			if (!Character.isWhitespace(c)) {
				codeEnd = i + 1;
			}
			i++;
		}
		if (open > 0 || text.charAt(codeEnd - 1) == ',') {
			return NONE;
		}
		// The statement must not continue on the next line, as in "}\n.build()"
		int next = lineEnd;
		while (next < text.length() && Character.isWhitespace(text.charAt(next))) {
			next++;
		}
		if (next < text.length() && (text.charAt(next) == '.' || text.charAt(next) == '?')) {
			return NONE;
		}
		return codeEnd;
	}

	/**
	 * @return true if the bracket at index {@code k} of {@code brackets} is part of
	 *         an expression: a "(", a "[" or the "{" of a struct literal
	 */
	private static boolean isExpressionBracket(String text, List<int[]> brackets, int k) {
		int[] bracket = brackets.get(k);
		if (bracket[0] != '{') {
			return true;
		}
		// A struct literal starts with a path whose last name starts with a capital
		// letter, such as "Foo {" or "a::Foo {"
		int i = skipWhitespaceBack(text, bracket[1]);
		int start = identifierStart(text, i);
		if (start == i || !Character.isUpperCase(text.charAt(start))) {
			return false;
		}
		i = skipWhitespaceBack(text, start);
		while (i >= 2 && text.startsWith("::", i - 2)) { //$NON-NLS-1$
			int end = skipWhitespaceBack(text, i - 2);
			start = identifierStart(text, end);
			if (start == end) {
				return false;
			}
			i = skipWhitespaceBack(text, start);
		}
		// What comes before the path tells a struct literal from "struct Foo {",
		// "impl Foo for Bar {", "if a == B {", "fn f() -> Foo {" and other blocks
		if (i == 0) {
			return false;
		}
		char before = text.charAt(i - 1);
		switch (before) {
		case '=':
			return i < 2 || "=<>!+-*/%&|^".indexOf(text.charAt(i - 2)) < 0; //$NON-NLS-1$
		case '(', '[':
			return true;
		case ',', ':':
			// A field or an element: the bracket around it must be part of an
			// expression too. This excludes "where T: Clone {".
			return k + 1 < brackets.size() && isExpressionBracket(text, brackets, k + 1);
		default:
			return "return".equals(text.substring(identifierStart(text, i), i)); //$NON-NLS-1$
		}
	}

	/**
	 * @return the offset after the last character before {@code end} that is not
	 *         white space
	 */
	private static int skipWhitespaceBack(String text, int end) {
		int i = end;
		while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) {
			i--;
		}
		return i;
	}

	/**
	 * @return the start of the identifier that ends at {@code end}, or {@code end}
	 *         if no identifier ends there
	 */
	private static int identifierStart(String text, int end) {
		int i = end;
		while (i > 0 && isIdentifierPart(text.charAt(i - 1))) {
			i--;
		}
		return i;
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
