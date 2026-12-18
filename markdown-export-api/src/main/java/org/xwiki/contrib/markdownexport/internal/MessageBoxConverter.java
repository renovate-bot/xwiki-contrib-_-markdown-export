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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.localization.ContextualLocalizationManager;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.FormatBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.MetaDataBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.listener.Format;
import org.xwiki.rendering.listener.MetaData;

/**
 * Writes the boxes of the message macros ({@code info}, {@code warning}, {@code error} and {@code success}) as block
 * quotes that start with the bold label of the message type, e.g. "<strong>Information:</strong>", followed by the
 * box title, if any. Markdown has no boxes, and the icon of a box is HTML.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component(roles = MessageBoxConverter.class)
@Singleton
public class MessageBoxConverter
{
    private static final Set<String> MESSAGE_MACROS = Set.of("info", "warning", "error", "success");

    /**
     * The translation key prefix of the text alternative of the message box icons, which the message macros use as
     * the label of the message type (see XWikiMacroIconPrettyNameProvider, which is internal to the message macros).
     */
    private static final String LABEL_KEY_PREFIX = "rendering.macro.message.icon.alternative.";

    @Inject
    private ContextualLocalizationManager localization;

    @Inject
    private MarkdownFragments markdownFragments;

    /**
     * @param content the rendered content of a page, modified in place
     */
    public void convert(Block content)
    {
        List<MacroMarkerBlock> messages = content.getBlocks(
            block -> block instanceof MacroMarkerBlock marker && MESSAGE_MACROS.contains(marker.getId()),
            Block.Axes.DESCENDANT);
        // Nested boxes first, so that they are quotes within the quote of the outer box.
        Collections.reverse(messages);
        for (MacroMarkerBlock message : messages) {
            // The message macros mark their content and title for inline editing, which is how they are found in the
            // macro output, among the icon and the styling blocks. Output that doesn't have them is left as it is.
            MetaDataBlock messageContent = message.getFirstBlock(
                block -> isNonGeneratedContent(block) && getParameterName(block) == null, Block.Axes.DESCENDANT);
            if (messageContent != null) {
                MetaDataBlock titleBlock = message.getFirstBlock(
                    block -> isNonGeneratedContent(block) && "title".equals(getParameterName(block)),
                    Block.Axes.DESCENDANT);
                List<Block> label = getLabel(message.getId());
                List<Block> title = titleBlock != null ? titleBlock.getChildren() : List.of();
                if (message.isInline()) {
                    message.getParent().replaceChild(join(label, title, messageContent.getChildren()), message);
                } else {
                    message.getParent().replaceChild(toQuote(label, title, messageContent.getChildren()), message);
                }
            }
        }
    }

    /**
     * @return the bold label of the message type, e.g. "Information:", or nothing if the label isn't translated
     */
    private List<Block> getLabel(String messageMacro)
    {
        String label = this.localization.getTranslationPlain(LABEL_KEY_PREFIX + messageMacro);
        return label != null ? List.of(new FormatBlock(List.of(new WordBlock(label + ':')), Format.BOLD)) : List.of();
    }

    /**
     * @return a quote that starts with the label and the title, followed by the content; without title, the label
     *         starts the first paragraph of the content
     */
    private Block toQuote(List<Block> label, List<Block> title, List<Block> content)
    {
        List<Block> blocks = new ArrayList<>(content);
        if (title.isEmpty() && !blocks.isEmpty() && blocks.get(0) instanceof ParagraphBlock firstParagraph) {
            blocks.set(0,
                new ParagraphBlock(join(label, firstParagraph.getChildren()), firstParagraph.getParameters()));
        } else if (!label.isEmpty() || !title.isEmpty()) {
            blocks.add(0, new ParagraphBlock(join(label, title)));
        }

        String quote = this.markdownFragments.render(blocks).lines()
            .map(line -> line.isEmpty() ? ">" : "> " + line).collect(Collectors.joining("\n"));
        return this.markdownFragments.toBlock(quote);
    }

    /**
     * @return the given inline contents, separated by spaces
     */
    @SafeVarargs
    private static List<Block> join(List<Block>... inlineContents)
    {
        List<Block> blocks = new ArrayList<>();
        for (List<Block> inlineContent : inlineContents) {
            if (!inlineContent.isEmpty()) {
                if (!blocks.isEmpty()) {
                    blocks.add(new SpaceBlock());
                }
                blocks.addAll(inlineContent);
            }
        }
        return blocks;
    }

    private static boolean isNonGeneratedContent(Block block)
    {
        return block instanceof MetaDataBlock metaDataBlock
            && metaDataBlock.getMetaData().getMetaData(MetaData.NON_GENERATED_CONTENT) != null;
    }

    private static String getParameterName(Block block)
    {
        return (String) ((MetaDataBlock) block).getMetaData().getMetaData(MetaData.PARAMETER_NAME);
    }
}
