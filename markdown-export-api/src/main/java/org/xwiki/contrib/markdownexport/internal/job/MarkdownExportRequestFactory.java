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
package org.xwiki.contrib.markdownexport.internal.job;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.component.manager.ComponentLookupException;
import org.xwiki.context.concurrent.ContextStoreManager;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.syntax.Syntax;

import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.internal.context.XWikiContextContextStore;

/**
 * Creates the requests of Markdown exports.
 *
 * @version $Id$
 * @since 1.0.0
 */
@Component(roles = MarkdownExportRequestFactory.class)
@Singleton
public class MarkdownExportRequestFactory
{
    @Inject
    private Provider<XWikiContext> xcontextProvider;

    @Inject
    private ContextStoreManager contextStoreManager;

    /**
     * @param documents the pages to export, at least one
     * @return the request to export the given pages as the current user, to a file named after the first page
     * @throws XWikiException if the first page fails to load
     * @throws ComponentLookupException if the context can't be saved
     */
    public MarkdownExportJobRequest createRequest(List<DocumentReference> documents)
        throws XWikiException, ComponentLookupException
    {
        XWikiContext xcontext = this.xcontextProvider.get();

        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setId(MarkdownExportJob.JOB_TYPE, UUID.randomUUID().toString());
        request.setDocuments(documents);
        request.setFileName(xcontext.getWiki().getDocument(documents.get(0), xcontext).getTranslatedDocument(xcontext)
            .getRenderedTitle(Syntax.PLAIN_1_0, xcontext) + ".md");
        // The job exports only the pages that both the user and the author of the calling script are allowed to view
        // (see MarkdownExportScriptService#canView).
        request.setCheckRights(true);
        request.setUserReference(xcontext.getUserReference());
        request.setAuthorReference(xcontext.getAuthorReference());
        // The Markdown file doesn't survive a restart, so neither does the status that refers to it.
        request.setStatusSerialized(false);

        // The pages are rendered as the current user would view them, except for the action: scripts and macros can
        // tell an export from a view, as in the other export formats.
        Map<String, Serializable> context =
            this.contextStoreManager.save(this.contextStoreManager.getSupportedEntries());
        context.put(XWikiContextContextStore.PROP_ACTION, "export");
        request.setContext(context);

        return request;
    }
}
