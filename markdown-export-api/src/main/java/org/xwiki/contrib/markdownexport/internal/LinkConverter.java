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
import java.util.Set;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.component.annotation.Component;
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
 * Replaces the references to wiki pages and attachments in links and images, since Markdown has no syntax for wiki
 * references. Links to exported pages point to their headings in the export (see {@link InternalLinks}); the other
 * references become absolute URLs, so that they keep working outside the wiki. Other references, such as URLs, are
 * kept.
 *
 * @version $Id$
 * @since 1.0
 */
@Component(roles = LinkConverter.class)
@Singleton
public class LinkConverter
{
    private static final Set<ResourceType> DOCUMENT_TYPES =
        Set.of(ResourceType.DOCUMENT, ResourceType.PAGE, ResourceType.SPACE);

    private static final Set<ResourceType> ATTACHMENT_TYPES =
        Set.of(ResourceType.ATTACHMENT, ResourceType.PAGE_ATTACHMENT);

    @Inject
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @Inject
    private EntityReferenceSerializer<String> entityReferenceSerializer;

    @Inject
    private DocumentAccessBridge documentAccessBridge;

    @Inject
    private LinkLabelGenerator linkLabelGenerator;

    @Inject
    private MarkdownFragments markdownFragments;

    /**
     * @param content the rendered content of a page, modified in place
     * @param documentReference the page, used to resolve relative references in content that doesn't specify its
     *            base reference through {@link MetaData#BASE}
     * @param internalLinks the pages of the export and the links to them
     */
    public void convert(Block content, DocumentReference documentReference, InternalLinks internalLinks)
    {
        String defaultBase = this.entityReferenceSerializer.serialize(documentReference);

        // Images first, since they can be the label of a link.
        for (ImageBlock image : content.<ImageBlock>getBlocks(new ClassBlockMatcher(ImageBlock.class),
            Block.Axes.DESCENDANT)) {
            ResourceReference reference = withBase(image.getReference(), getBase(image, defaultBase));
            if (ATTACHMENT_TYPES.contains(reference.getType())) {
                image.getParent().replaceChild(new ImageBlock(
                    new ResourceReference(getAttachmentURL(reference), ResourceType.URL), image.isFreeStandingURI(),
                    image.getId(), image.getParameters()), image);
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
            String markdownLabel = this.markdownFragments.render(label);
            if (link.getFirstBlock(new ClassBlockMatcher(TableCellBlock.class), Block.Axes.ANCESTOR) != null) {
                // Pipes would end the table cell.
                markdownLabel = markdownLabel.replace("|", "\\|");
            }
            return this.markdownFragments.toBlock(String.format("[%s][%s]", markdownLabel,
                internalLinks.getReference(target, anchor, url)));
        }
        return new LinkBlock(label, new ResourceReference(url, ResourceType.URL), link.isFreeStandingURI(),
            link.getParameters());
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
