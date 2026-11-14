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

import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.ui.internal.genericeditor.ExtensionBasedTextEditor;
import org.eclipse.ui.texteditor.ChainedPreferenceStore;

/**
 * The Rust editor. It is the generic editor with Rust settings: all extensions
 * of the generic editor for the Rust content type apply to it. The Corrosion
 * preferences come first, so they replace the generic editor preferences, for
 * example content assist on typing.
 */
@SuppressWarnings("restriction")
public class RustEditor extends ExtensionBasedTextEditor {

	public static final String ID = "org.eclipse.corrosion.edit.RustEditor"; //$NON-NLS-1$
	public static final String CONTEXT_ID = "org.eclipse.corrosion.rustEditorContext"; //$NON-NLS-1$

	@Override
	protected void initializeEditor() {
		super.initializeEditor();
		// Called from the constructor of the super class, before the generic editor
		// gives the store to its viewer configuration and content assistant
		setPreferenceStore(new ChainedPreferenceStore(
				new IPreferenceStore[] { CorrosionPlugin.getDefault().getPreferenceStore(), getPreferenceStore() }));
	}

	@Override
	protected void initializeKeyBindingScopes() {
		// The parent of this context is the generic editor context
		setKeyBindingScopes(new String[] { CONTEXT_ID });
	}
}
