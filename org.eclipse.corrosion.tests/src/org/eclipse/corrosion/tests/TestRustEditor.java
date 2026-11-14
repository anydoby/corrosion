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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.corrosion.CorrosionPreferenceInitializer;
import org.eclipse.corrosion.edit.RustEditor;
import org.eclipse.corrosion.edit.TriggerCharactersContentAssistProcessor;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.text.ITextOperationTarget;
import org.eclipse.jface.text.contentassist.ContentAssistant;
import org.eclipse.jface.text.source.SourceViewer;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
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
