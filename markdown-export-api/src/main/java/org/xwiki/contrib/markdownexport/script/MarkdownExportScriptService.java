/*
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * This is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation; either version 2.1 of
 * the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this software; if not, write to the Free
 * Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
 * 02110-1301 USA, or see the FSF site: http://www.fsf.org.
 */
package org.xwiki.contrib.markdownexport.script;

import java.io.Writer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.component.annotation.Component;
import org.xwiki.context.Execution;
import org.xwiki.contrib.markdownexport.internal.MarkdownExporter;
import org.xwiki.export.pdf.internal.job.NavigationTreeDocumentReferenceComparator;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.script.service.ScriptService;
import org.xwiki.security.authorization.ContextualAuthorizationManager;
import org.xwiki.security.authorization.Right;

import com.xpn.xwiki.internal.export.DocumentSelectionResolver;

/**
 * Scripting API to export wiki pages to a single Markdown document.
 *
 * @version $Id$
 * @since 1.0
 */
@Component
@Named(MarkdownExportScriptService.ROLE_HINT)
@Singleton
public class MarkdownExportScriptService implements ScriptService
{
    /**
     * The role hint of this script service.
     */
    public static final String ROLE_HINT = "markdownExport";

    /**
     * The key under which the last encountered error is stored in the current execution context.
     */
    private static final String ERROR_KEY = String.format("scriptservice.%s.error", ROLE_HINT);

    @Inject
    private Logger logger;

    @Inject
    private ContextualAuthorizationManager authorization;

    @Inject
    private DocumentAccessBridge documentAccessBridge;

    @Inject
    private DocumentSelectionResolver documentSelectionResolver;

    /**
     * The comparator caches the page tree, so a new one is needed for each export.
     */
    @Inject
    private Provider<NavigationTreeDocumentReferenceComparator> documentReferenceComparatorProvider;

    @Inject
    private MarkdownExporter exporter;

    @Inject
    private Execution execution;

    /**
     * @return the existing pages selected for export by the current request, through the {@code pages},
     *         {@code excludes} and {@code filter} parameters of the export tree, that the current user is allowed to
     *         view, ordered as in the page tree; hidden pages are included only when selected explicitly; {@code null}
     *         if the selection could not be resolved, see {@link #getLastError()}
     */
    public List<DocumentReference> getSelectedDocuments()
    {
        setError(null);

        try {
            List<DocumentReference> selectedDocuments = new ArrayList<>();
            // Pages selected explicitly are returned by the resolver whether they exist or not.
            for (DocumentReference documentReference : this.documentSelectionResolver.getSelectedDocuments(true)) {
                if (this.authorization.hasAccess(Right.VIEW, documentReference)
                    && this.documentAccessBridge.exists(documentReference)) {
                    selectedDocuments.add(documentReference);
                }
            }
            selectedDocuments.sort(this.documentReferenceComparatorProvider.get());
            return selectedDocuments;
        } catch (Exception e) {
            this.logger.error("Failed to resolve the pages selected for the Markdown export.", e);
            setError(e);
            return null;
        }
    }

    /**
     * Writes the given pages, in the given order, as one Markdown document: each page starts with its title as a level
     * 1 heading, followed by its content, whose headings start at level 2. Pages the current user is not allowed to
     * view are skipped.
     *
     * @param documentReferences the pages to export
     * @param writer where to write the Markdown document
     * @return {@code true} if the export succeeded, {@code false} if it failed, see {@link #getLastError()}; a part
     *         of the Markdown document may have been written already
     */
    public boolean export(Collection<DocumentReference> documentReferences, Writer writer)
    {
        setError(null);

        try {
            this.exporter.export(documentReferences, writer);
            return true;
        } catch (Exception e) {
            this.logger.error("Failed to export [{}] pages to Markdown.", documentReferences.size(), e);
            setError(e);
            return false;
        }
    }

    /**
     * @return the last error encountered by this script service in the current execution context, or {@code null}
     */
    public Exception getLastError()
    {
        return (Exception) this.execution.getContext().getProperty(ERROR_KEY);
    }

    private void setError(Exception e)
    {
        this.execution.getContext().setProperty(ERROR_KEY, e);
    }
}
