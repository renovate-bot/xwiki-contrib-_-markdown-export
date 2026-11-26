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

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.component.annotation.Component;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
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
 * @since 1.0
 */
@Component(roles = HTMLConverter.class)
@Singleton
public class HTMLConverter
{
    private static final Set<SyntaxType> HTML_TYPES =
        Set.of(SyntaxType.HTML, SyntaxType.XHTML, SyntaxType.ANNOTATED_HTML, SyntaxType.ANNOTATED_XHTML);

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
                } catch (ParseException e) {
                    this.logger.warn("Failed to convert HTML of page [{}] to Markdown, keeping it as HTML: [{}]. "
                        + "Root cause: [{}]", documentReference, StringUtils.abbreviate(rawBlock.getRawContent(), 100),
                        ExceptionUtils.getRootCauseMessage(e));
                }
            }
        }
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
