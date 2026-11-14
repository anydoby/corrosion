/*********************************************************************
 * Copyright (c) 2018 Red Hat Inc. and others.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *  Lucas Bullen (Red Hat Inc.) - Initial implementation
 *******************************************************************************/
package org.eclipse.corrosion.edit;

import org.eclipse.corrosion.CorrosionPlugin;
import org.eclipse.corrosion.CorrosionPreferenceInitializer;
import org.eclipse.corrosion.Messages;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.preferences.IWorkbenchPreferenceContainer;

public class TextEditorPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

	private Button contentAssistOnTypeButton;
	private Text contentAssistTriggersText;
	private Button smartSemicolonButton;

	@Override
	public void init(IWorkbench workbench) {
		setPreferenceStore(CorrosionPlugin.getDefault().getPreferenceStore());
	}

	@Override
	protected Control createContents(Composite parent) {
		parent.setLayoutData(new GridData(SWT.NONE, SWT.TOP, true, false));
		Composite container = new Composite(parent, SWT.NONE);
		container.setLayout(new GridLayout(1, false));

		IPreferenceStore store = getPreferenceStore();
		contentAssistOnTypeButton = new Button(container, SWT.CHECK);
		contentAssistOnTypeButton.setText(Messages.TextEditorPreferencePage_contentAssistOnType);
		contentAssistOnTypeButton
				.setSelection(store.getBoolean(CorrosionPreferenceInitializer.CONTENT_ASSIST_ON_TYPE_PREFERENCE));

		Composite triggersContainer = new Composite(container, SWT.NONE);
		triggersContainer.setLayout(new GridLayout(2, false));
		triggersContainer.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		Label triggersLabel = new Label(triggersContainer, SWT.NONE);
		triggersLabel.setText(Messages.TextEditorPreferencePage_contentAssistTriggers);
		contentAssistTriggersText = new Text(triggersContainer, SWT.BORDER);
		contentAssistTriggersText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		contentAssistTriggersText.setToolTipText(Messages.TextEditorPreferencePage_contentAssistTriggersTooltip);
		contentAssistTriggersText
				.setText(store.getString(CorrosionPreferenceInitializer.CONTENT_ASSIST_TRIGGERS_PREFERENCE));

		smartSemicolonButton = new Button(container, SWT.CHECK);
		smartSemicolonButton.setText(Messages.TextEditorPreferencePage_smartSemicolon);
		smartSemicolonButton.setSelection(store.getBoolean(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE));

		Link textEditorsLink = new Link(container, SWT.NONE);
		textEditorsLink.setText(Messages.TextEditorPreferencePage_linkTextEditorsPref);
		textEditorsLink.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				if (getContainer() instanceof IWorkbenchPreferenceContainer workbenchPreferenceContainer) {
					workbenchPreferenceContainer.openPage("org.eclipse.ui.preferencePages.GeneralTextEditor", null); //$NON-NLS-1$
				}
			}
		});

		Link textMateLink = new Link(container, SWT.NONE);
		textMateLink.setText(Messages.TextEditorPreferencePage_linkTextMatePref);
		textMateLink.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				if (getContainer() instanceof IWorkbenchPreferenceContainer workbenchPreferenceContainer) {
					workbenchPreferenceContainer.openPage("org.eclipse.tm4e.ui.preferences.ThemePreferencePage", null); //$NON-NLS-1$
				}
			}
		});

		Link fontsLink = new Link(container, SWT.NONE);
		fontsLink.setText(Messages.TextEditorPreferencePage_linkColorAndFontsPref);
		fontsLink.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				if (getContainer() instanceof IWorkbenchPreferenceContainer workbenchPreferenceContainer) {
					workbenchPreferenceContainer.openPage("org.eclipse.ui.preferencePages.ColorsAndFonts", null); //$NON-NLS-1$
				}
			}
		});

		return parent;
	}

	@Override
	protected void performDefaults() {
		IPreferenceStore store = getPreferenceStore();
		contentAssistOnTypeButton.setSelection(
				store.getDefaultBoolean(CorrosionPreferenceInitializer.CONTENT_ASSIST_ON_TYPE_PREFERENCE));
		contentAssistTriggersText
				.setText(store.getDefaultString(CorrosionPreferenceInitializer.CONTENT_ASSIST_TRIGGERS_PREFERENCE));
		smartSemicolonButton
				.setSelection(store.getDefaultBoolean(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE));
		super.performDefaults();
	}

	@Override
	public boolean performOk() {
		IPreferenceStore store = getPreferenceStore();
		store.setValue(CorrosionPreferenceInitializer.CONTENT_ASSIST_ON_TYPE_PREFERENCE,
				contentAssistOnTypeButton.getSelection());
		store.setValue(CorrosionPreferenceInitializer.CONTENT_ASSIST_TRIGGERS_PREFERENCE,
				contentAssistTriggersText.getText().replaceAll("\\s", "")); //$NON-NLS-1$ //$NON-NLS-2$
		store.setValue(CorrosionPreferenceInitializer.SMART_SEMICOLON_PREFERENCE, smartSemicolonButton.getSelection());
		return super.performOk();
	}
}