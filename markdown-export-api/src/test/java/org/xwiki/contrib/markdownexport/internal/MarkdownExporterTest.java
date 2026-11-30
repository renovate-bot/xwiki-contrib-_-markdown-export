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

import java.io.StringReader;
import java.io.StringWriter;
import java.util.List;

import jakarta.inject.Named;
import jakarta.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.configuration.ConfigurationSource;
import org.xwiki.configuration.internal.MemoryConfigurationSource;
import org.xwiki.display.internal.ConfiguredDocumentDisplayer;
import org.xwiki.display.internal.DocumentDisplayer;
import org.xwiki.display.internal.DocumentDisplayerParameters;
import org.xwiki.job.event.status.JobProgressManager;
import org.xwiki.job.internal.DefaultJobProgressManager;
import org.xwiki.localization.ContextualLocalizationManager;
import org.xwiki.localization.internal.DefaultContextualLocalizationManager;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.HeaderBlock;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.internal.renderer.DefaultLinkLabelGenerator;
import org.xwiki.rendering.internal.renderer.XWikiLinkLabelGenerator;
import org.xwiki.rendering.internal.resolver.DefaultResourceReferenceEntityReferenceResolver;
import org.xwiki.rendering.listener.HeaderLevel;
import org.xwiki.rendering.listener.reference.DocumentResourceReference;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.renderer.reference.link.LinkLabelGenerator;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.resource.ResourceReferenceResolver;
import org.xwiki.resource.ResourceTypeResolver;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;
import org.xwiki.url.ExtendedURL;
import org.xwiki.url.internal.DefaultResourceReferenceResolver;
import org.xwiki.url.internal.DefaultResourceTypeResolver;

import com.xpn.xwiki.XWiki;
import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.doc.DefaultDocumentAccessBridge;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.internal.XWikiContextProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MarkdownExporter}.
 *
 * @version $Id$
 */
@ComponentTest
// Exclude the implementations of the mocked components.
@AllComponents(excludes = {
    DefaultResourceReferenceEntityReferenceResolver.class,
    DefaultDocumentAccessBridge.class,
    XWikiLinkLabelGenerator.class,
    DefaultLinkLabelGenerator.class,
    XWikiContextProvider.class,
    ConfiguredDocumentDisplayer.class,
    DefaultContextualLocalizationManager.class,
    DefaultJobProgressManager.class,
    DefaultResourceTypeResolver.class,
    DefaultResourceReferenceResolver.class
})
class MarkdownExporterTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference BOB = new DocumentReference("wiki", "Space", "Bob");

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    private Provider<XWikiContext> xcontextProvider;

    @MockComponent
    @Named("configured")
    private DocumentDisplayer documentDisplayer;

    @MockComponent
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private LinkLabelGenerator linkLabelGenerator;

    @MockComponent
    private ContextualLocalizationManager localization;

    // The URL resolution of the wiki, which needs the configuration of a wiki, and which the tests don't use.
    @MockComponent
    private ResourceTypeResolver<ExtendedURL> urlTypeResolver;

    @MockComponent
    private ResourceReferenceResolver<ExtendedURL> urlReferenceResolver;

    @MockComponent
    private JobProgressManager progressManager;

    @Mock
    private XWikiContext xcontext;

    @Mock
    private XWiki xwiki;

    @BeforeEach
    void beforeEach() throws Exception
    {
        // The HTML parser reads xwiki.properties, which can't be loaded outside a servlet container.
        this.componentManager.registerComponent(ConfigurationSource.class, "xwikiproperties",
            new MemoryConfigurationSource());
        when(this.xcontextProvider.get()).thenReturn(this.xcontext);
        when(this.xcontext.getWiki()).thenReturn(this.xwiki);
    }

    @Test
    void exportWithTitlesAndNormalizedHeadings() throws Exception
    {
        mockDocument(ALICE, "Alice", "= One =\n\nText\n\n== Two ==");
        mockDocument(BOB, "Bob", "=== Three ===\n\nMore text");

        assertEquals("# Alice\n\n## One\n\nText\n\n### Two\n\n# Bob\n\n## Three\n\nMore text",
            export(List.of(ALICE, BOB)));
    }

    @Test
    void writeIconsAsTheirSymbols() throws Exception
    {
        // The icons that XWiki's icon transformation puts in place of (/), in the title and in the content.
        mockDocument(ALICE, List.of(new WordBlock("Status"), new SpaceBlock(), icon("accept")), new XDOM(
            List.of(new ParagraphBlock(List.of(new WordBlock("Allowed"), new SpaceBlock(), icon("accept"))))));

        assertEquals("# Status (/)\n\nAllowed (/)", export(List.of(ALICE)));
    }

    @Test
    void reportProgressPerPage() throws Exception
    {
        mockDocument(ALICE, "Alice", "Text A");
        mockDocument(BOB, "Bob", "Text B");
        MarkdownExporter exporter = this.componentManager.getInstance(MarkdownExporter.class);

        exporter.export(List.of(ALICE, BOB), new StringWriter(), () -> false);

        InOrder inOrder = inOrder(this.progressManager);
        inOrder.verify(this.progressManager).pushLevelProgress(2, exporter);
        inOrder.verify(this.progressManager).startStep(exporter);
        inOrder.verify(this.progressManager).endStep(exporter);
        inOrder.verify(this.progressManager).startStep(exporter);
        inOrder.verify(this.progressManager).endStep(exporter);
        inOrder.verify(this.progressManager).popLevelProgress(exporter);
    }

    @Test
    void stopWhenCanceled() throws Exception
    {
        mockDocument(ALICE, "Alice", "Text A");
        mockDocument(BOB, "Bob", "Text B");
        MarkdownExporter exporter = this.componentManager.getInstance(MarkdownExporter.class);

        // Canceled once the first page is loaded.
        exporter.export(List.of(ALICE, BOB), new StringWriter(),
            () -> !mockingDetails(this.xwiki).getInvocations().isEmpty());

        verify(this.xwiki).getDocument(ALICE, this.xcontext);
        verify(this.xwiki, never()).getDocument(BOB, this.xcontext);
    }

    @Test
    void exportInTheGivenOrder() throws Exception
    {
        mockDocument(ALICE, "Alice", "Text A");
        mockDocument(BOB, "Bob", "Text B");

        assertEquals("# Bob\n\nText B\n\n# Alice\n\nText A", export(List.of(BOB, ALICE)));
    }

    @Test
    void convertCodeAndLinks() throws Exception
    {
        XDOM content = parse("Text {{{verbatim}}}");
        content.getChildren().get(0).addChildren(List.of(new SpaceBlock(),
            new LinkBlock(List.of(new WordBlock("label")), new DocumentResourceReference("Target.Page"), false)));
        mockDocument(ALICE, "Alice", content);
        DocumentReference target = new DocumentReference("wiki", "Target", "Page");
        when(this.resourceReferenceResolver.resolve(argThat(reference -> reference != null
            && List.of("wiki:Space.Alice").equals(reference.getBaseReferences())), eq(EntityType.DOCUMENT)))
            .thenReturn(target);
        when(this.documentAccessBridge.getDocumentReference(target)).thenReturn(target);
        when(this.documentAccessBridge.getDocumentURL(target, "view", null, null, true))
            .thenReturn("https://www.example.org/xwiki/bin/view/Target/Page");

        assertEquals("# Alice\n\nText `verbatim` [label](https://www.example.org/xwiki/bin/view/Target/Page)",
            export(List.of(ALICE)));
    }

    @Test
    void linkToHeadingsInTheExport() throws Exception
    {
        DocumentResourceReference reference = new DocumentResourceReference("Bob");
        reference.setAnchor("HDetails");
        XDOM content = parse("See");
        content.getChildren().get(0).addChildren(List.of(new SpaceBlock(),
            new LinkBlock(List.of(new WordBlock("details")), reference, false)));
        mockDocument(ALICE, "Alice", content);
        mockDocument(BOB, "Bob", "== Details ==\n\nText");
        when(this.resourceReferenceResolver.resolve(argThat(resourceReference -> resourceReference != null
            && "Bob".equals(resourceReference.getReference())), eq(EntityType.DOCUMENT))).thenReturn(BOB);
        when(this.documentAccessBridge.getDocumentReference(BOB)).thenReturn(BOB);

        assertEquals("# Alice\n\nSee [details][export-link-1]\n\n# Bob\n\n## Details\n\nText\n\n"
            + "[export-link-1]: #details", export(List.of(ALICE, BOB)));
    }

    @Test
    void generateAnchorsWithSymbolsOfIcons() throws Exception
    {
        // The symbol of the icon, "(y)", is part of the text that the anchor of the heading is generated from.
        DocumentResourceReference reference = new DocumentResourceReference("Bob");
        reference.setAnchor("HDone");
        XDOM content = parse("See");
        content.getChildren().get(0).addChildren(List.of(new SpaceBlock(),
            new LinkBlock(List.of(new WordBlock("done")), reference, false)));
        mockDocument(ALICE, "Alice", content);
        mockDocument(BOB, "Bob", new XDOM(List.of(new HeaderBlock(
            List.of(new WordBlock("Done"), new SpaceBlock(), icon("thumb_up")), HeaderLevel.LEVEL1, "HDone"))));
        when(this.resourceReferenceResolver.resolve(argThat(resourceReference -> resourceReference != null
            && "Bob".equals(resourceReference.getReference())), eq(EntityType.DOCUMENT))).thenReturn(BOB);
        when(this.documentAccessBridge.getDocumentReference(BOB)).thenReturn(BOB);

        assertEquals("# Alice\n\nSee [done][export-link-1]\n\n# Bob\n\n## Done (y)\n\n"
            + "[export-link-1]: #done-y", export(List.of(ALICE, BOB)));
    }

    @Test
    void exportNothing() throws Exception
    {
        assertEquals("", export(List.of()));
    }

    private String export(List<DocumentReference> documents) throws Exception
    {
        StringWriter writer = new StringWriter();
        this.componentManager.<MarkdownExporter>getInstance(MarkdownExporter.class).export(documents, writer,
            () -> false);
        return writer.toString();
    }

    private XDOM parse(String content) throws Exception
    {
        return this.componentManager.<Parser>getInstance(Parser.class, "xwiki/2.1").parse(new StringReader(content));
    }

    private void mockDocument(DocumentReference reference, String title, String content) throws Exception
    {
        mockDocument(reference, title, parse(content));
    }

    private void mockDocument(DocumentReference reference, String title, XDOM content) throws Exception
    {
        mockDocument(reference, List.of(new WordBlock(title)), content);
    }

    private void mockDocument(DocumentReference reference, List<Block> title, XDOM content) throws Exception
    {
        XWikiDocument document = mock(XWikiDocument.class);
        XWikiDocument translatedDocument = mock(XWikiDocument.class);
        when(this.xwiki.getDocument(reference, this.xcontext)).thenReturn(document);
        when(document.getTranslatedDocument(this.xcontext)).thenReturn(translatedDocument);

        when(this.documentDisplayer.display(eq(translatedDocument),
            argThat(parameters -> isViewDisplay(parameters) && !parameters.isTitleDisplayed())))
            .thenReturn(content);
        when(this.documentDisplayer.display(eq(translatedDocument),
            argThat(parameters -> isViewDisplay(parameters) && parameters.isTitleDisplayed())))
            .thenReturn(new XDOM(title));
    }

    private static ImageBlock icon(String name)
    {
        return new ImageBlock(new ResourceReference(name, ResourceType.ICON), true);
    }

    private static boolean isViewDisplay(DocumentDisplayerParameters parameters)
    {
        // The content is rendered as in view mode, in the context of the exported document.
        return parameters != null && parameters.isExecutionContextIsolated()
            && parameters.isTransformationContextIsolated() && !parameters.isTransformationContextRestricted()
            && Syntax.HTML_5_0.equals(parameters.getTargetSyntax());
    }
}
