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

import org.junit.jupiter.api.Test;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.rendering.transformation.Transformation;
import org.xwiki.rendering.transformation.TransformationContext;
import org.xwiki.rendering.transformation.icon.IconTransformationConfiguration;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link IconConverter}, with the icons that XWiki's icon transformation produces with its default
 * configuration.
 *
 * @version $Id$
 */
@ComponentTest
@AllComponents
class IconConverterTest
{
    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @Test
    void writeIconsAsTheirSymbols() throws Exception
    {
        // All the symbols of the default configuration.
        String symbols = ":) :( :P :D ;) (y) (n) (i) (/) (x) (!) (+) (-) (?) (on) (off) (*)";
        XDOM xdom = transform(symbols);

        convert(xdom);

        assertEquals(symbols, toMarkdown(xdom));
    }

    @Test
    void writeFirstOfSeveralSymbols() throws Exception
    {
        // "(+/)" comes before "(/)".
        getConfiguration().addMapping("(+/)", "accept");
        XDOM xdom = withIcon("accept");

        convert(xdom);

        assertEquals("(+/)", toMarkdown(xdom));
    }

    @Test
    void keepIconsOfDisabledSymbols() throws Exception
    {
        // An empty icon name disables a symbol in the configuration.
        getConfiguration().addMapping("(y)", "");
        XDOM xdom = withIcon("thumb_up");

        convert(xdom);

        ImageBlock image = xdom.getFirstBlock(new ClassBlockMatcher(ImageBlock.class), Block.Axes.DESCENDANT);
        assertEquals(new ResourceReference("thumb_up", ResourceType.ICON), image.getReference());
    }

    @Test
    void keepIconsWithoutSymbol() throws Exception
    {
        // An icon that no symbol of the icon transformation stands for.
        ResourceReference folder = new ResourceReference("folder", ResourceType.ICON);
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(new ImageBlock(folder, false)))));

        convert(xdom);

        ImageBlock image = xdom.getFirstBlock(new ClassBlockMatcher(ImageBlock.class), Block.Axes.DESCENDANT);
        assertEquals(folder, image.getReference());
    }

    @Test
    void keepOtherImages() throws Exception
    {
        // An image whose reference is the name of an icon.
        ResourceReference attachment = new ResourceReference("accept", ResourceType.ATTACHMENT);
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(new ImageBlock(attachment, false)))));

        convert(xdom);

        ImageBlock image = xdom.getFirstBlock(new ClassBlockMatcher(ImageBlock.class), Block.Axes.DESCENDANT);
        assertEquals(attachment, image.getReference());
    }

    private static XDOM withIcon(String name)
    {
        return new XDOM(List.of(new ParagraphBlock(
            List.of(new ImageBlock(new ResourceReference(name, ResourceType.ICON), true)))));
    }

    private IconTransformationConfiguration getConfiguration() throws Exception
    {
        return this.componentManager.getInstance(IconTransformationConfiguration.class);
    }

    private XDOM transform(String content) throws Exception
    {
        XDOM xdom = this.componentManager.<Parser>getInstance(Parser.class, Syntax.XWIKI_2_1.toIdString())
            .parse(new StringReader(content));
        this.componentManager.<Transformation>getInstance(Transformation.class, "icon").transform(xdom,
            new TransformationContext(xdom, Syntax.XWIKI_2_1));
        return xdom;
    }

    private void convert(XDOM xdom) throws Exception
    {
        this.componentManager.<IconConverter>getInstance(IconConverter.class).convert(xdom);
    }

    private String toMarkdown(XDOM xdom) throws Exception
    {
        DefaultWikiPrinter printer = new DefaultWikiPrinter();
        this.componentManager.<BlockRenderer>getInstance(BlockRenderer.class, "markdown/1.2").render(xdom, printer);
        return printer.toString();
    }
}
