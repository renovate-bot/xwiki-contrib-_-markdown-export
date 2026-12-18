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

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.listener.MetaData;
import org.xwiki.rendering.renderer.PrintRenderer;
import org.xwiki.rendering.renderer.PrintRendererFactory;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.rendering.syntax.SyntaxType;

/**
 * Helps to put Markdown constructs that the Markdown renderer doesn't produce itself into the content, such as
 * reference links, or block quotes that contain other blocks. The Markdown of such a construct is built as text, with
 * {@link #render(List)} for the content it contains, e.g. the label of a link, and inserted as a raw Markdown block
 * ({@link #toBlock(String)}), which the renderer writes unchanged.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component(roles = MarkdownFragments.class)
@Singleton
public class MarkdownFragments
{
    private static final Syntax MARKDOWN = new Syntax(SyntaxType.MARKDOWN, "1.2");

    @Inject
    @Named("markdown/1.2")
    private PrintRendererFactory markdownRendererFactory;

    /**
     * Renders the given blocks as Markdown text, as a separate document: the document events make the renderer write
     * all of its output, including what it holds back until it knows what follows, e.g. the definitions of
     * abbreviations, which it writes at the end of the document.
     *
     * @param blocks the blocks to render, which are neither modified nor moved
     * @return the blocks as Markdown
     */
    public String render(List<Block> blocks)
    {
        DefaultWikiPrinter printer = new DefaultWikiPrinter();
        PrintRenderer renderer = this.markdownRendererFactory.createRenderer(printer);
        renderer.beginDocument(MetaData.EMPTY);
        for (Block block : blocks) {
            block.traverse(renderer);
        }
        renderer.endDocument(MetaData.EMPTY);
        return printer.toString();
    }

    /**
     * @param markdown Markdown text
     * @return a block that the Markdown renderer writes as it is
     */
    public RawBlock toBlock(String markdown)
    {
        return new RawBlock(markdown, MARKDOWN);
    }
}
