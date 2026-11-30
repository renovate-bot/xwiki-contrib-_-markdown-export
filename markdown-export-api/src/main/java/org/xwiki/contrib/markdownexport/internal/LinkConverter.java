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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.markdownexport.internal.WikiURLResolver.PageURL;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.AttachmentReference;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.model.reference.EntityReferenceSerializer;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.MetaDataBlock;
import org.xwiki.rendering.block.TableCellBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.block.match.MetadataBlockMatcher;
import org.xwiki.rendering.listener.MetaData;
import org.xwiki.rendering.listener.reference.AttachmentResourceReference;
import org.xwiki.rendering.listener.reference.DocumentResourceReference;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.renderer.reference.link.LinkLabelGenerator;

/**
 * Replaces the references to wiki pages, attachments and icons and the relative URLs in links and images, since
 * Markdown has no syntax for wiki references, and the Markdown file has no URL that relative URLs could be relative
 * to. Links to exported pages, whether they are wiki references or URLs, point to their headings in the export (see
 * {@link InternalLinks}); the other references become absolute URLs, so that they keep working outside the wiki.
 * Other references, such as URLs of other servers, are kept.
 *
 * @version $Id$
 * @since 1.0.0
 */
@Component(roles = LinkConverter.class)
@Singleton
public class LinkConverter
{
    private static final Set<ResourceType> DOCUMENT_TYPES =
        Set.of(ResourceType.DOCUMENT, ResourceType.PAGE, ResourceType.SPACE);

    private static final Set<ResourceType> ATTACHMENT_TYPES =
        Set.of(ResourceType.ATTACHMENT, ResourceType.PAGE_ATTACHMENT);

    private static final Set<ResourceType> URL_TYPES = Set.of(ResourceType.URL, ResourceType.PATH);

    private static final String ALTERNATIVE_TEXT = "alt";

    @Inject
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @Inject
    private EntityReferenceSerializer<String> entityReferenceSerializer;

    @Inject
    private DocumentAccessBridge documentAccessBridge;

    @Inject
    private AlternativeTextGenerator alternativeTextGenerator;

    @Inject
    private LinkLabelGenerator linkLabelGenerator;

    @Inject
    private MarkdownFragments markdownFragments;

    @Inject
    private WikiURLResolver urlResolver;

    /**
     * @param content the rendered content of a page, modified in place
     * @param documentReference the page, used to resolve relative references in content that doesn't specify its
     *            base reference through {@link MetaData#BASE}, and relative URLs
     * @param internalLinks the pages of the export and the links to them
     */
    public void convert(Block content, DocumentReference documentReference, InternalLinks internalLinks)
    {
        String defaultBase = this.entityReferenceSerializer.serialize(documentReference);

        // Images first, since they can be the label of a link.
        for (ImageBlock image : content.<ImageBlock>getBlocks(new ClassBlockMatcher(ImageBlock.class),
            Block.Axes.DESCENDANT)) {
            String url = getImageURL(withBase(image.getReference(), getBase(image, defaultBase)), documentReference);
            if (url != null) {
                image.getParent().replaceChild(new ImageBlock(new ResourceReference(url, ResourceType.URL),
                    image.isFreeStandingURI(), image.getId(), getImageParameters(image)), image);
            }
        }

        for (LinkBlock link : content.<LinkBlock>getBlocks(new ClassBlockMatcher(LinkBlock.class),
            Block.Axes.DESCENDANT)) {
            ResourceReference reference = withBase(link.getReference(), getBase(link, defaultBase));
            Block replacement = null;
            if (DOCUMENT_TYPES.contains(reference.getType())) {
                replacement = convertDocumentLink(link, reference, internalLinks);
            } else if (ATTACHMENT_TYPES.contains(reference.getType())) {
                replacement = new LinkBlock(link.getChildren(),
                    new ResourceReference(getAttachmentURL(reference), ResourceType.URL), link.isFreeStandingURI(),
                    link.getParameters());
            } else if (URL_TYPES.contains(reference.getType())) {
                replacement = convertURLLink(link, reference, documentReference, internalLinks);
            }
            if (replacement != null) {
                link.getParent().replaceChild(replacement, link);
            }
        }
    }

    private Block convertDocumentLink(LinkBlock link, ResourceReference reference, InternalLinks internalLinks)
    {
        EntityReference entityReference = this.resourceReferenceResolver.resolve(reference,
            ResourceType.PAGE.equals(reference.getType()) ? EntityType.PAGE : EntityType.DOCUMENT);
        // Page references are converted to document references as well.
        DocumentReference target = this.documentAccessBridge.getDocumentReference(entityReference);
        String anchor = reference.getParameter(DocumentResourceReference.ANCHOR);
        String url = this.documentAccessBridge.getDocumentURL(target, "view",
            reference.getParameter(DocumentResourceReference.QUERY_STRING), anchor, true);

        List<Block> label = link.getChildren();
        if (label.isEmpty()) {
            // The label of a link without one is generated from the page, as when the link is displayed.
            label = List.of(new WordBlock(this.linkLabelGenerator.generate(reference)));
        }

        if (internalLinks.isExported(target)) {
            return toInternalLink(link, label, target, anchor, url, internalLinks);
        }
        return new LinkBlock(label, new ResourceReference(url, ResourceType.URL), link.isFreeStandingURI(),
            link.getParameters());
    }

    /**
     * @return a link to the heading of the exported page that the URL displays, an absolute URL if the URL is a
     *         relative one, or {@code null} to keep the link
     */
    private Block convertURLLink(LinkBlock link, ResourceReference reference, DocumentReference documentReference,
        InternalLinks internalLinks)
    {
        boolean isPath = ResourceType.PATH.equals(reference.getType());
        String url = isPath ? this.urlResolver.getAbsoluteURL(reference.getReference(), documentReference)
            : reference.getReference();
        if (url == null) {
            return null;
        }

        PageURL pageURL = this.urlResolver.getPageURL(url, documentReference);
        Block replacement = null;
        if (pageURL != null && internalLinks.isExported(pageURL.document())) {
            // A URL without label is displayed as the URL.
            List<Block> label = link.getChildren().isEmpty() ? List.of(new WordBlock(url)) : link.getChildren();
            replacement = toInternalLink(link, label, pageURL.document(), pageURL.anchor(), url, internalLinks);
        } else if (isPath) {
            replacement = new LinkBlock(link.getChildren(), new ResourceReference(url, ResourceType.URL),
                link.isFreeStandingURI(), link.getParameters());
        }
        return replacement;
    }

    /**
     * @param url the URL of the target, which the link points to if the target has no heading in the export
     * @return a link to the heading of the exported page, or to its heading with the given anchor
     */
    private Block toInternalLink(LinkBlock link, List<Block> label, DocumentReference target, String anchor, String url,
        InternalLinks internalLinks)
    {
        String markdownLabel = this.markdownFragments.render(label);
        if (link.getFirstBlock(new ClassBlockMatcher(TableCellBlock.class), Block.Axes.ANCESTOR) != null) {
            // Pipes would end the table cell.
            markdownLabel = markdownLabel.replace("|", "\\|");
        }
        return this.markdownFragments.toBlock(
            String.format("[%s][%s]", markdownLabel, internalLinks.getReference(target, anchor, url)));
    }

    /**
     * @return the absolute URL of the given image, or {@code null} if the image keeps its reference, e.g. a URL
     */
    private String getImageURL(ResourceReference reference, DocumentReference documentReference)
    {
        String url = null;
        if (ATTACHMENT_TYPES.contains(reference.getType())) {
            url = getAttachmentURL(reference);
        } else if (ResourceType.PATH.equals(reference.getType())) {
            url = this.urlResolver.getAbsoluteURL(reference.getReference(), documentReference);
        } else if (ResourceType.ICON.equals(reference.getType())) {
            url = this.urlResolver.getIconURL(reference.getReference(), documentReference);
        }
        return url;
    }

    /**
     * @return the parameters of the given image, with the alternative text that XWiki's HTML gives an image without
     *         one, e.g. the name of an attachment, rather than the URL that replaces its reference
     */
    private Map<String, String> getImageParameters(ImageBlock image)
    {
        Map<String, String> parameters = new HashMap<>(image.getParameters());
        if (!parameters.containsKey(ALTERNATIVE_TEXT)) {
            parameters.put(ALTERNATIVE_TEXT, this.alternativeTextGenerator.generate(image.getReference()));
        }
        return parameters;
    }

    private String getAttachmentURL(ResourceReference reference)
    {
        EntityReference attachmentReference = this.resourceReferenceResolver.resolve(reference, EntityType.ATTACHMENT);
        return this.documentAccessBridge.getAttachmentURL(new AttachmentReference(attachmentReference),
            reference.getParameter(AttachmentResourceReference.QUERY_STRING), true);
    }

    private String getBase(Block block, String defaultBase)
    {
        MetaDataBlock metaDataBlock =
            block.getFirstBlock(new MetadataBlockMatcher(MetaData.BASE), Block.Axes.ANCESTOR_OR_SELF);
        return metaDataBlock != null ? (String) metaDataBlock.getMetaData().getMetaData(MetaData.BASE) : defaultBase;
    }

    /**
     * @return a copy of the given reference that is resolved relative to the given base, which comes before the base
     *         references of the given reference
     */
    private ResourceReference withBase(ResourceReference reference, String base)
    {
        ResourceReference referenceWithBase = new ResourceReference(reference.getReference(), reference.getType());
        referenceWithBase.setTyped(reference.isTyped());
        referenceWithBase.setParameters(reference.getParameters());
        referenceWithBase.addBaseReference(base);
        referenceWithBase.addBaseReferences(reference.getBaseReferences());
        return referenceWithBase;
    }
}
