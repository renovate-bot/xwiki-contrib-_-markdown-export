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
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.component.annotation.Component;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.parser.ParseException;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.syntax.SyntaxType;
import org.xwiki.rendering.util.ParserUtils;

/**
 * Converts the raw HTML that macros produce (e.g. the content of the {@code html} macro, icons) into rendering blocks,
 * so that it's written as Markdown, as far as Markdown can represent it. Markup without content, such as icons, and
 * scripts disappear. HTML that can't be parsed is kept as it is, since Markdown allows HTML.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component(roles = HTMLConverter.class)
@Singleton
public class HTMLConverter
{
    private static final Set<SyntaxType> HTML_TYPES =
        Set.of(SyntaxType.HTML, SyntaxType.XHTML, SyntaxType.ANNOTATED_HTML, SyntaxType.ANNOTATED_XHTML);

    /**
     * The scheme of an absolute URL (RFC 3986). The HTML parser recognizes URLs in links only by "scheme://", so that
     * e.g. {@code tel:} links become paths.
     */
    private static final Pattern URL_SCHEME = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.\\-]*:");

    private final ParserUtils parserUtils = new ParserUtils();

    @Inject
    @Named("html/5.0")
    private Parser htmlParser;

    @Inject
    private Logger logger;

    /**
     * @param content the rendered content of a page, modified in place
     * @param documentReference the page, used to report HTML that can't be parsed
     */
    public void convert(Block content, DocumentReference documentReference)
    {
        for (RawBlock rawBlock : content.<RawBlock>getBlocks(new ClassBlockMatcher(RawBlock.class),
            Block.Axes.DESCENDANT)) {
            if (HTML_TYPES.contains(rawBlock.getSyntax().getType())) {
                try {
                    List<Block> blocks =
                        this.htmlParser.parse(new StringReader(rawBlock.getRawContent())).getChildren();
                    if (isInline(rawBlock)) {
                        this.parserUtils.removeTopLevelParagraph(blocks);
                    }
                    rawBlock.getParent().replaceChild(blocks, rawBlock);
                    blocks.forEach(HTMLConverter::convertReferences);
                } catch (ParseException e) {
                    this.logger.warn("Failed to convert HTML of page [{}] to Markdown, keeping it as HTML: [{}]. "
                        + "Root cause: [{}]", documentReference, StringUtils.abbreviate(rawBlock.getRawContent(), 100),
                        ExceptionUtils.getRootCauseMessage(e));
                }
            }
        }
    }

    /**
     * Types the sources of the parsed images and the targets of the parsed links as what they are in HTML: absolute
     * URLs, or paths relative to the URL of the page. The HTML parser takes the source of an image for a wiki image
     * reference, e.g. {@code /xwiki/bin/download/XWiki/Alice/avatar.png} for an attachment of the exported page, and
     * a link to a URL without "//" after its scheme, e.g. {@code tel:}, for a path.
     */
    private static void convertReferences(Block block)
    {
        for (ImageBlock image : block.<ImageBlock>getBlocks(new ClassBlockMatcher(ImageBlock.class),
            Block.Axes.DESCENDANT_OR_SELF)) {
            if (!image.getReference().isTyped()) {
                image.getParent().replaceChild(new ImageBlock(toURLReference(image.getReference()),
                    image.isFreeStandingURI(), image.getId(), image.getParameters()), image);
            }
        }
        for (LinkBlock link : block.<LinkBlock>getBlocks(new ClassBlockMatcher(LinkBlock.class),
            Block.Axes.DESCENDANT_OR_SELF)) {
            if (ResourceType.PATH.equals(link.getReference().getType())) {
                link.getParent().replaceChild(new LinkBlock(link.getChildren(), toURLReference(link.getReference()),
                    link.isFreeStandingURI(), link.getParameters()), link);
            }
        }
    }

    private static ResourceReference toURLReference(ResourceReference reference)
    {
        String url = reference.getReference();
        ResourceReference urlReference =
            new ResourceReference(url, URL_SCHEME.matcher(url).lookingAt() ? ResourceType.URL : ResourceType.PATH);
        urlReference.setParameters(reference.getParameters());
        return urlReference;
    }

    /**
     * @return {@code true} if the macro that produced the raw block is inline, like XWiki macros decide whether to
     *         parse their content as inline content
     */
    private boolean isInline(RawBlock rawBlock)
    {
        MacroMarkerBlock macroOutput =
            rawBlock.getFirstBlock(new ClassBlockMatcher(MacroMarkerBlock.class), Block.Axes.ANCESTOR);
        return macroOutput != null && macroOutput.isInline();
    }
}
