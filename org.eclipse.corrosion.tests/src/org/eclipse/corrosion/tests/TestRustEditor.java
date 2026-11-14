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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.time.Duration;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.corrosion.CorrosionPreferenceInitializer;
import org.eclipse.corrosion.edit.RustEditor;
import org.eclipse.corrosion.edit.TriggerCharactersContentAssistProcessor;
import org.eclipse.corrosion.snippet.SnippetContentAssistProcessor;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITextOperationTarget;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.contentassist.ContentAssistant;
import org.eclipse.jface.text.contentassist.ICompletionProposal;
import org.eclipse.jface.text.contentassist.IContentAssistProcessor;
import org.eclipse.jface.text.source.SourceViewer;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.PlatformUI;
import org.eclipse.lsp4e.operations.completion.LSContentAssistProcessor;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.texteditor.ITextEditor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TestRustEditor extends AbstractCorrosionTest {

	private final IPreferenceStore store = CorrosionPlugin.getDefault().getPreferenceStore();

	@AfterEach
	void resetPreferences() {
		store.setToDefault(CorrosionPreferenceInitializer.CONTENT_ASSIST_ON_TYPE_PREFERENCE);
		store.setToDefault(CorrosionPreferenceInitializer.CONTENT_ASSIST_TRIGGERS_PREFERENCE);
	}

	@Test
	void testContentAssistOnTypeFollowsCorrosionPreference() throws Exception {
		ContentAssistant assistant = openRustEditorContentAssistant();
		assertFalse(isAutoActivateCompletionOnType(assistant), "Content assist on typing must be off by default");

		store.setValue(CorrosionPreferenceInitializer.CONTENT_ASSIST_ON_TYPE_PREFERENCE, true);
		assertTrue(isAutoActivateCompletionOnType(assistant));
	}

	@Test
	void testTriggerCharactersFromPreference() {
		final var processor = new TriggerCharactersContentAssistProcessor();
		assertArrayEquals(new char[0], processor.getCompletionProposalAutoActivationCharacters());

		store.setValue(CorrosionPreferenceInitializer.CONTENT_ASSIST_TRIGGERS_PREFERENCE, " ; ,"); //$NON-NLS-1$
		assertArrayEquals(new char[] { ';', ',' }, processor.getCompletionProposalAutoActivationCharacters());
	}

	/**
	 * Issue 79: "." in a comment must not show content assist. The popup does not
	 * show when content assist starts by itself and all processors give no
	 * proposals.
	 */
	@Test
	void testNoProposalsAfterDotInComment() throws IOException, CoreException {
		IEditorPart editor = IDE.openEditor(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage(),
				getProject(BASIC_PROJECT_NAME).getFile("src/main.rs")); //$NON-NLS-1$
		IDocument document = ((ITextEditor) editor).getDocumentProvider().getDocument(editor.getEditorInput());
		String text = """
				fn main() {
				    let s = String::new();
				    // call s.
				    /* block s. */
				    s.
				}
				"""; //$NON-NLS-1$
		document.set(text);
		ITextViewer viewer = (ITextViewer) editor.getAdapter(ITextOperationTarget.class);
		final var lsProcessor = new LSContentAssistProcessor(false, false);
		int codeOffset = text.indexOf("    s.") + "    s.".length(); //$NON-NLS-1$ //$NON-NLS-2$
		// The language server gives proposals in code when it is ready
		waitUntil(editor.getSite().getShell().getDisplay(), Duration.ofMinutes(1),
				() -> lsProcessor.computeCompletionProposals(viewer, codeOffset).length > 0);
		assertTrue(lsProcessor.computeCompletionProposals(viewer, codeOffset).length > 0,
				"The language server must give proposals in code"); //$NON-NLS-1$

		for (String comment : new String[] { "// call s.", "/* block s." }) { //$NON-NLS-1$ //$NON-NLS-2$
			int offset = text.indexOf(comment) + comment.length();
			for (IContentAssistProcessor processor : new IContentAssistProcessor[] { lsProcessor,
					new SnippetContentAssistProcessor(), new TriggerCharactersContentAssistProcessor() }) {
				ICompletionProposal[] proposals = processor.computeCompletionProposals(viewer, offset);
				assertEquals(0, proposals == null ? 0 : proposals.length,
						processor.getClass().getSimpleName() + " after \"" + comment + "\""); //$NON-NLS-1$ //$NON-NLS-2$
			}
		}
	}

	private ContentAssistant openRustEditorContentAssistant()
			throws IOException, CoreException, ReflectiveOperationException {
		IEditorPart editor = IDE.openEditor(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage(),
				getProject(BASIC_PROJECT_NAME).getFile("src/main.rs")); //$NON-NLS-1$
		assertInstanceOf(RustEditor.class, editor);
		SourceViewer viewer = (SourceViewer) editor.getAdapter(ITextOperationTarget.class);
		Field field = SourceViewer.class.getDeclaredField("fContentAssistant"); //$NON-NLS-1$
		field.setAccessible(true);
		return assertInstanceOf(ContentAssistant.class, field.get(viewer));
	}

	private static boolean isAutoActivateCompletionOnType(ContentAssistant assistant)
			throws ReflectiveOperationException {
		Field field = ContentAssistant.class.getDeclaredField("fAutoActivateCompletionOnType"); //$NON-NLS-1$
		field.setAccessible(true);
		return field.getBoolean(assistant);
	}
}
