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

import java.util.List;
import java.util.Map;

import jakarta.inject.Named;
import jakarta.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.bridge.SkinAccessBridge;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.AttachmentReference;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.model.reference.PageReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.TableBlock;
import org.xwiki.rendering.block.TableCellBlock;
import org.xwiki.rendering.block.TableRowBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.internal.renderer.DefaultAttachmentURILabelGenerator;
import org.xwiki.rendering.internal.renderer.DefaultLinkLabelGenerator;
import org.xwiki.rendering.internal.renderer.XWikiAttachmentURILabelGenerator;
import org.xwiki.rendering.internal.renderer.XWikiLinkLabelGenerator;
import org.xwiki.rendering.internal.resolver.DefaultResourceReferenceEntityReferenceResolver;
import org.xwiki.rendering.listener.MetaData;
import org.xwiki.rendering.listener.reference.AttachmentResourceReference;
import org.xwiki.rendering.listener.reference.DocumentResourceReference;
import org.xwiki.rendering.listener.reference.PageAttachmentResourceReference;
import org.xwiki.rendering.listener.reference.PageResourceReference;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.listener.reference.SpaceResourceReference;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;
import org.xwiki.rendering.renderer.reference.link.LinkLabelGenerator;
import org.xwiki.rendering.renderer.reference.link.URILabelGenerator;
import org.xwiki.resource.ResourceReferenceResolver;
import org.xwiki.resource.ResourceTypeResolver;
import org.xwiki.resource.entity.EntityResourceAction;
import org.xwiki.resource.entity.EntityResourceReference;
import org.xwiki.test.LogLevel;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;
import org.xwiki.url.ExtendedURL;
import org.xwiki.url.internal.DefaultResourceReferenceResolver;
import org.xwiki.url.internal.DefaultResourceTypeResolver;

import com.xpn.xwiki.DefaultSkinAccessBridge;
import com.xpn.xwiki.XWiki;
import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.doc.DefaultDocumentAccessBridge;
import com.xpn.xwiki.internal.XWikiContextProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link LinkConverter}.
 *
 * @version $Id$
 */
@ComponentTest
// Exclude the implementations of the mocked components.
@AllComponents(excludes = {
    DefaultResourceReferenceEntityReferenceResolver.class,
    DefaultDocumentAccessBridge.class,
    DefaultSkinAccessBridge.class,
    DefaultAttachmentURILabelGenerator.class,
    XWikiAttachmentURILabelGenerator.class,
    XWikiLinkLabelGenerator.class,
    DefaultLinkLabelGenerator.class,
    XWikiContextProvider.class,
    DefaultResourceTypeResolver.class,
    DefaultResourceReferenceResolver.class
})
class LinkConverterTest
{
    private static final DocumentReference EXPORTED_DOCUMENT = new DocumentReference("wiki", "Exported", "Page");

    private static final String BASE = "wiki:Base.Page";

    private static final DocumentReference TARGET_DOCUMENT = new DocumentReference("wiki", "Target", "Page");

    private static final String TARGET_URL = "https://www.example.org/xwiki/bin/view/Target/Page";

    private static final String DOWNLOAD_URL = "https://www.example.org/xwiki/bin/download/Target/Page/";

    private static final DocumentReference OTHER_DOCUMENT = new DocumentReference("wiki", "Other", "Page");

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private LinkLabelGenerator linkLabelGenerator;

    @MockComponent
    private SkinAccessBridge skinAccessBridge;

    @MockComponent
    @Named("attach")
    private URILabelGenerator attachmentLabelGenerator;

    @MockComponent
    private Provider<XWikiContext> xcontextProvider;

    @MockComponent
    private ResourceTypeResolver<ExtendedURL> urlTypeResolver;

    @MockComponent
    private ResourceReferenceResolver<ExtendedURL> urlReferenceResolver;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @Mock
    private XWikiContext xcontext;

    @Mock
    private XWiki xwiki;

    @BeforeEach
    void beforeEach()
    {
        when(this.documentAccessBridge.getDocumentReference(TARGET_DOCUMENT)).thenReturn(TARGET_DOCUMENT);
        // Relative URLs are relative to the URL of the exported page.
        when(this.documentAccessBridge.getDocumentURL(EXPORTED_DOCUMENT, "view", null, null, true))
            .thenReturn("https://www.example.org/xwiki/bin/view/Exported/Page");
        when(this.xcontextProvider.get()).thenReturn(this.xcontext);
        when(this.xcontext.getWiki()).thenReturn(this.xwiki);
        when(this.xwiki.getWebAppPath(this.xcontext)).thenReturn("xwiki/");
    }

    @Test
    void convertLinksToExportedPage() throws Exception
    {
        DocumentResourceReference headingReference = new DocumentResourceReference("Target.Page");
        headingReference.setAnchor("HDetails");
        XDOM xdom = withBase(link("page", new DocumentResourceReference("Target.Page")), new SpaceBlock(),
            link("heading|section", headingReference));
        resolve("Target.Page", BASE, EntityType.DOCUMENT, TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, null, true))
            .thenReturn(TARGET_URL);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, "HDetails", true))
            .thenReturn(TARGET_URL + "#HDetails");
        InternalLinks internalLinks = new InternalLinks(List.of(EXPORTED_DOCUMENT, TARGET_DOCUMENT));

        convert(xdom, internalLinks);

        assertEquals("[page][export-link-1] [heading|section][export-link-2]", toMarkdown(xdom));
        internalLinks.addPageTitle(TARGET_DOCUMENT, "Target");
        internalLinks.addHeading(TARGET_DOCUMENT, "HDetails", "Details");
        assertEquals("\n\n[export-link-1]: #target\n[export-link-2]: #details", printDefinitions(internalLinks));
    }

    @Test
    void convertLinkToExportedPageInTableCell() throws Exception
    {
        XDOM xdom = new XDOM(List.of(new TableBlock(List.of(new TableRowBlock(List.of(
            new TableCellBlock(List.of(link("a|b", new DocumentResourceReference("Target.Page"))))))))));
        xdom.getMetaData().addMetaData(MetaData.BASE, BASE);
        resolve("Target.Page", BASE, EntityType.DOCUMENT, TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, null, true))
            .thenReturn(TARGET_URL);

        convert(xdom, new InternalLinks(List.of(EXPORTED_DOCUMENT, TARGET_DOCUMENT)));

        // Pipes would end the table cell.
        assertEquals("[a\\|b][export-link-1]",
            xdom.<RawBlock>getBlocks(new ClassBlockMatcher(RawBlock.class), Block.Axes.DESCENDANT).get(0)
                .getRawContent());
    }

    @Test
    void convertDocumentLinkRelativeToBase() throws Exception
    {
        DocumentResourceReference reference = new DocumentResourceReference("Target.Page");
        reference.setAnchor("H1");
        reference.setQueryString("a=b");
        XDOM xdom = withBase(link("label", reference));
        resolve("Target.Page", BASE, EntityType.DOCUMENT, TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", "a=b", "H1", true))
            .thenReturn(TARGET_URL + "?a=b#H1");

        convert(xdom);

        assertEquals("[label](" + TARGET_URL + "?a=b#H1)", toMarkdown(xdom));
    }

    @Test
    void convertDocumentLinkWithoutBase() throws Exception
    {
        XDOM xdom = new XDOM(List.of(link("label", new DocumentResourceReference("Target.Page"))));
        resolve("Target.Page", "wiki:Exported.Page", EntityType.DOCUMENT, TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, null, true))
            .thenReturn(TARGET_URL);

        convert(xdom);

        assertEquals("[label](" + TARGET_URL + ")", toMarkdown(xdom));
    }

    @Test
    void generateLabelOfDocumentLink() throws Exception
    {
        XDOM xdom = withBase(link("", new DocumentResourceReference("Target.Page")));
        resolve("Target.Page", BASE, EntityType.DOCUMENT, TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, null, true))
            .thenReturn(TARGET_URL);
        when(this.linkLabelGenerator.generate(argThat(reference -> isBasedOn(reference, "Target.Page", BASE))))
            .thenReturn("Target Title");

        convert(xdom);

        assertEquals("[Target Title](" + TARGET_URL + ")", toMarkdown(xdom));
    }

    @Test
    void convertPageLink() throws Exception
    {
        XDOM xdom = withBase(link("label", new PageResourceReference("Target/Page")));
        PageReference targetPage = new PageReference("wiki", "Target", "Page");
        resolve("Target/Page", BASE, EntityType.PAGE, targetPage);
        when(this.documentAccessBridge.getDocumentReference(targetPage)).thenReturn(TARGET_DOCUMENT);
        when(this.documentAccessBridge.getDocumentURL(TARGET_DOCUMENT, "view", null, null, true))
            .thenReturn(TARGET_URL);

        convert(xdom);

        assertEquals("[label](" + TARGET_URL + ")", toMarkdown(xdom));
    }

    @Test
    void convertSpaceLink() throws Exception
    {
        XDOM xdom = withBase(link("label", new SpaceResourceReference("Target")));
        DocumentReference targetHome = new DocumentReference("wiki", "Target", "WebHome");
        resolve("Target", BASE, EntityType.DOCUMENT, targetHome);
        when(this.documentAccessBridge.getDocumentReference(targetHome)).thenReturn(targetHome);
        when(this.documentAccessBridge.getDocumentURL(targetHome, "view", null, null, true))
            .thenReturn("https://www.example.org/xwiki/bin/view/Target/");

        convert(xdom);

        assertEquals("[label](https://www.example.org/xwiki/bin/view/Target/)", toMarkdown(xdom));
    }

    @Test
    void convertPageAttachmentImage() throws Exception
    {
        XDOM xdom = withBase(new ImageBlock(new PageAttachmentResourceReference("Target/Page/logo.png"), false,
            Map.of("alt", "Logo")));
        AttachmentReference logo = new AttachmentReference("logo.png", TARGET_DOCUMENT);
        resolve("Target/Page/logo.png", BASE, EntityType.ATTACHMENT, logo);
        when(this.documentAccessBridge.getAttachmentURL(logo, null, true)).thenReturn(DOWNLOAD_URL + "logo.png");

        convert(xdom);

        assertEquals("![Logo](" + DOWNLOAD_URL + "logo.png)", toMarkdown(xdom));
    }

    @Test
    void labelImageWithoutAlternativeText() throws Exception
    {
        // As in the HTML of the image, rather than with the URL that replaces the reference.
        AttachmentResourceReference reference = new AttachmentResourceReference("Target.Page@logo.png");
        XDOM xdom = withBase(new ImageBlock(reference, false));
        AttachmentReference logo = new AttachmentReference("logo.png", TARGET_DOCUMENT);
        resolve("Target.Page@logo.png", BASE, EntityType.ATTACHMENT, logo);
        when(this.documentAccessBridge.getAttachmentURL(logo, null, true)).thenReturn(DOWNLOAD_URL + "logo.png");
        when(this.attachmentLabelGenerator.generateLabel(reference)).thenReturn("logo.png");

        convert(xdom);

        assertEquals("![logo.png](" + DOWNLOAD_URL + "logo.png)", toMarkdown(xdom));
    }

    @Test
    void keepEmptyAlternativeTextOfImage() throws Exception
    {
        // E.g. a decorative image in the HTML of a macro.
        XDOM xdom = withBase(new ImageBlock(new ResourceReference("/xwiki/resources/icons/xwiki/noavatar.png",
            ResourceType.PATH), false, Map.of("alt", "")));

        convert(xdom);

        ImageBlock image = xdom.getFirstBlock(new ClassBlockMatcher(ImageBlock.class), Block.Axes.DESCENDANT);
        assertEquals(ResourceType.URL, image.getReference().getType());
        assertEquals(Map.of("alt", ""), image.getParameters());
    }

    @Test
    void convertIconImage() throws Exception
    {
        // E.g. the image that the icon transformation puts in place of (/).
        XDOM xdom = withBase(new WordBlock("allowed"), new SpaceBlock(),
            new ImageBlock(new ResourceReference("accept", ResourceType.ICON), true));
        when(this.skinAccessBridge.getIconURL("accept")).thenReturn("/xwiki/resources/icons/silk/accept.png?v=1");

        convert(xdom);

        assertEquals("allowed ![accept](https://www.example.org/xwiki/resources/icons/silk/accept.png?v=1)",
            toMarkdown(xdom));
    }

    @Test
    void convertAttachmentLinkAndImage() throws Exception
    {
        AttachmentResourceReference pdfReference = new AttachmentResourceReference("file.pdf");
        pdfReference.setQueryString("force-download=1");
        XDOM xdom = withBase(link("label", pdfReference), new SpaceBlock(),
            new ImageBlock(new AttachmentResourceReference("logo.png"), false, Map.of("alt", "Logo")));
        AttachmentReference pdf = new AttachmentReference("file.pdf", TARGET_DOCUMENT);
        AttachmentReference logo = new AttachmentReference("logo.png", TARGET_DOCUMENT);
        resolve("file.pdf", BASE, EntityType.ATTACHMENT, pdf);
        resolve("logo.png", BASE, EntityType.ATTACHMENT, logo);
        when(this.documentAccessBridge.getAttachmentURL(pdf, "force-download=1", true))
            .thenReturn(DOWNLOAD_URL + "file.pdf?force-download=1");
        when(this.documentAccessBridge.getAttachmentURL(logo, null, true)).thenReturn(DOWNLOAD_URL + "logo.png");

        convert(xdom);

        assertEquals("[label](" + DOWNLOAD_URL + "file.pdf?force-download=1) ![Logo](" + DOWNLOAD_URL + "logo.png)",
            toMarkdown(xdom));
    }

    @Test
    void convertPathLinksAndImages() throws Exception
    {
        // E.g. the link to a user profile with the avatar of the user, in the HTML that a macro produces.
        XDOM xdom = withBase(link("details", new ResourceReference("/xwiki/bin/view/Target/Page#HDetails",
            ResourceType.PATH)), new SpaceBlock(),
            link("other", new ResourceReference("/xwiki/bin/view/Other/Page", ResourceType.PATH)), new SpaceBlock(),
            new ImageBlock(new ResourceReference("/xwiki/bin/download/XWiki/Alice/avatar.png", ResourceType.PATH),
                false, Map.of("alt", "Alice")));
        displayPage(List.of("bin", "view", "Target", "Page"), TARGET_DOCUMENT, "HDetails");
        displayPage(List.of("bin", "view", "Other", "Page"), OTHER_DOCUMENT, null);
        InternalLinks internalLinks = new InternalLinks(List.of(EXPORTED_DOCUMENT, TARGET_DOCUMENT));

        convert(xdom, internalLinks);

        assertEquals("[details][export-link-1] [other](https://www.example.org/xwiki/bin/view/Other/Page) "
            + "![Alice](https://www.example.org/xwiki/bin/download/XWiki/Alice/avatar.png)", toMarkdown(xdom));
        internalLinks.addHeading(TARGET_DOCUMENT, "HDetails", "Details");
        assertEquals("\n\n[export-link-1]: #details", printDefinitions(internalLinks));
    }

    @Test
    void convertURLLinksToExportedPage() throws Exception
    {
        XDOM xdom = withBase(link("page", new ResourceReference(TARGET_URL, ResourceType.URL)), new SpaceBlock(),
            new LinkBlock(List.of(), new ResourceReference(TARGET_URL, ResourceType.URL), true));
        displayPage(List.of("bin", "view", "Target", "Page"), TARGET_DOCUMENT, null);
        InternalLinks internalLinks = new InternalLinks(List.of(EXPORTED_DOCUMENT, TARGET_DOCUMENT));

        convert(xdom, internalLinks);

        // A URL without label is displayed as the URL.
        assertEquals("[page][export-link-1] [" + TARGET_URL + "][export-link-1]", toMarkdown(xdom));
        internalLinks.addPageTitle(TARGET_DOCUMENT, "Target");
        assertEquals("\n\n[export-link-1]: #target", printDefinitions(internalLinks));
    }

    @Test
    void keepPathLinkThatCannotBeResolved() throws Exception
    {
        XDOM xdom = withBase(link("label", new ResourceReference("unknown://x", ResourceType.PATH)));
        List<ResourceReference> references = getLinkReferences(xdom);

        convert(xdom);

        assertEquals(references, getLinkReferences(xdom));
        assertEquals("Failed to resolve the URL [unknown://x] of page [wiki:Exported.Page]. "
            + "Root cause: [MalformedURLException: unknown protocol: unknown]", this.logCapture.getMessage(0));
    }

    @Test
    void keepExternalAndUnresolvedReferences() throws Exception
    {
        displayPage(List.of("bin", "view", "Other", "Page"), OTHER_DOCUMENT, null);
        XDOM xdom = withBase(link("", new ResourceReference("https://www.xwiki.org", ResourceType.URL)),
            new SpaceBlock(), link("other", new ResourceReference("https://www.example.org/xwiki/bin/view/Other/Page",
                ResourceType.URL)),
            new SpaceBlock(), link("mail", new ResourceReference("john@example.org", ResourceType.MAILTO)),
            new SpaceBlock(), link("label", new ResourceReference("wikipedia:XWiki", ResourceType.INTERWIKI)));

        List<ResourceReference> references = getLinkReferences(xdom);

        convert(xdom);

        assertEquals(references, getLinkReferences(xdom));
    }

    private static List<ResourceReference> getLinkReferences(XDOM xdom)
    {
        return xdom.<LinkBlock>getBlocks(new ClassBlockMatcher(LinkBlock.class), Block.Axes.DESCENDANT).stream()
            .map(LinkBlock::getReference).toList();
    }

    private static LinkBlock link(String label, ResourceReference reference)
    {
        return new LinkBlock(label.isEmpty() ? List.of() : List.of(new WordBlock(label)), reference, false);
    }

    private static XDOM withBase(Block... inlineBlocks)
    {
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(inlineBlocks))));
        xdom.getMetaData().addMetaData(MetaData.BASE, BASE);
        return xdom;
    }

    private void displayPage(List<String> urlSegments, DocumentReference document, String anchor) throws Exception
    {
        when(this.urlTypeResolver.resolve(any(), any())).thenReturn(EntityResourceReference.TYPE);
        when(this.urlReferenceResolver.resolve(argThat(url -> url != null && urlSegments.equals(url.getSegments())),
            eq(EntityResourceReference.TYPE), any()))
            .thenReturn(new EntityResourceReference(document, EntityResourceAction.VIEW, anchor));
    }

    private void resolve(String reference, String base, EntityType entityType, EntityReference result)
    {
        when(this.resourceReferenceResolver.resolve(argThat(resourceReference -> isBasedOn(resourceReference,
            reference, base)), eq(entityType))).thenReturn(result);
    }

    private static boolean isBasedOn(ResourceReference resourceReference, String reference, String base)
    {
        return resourceReference != null && reference.equals(resourceReference.getReference())
            && List.of(base).equals(resourceReference.getBaseReferences());
    }

    private void convert(XDOM xdom) throws Exception
    {
        convert(xdom, new InternalLinks(List.of(EXPORTED_DOCUMENT)));
    }

    private void convert(XDOM xdom, InternalLinks internalLinks) throws Exception
    {
        this.componentManager.<LinkConverter>getInstance(LinkConverter.class).convert(xdom, EXPORTED_DOCUMENT,
            internalLinks);
    }

    private static String printDefinitions(InternalLinks internalLinks)
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        internalLinks.printDefinitions(printer);
        return printer.toString();
    }

    private String toMarkdown(XDOM xdom) throws Exception
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        this.componentManager.<BlockRenderer>getInstance(BlockRenderer.class, "markdown/1.2").render(xdom, printer);
        return printer.toString();
    }
}
