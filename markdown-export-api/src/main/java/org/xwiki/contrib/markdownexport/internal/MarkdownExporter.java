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
package org.xwiki.contrib.markdownexport.internal;

import java.io.Writer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.display.internal.DocumentDisplayer;
import org.xwiki.display.internal.DocumentDisplayerParameters;
import org.xwiki.job.event.status.JobProgressManager;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.HeaderBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.listener.HeaderLevel;
import org.xwiki.rendering.listener.MetaData;
import org.xwiki.rendering.renderer.PrintRenderer;
import org.xwiki.rendering.renderer.PrintRendererFactory;
import org.xwiki.rendering.renderer.printer.WikiPrinter;
import org.xwiki.rendering.renderer.printer.WriterWikiPrinter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.security.authorization.ContextualAuthorizationManager;
import org.xwiki.security.authorization.Right;

import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.doc.XWikiDocument;

/**
 * Exports wiki pages to a single Markdown document. Each page starts with its title as a level 1 heading, followed by
 * its content as displayed in view mode, converted for Markdown by {@link PageContentConverter}.
 *
 * @version $Id$
 * @since 1.0
 */
@Component(roles = MarkdownExporter.class)
@Singleton
public class MarkdownExporter
{
    @Inject
    private Provider<XWikiContext> xcontextProvider;

    @Inject
    private ContextualAuthorizationManager authorization;

    @Inject
    @Named("configured")
    private DocumentDisplayer documentDisplayer;

    @Inject
    @Named("markdown/1.2")
    private PrintRendererFactory markdownRendererFactory;

    @Inject
    private PageContentConverter pageContentConverter;

    @Inject
    private JobProgressManager progressManager;

    /**
     * Writes the given pages, in the given order, as one Markdown document. The pages are rendered and written one
     * after the other, so only one of them is held in memory at a time, with one progress step per page. Pages the
     * current user is not allowed to view are skipped. Links between the exported pages point to their headings in
     * the Markdown document (see {@link InternalLinks}).
     *
     * @param documentReferences the pages to export
     * @param writer where to write the Markdown document
     * @param canceled tells whether the export is canceled, in which case it stops before the next page, leaving an
     *            incomplete Markdown document
     * @throws XWikiException if a page fails to load
     */
    public void export(Collection<DocumentReference> documentReferences, Writer writer, BooleanSupplier canceled)
        throws XWikiException
    {
        XWikiContext xcontext = this.xcontextProvider.get();
        List<DocumentReference> exportedDocuments = documentReferences.stream()
            .filter(documentReference -> this.authorization.hasAccess(Right.VIEW, documentReference)).toList();
        InternalLinks internalLinks = new InternalLinks(exportedDocuments);
        WikiPrinter printer = new WriterWikiPrinter(writer);
        // A single renderer for all the pages, so that it separates the blocks of consecutive pages properly.
        PrintRenderer renderer = this.markdownRendererFactory.createRenderer(printer);

        this.progressManager.pushLevelProgress(exportedDocuments.size(), this);
        try {
            renderer.beginDocument(MetaData.EMPTY);
            Iterator<DocumentReference> documents = exportedDocuments.iterator();
            while (documents.hasNext() && !canceled.getAsBoolean()) {
                this.progressManager.startStep(this);
                for (Block block : render(documents.next(), xcontext, internalLinks)) {
                    block.traverse(renderer);
                }
                this.progressManager.endStep(this);
            }
            renderer.endDocument(MetaData.EMPTY);
            internalLinks.printDefinitions(printer);
        } finally {
            this.progressManager.popLevelProgress(this);
        }
    }

    private List<Block> render(DocumentReference documentReference, XWikiContext xcontext,
        InternalLinks internalLinks) throws XWikiException
    {
        XWikiDocument document = xcontext.getWiki().getDocument(documentReference, xcontext)
            .getTranslatedDocument(xcontext);

        DocumentDisplayerParameters parameters = new DocumentDisplayerParameters();
        // Render each page in its own context, as if it was the current page, so that relative references are
        // resolved relative to it.
        parameters.setExecutionContextIsolated(true);
        parameters.setTransformationContextIsolated(true);
        parameters.setTransformationContextRestricted(false);
        parameters.setContentTranslated(false);
        // Macros produce the same output as in view mode, e.g. HTML, which is converted afterwards.
        parameters.setTargetSyntax(Syntax.HTML_5_0);

        XDOM content = this.documentDisplayer.display(document, parameters);
        parameters.setTitleDisplayed(true);
        XDOM title = this.documentDisplayer.display(document, parameters);

        this.pageContentConverter.convert(documentReference, title.getChildren(), content, internalLinks);

        List<Block> blocks = new ArrayList<>();
        blocks.add(new HeaderBlock(title.getChildren(), HeaderLevel.LEVEL1));
        blocks.addAll(content.getChildren());
        return blocks;
    }
}
