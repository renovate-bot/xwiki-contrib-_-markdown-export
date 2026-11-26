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
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.localization.ContextualLocalizationManager;
import org.xwiki.localization.internal.DefaultContextualLocalizationManager;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.BulletedListBlock;
import org.xwiki.rendering.block.CompositeBlock;
import org.xwiki.rendering.block.FormatBlock;
import org.xwiki.rendering.block.GroupBlock;
import org.xwiki.rendering.block.ListItemBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.MetaDataBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.listener.Format;
import org.xwiki.rendering.listener.MetaData;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MessageBoxConverter}.
 *
 * @version $Id$
 */
@ComponentTest
// Exclude the implementation of the mocked component.
@AllComponents(excludes = DefaultContextualLocalizationManager.class)
class MessageBoxConverterTest
{
    private static final String BLOCK_LIST_TYPE = "java.util.List<org.xwiki.rendering.block.Block>";

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    private ContextualLocalizationManager localization;

    @BeforeEach
    void beforeEach()
    {
        when(this.localization.getTranslationPlain("rendering.macro.message.icon.alternative.info"))
            .thenReturn("Information");
    }

    @Test
    void convertBoxWithTitle() throws Exception
    {
        XDOM xdom = new XDOM(List.of(paragraph("Before"),
            standaloneMessage("info", List.of(new WordBlock("Recommendation")), List.of(paragraph("Box text."),
                list("item"))),
            paragraph("After")));

        convert(xdom);

        assertEquals("Before\n\n> **Information:** Recommendation\n>\n> Box text.\n>\n> * item\n\nAfter",
            toMarkdown(xdom));
    }

    @Test
    void convertBoxWithoutTitle() throws Exception
    {
        XDOM xdom = new XDOM(List.of(standaloneMessage("info", null, List.of(paragraph("Box text.")))));

        convert(xdom);

        assertEquals("> **Information:** Box text.", toMarkdown(xdom));
    }

    @Test
    void convertBoxWithoutLabel() throws Exception
    {
        // The label of the warning box isn't translated.
        XDOM xdom = new XDOM(List.of(standaloneMessage("warning", null, List.of(paragraph("Box text.")))));

        convert(xdom);

        assertEquals("> Box text.", toMarkdown(xdom));
    }

    @Test
    void convertBoxStartingWithList() throws Exception
    {
        XDOM xdom = new XDOM(List.of(standaloneMessage("info", null, List.of(list("item")))));

        convert(xdom);

        assertEquals("> **Information:**\n>\n> * item", toMarkdown(xdom));
    }

    @Test
    void convertBoxWithoutLabelStartingWithList() throws Exception
    {
        XDOM xdom = new XDOM(List.of(standaloneMessage("warning", null, List.of(list("item")))));

        convert(xdom);

        assertEquals("> * item", toMarkdown(xdom));
    }

    @Test
    void keepUnexpectedMessageOutput() throws Exception
    {
        // Output without the inline editing metadata of the message macros.
        XDOM xdom = new XDOM(List.of(new MacroMarkerBlock("info", Map.of(), "text", List.of(new GroupBlock(
            List.of(new MetaDataBlock(List.of(paragraph("Box text.")), MetaData.BASE, "wiki:Space.Page")))), false)));
        String expectedMarkdown = toMarkdown(xdom);

        convert(xdom);

        assertEquals(expectedMarkdown, toMarkdown(xdom));
    }

    @Test
    void convertInlineBox() throws Exception
    {
        // Inline message macros put their content directly into the box, after the icon.
        FormatBlock box = new FormatBlock(List.of(icon(), new MetaDataBlock(List.of(new WordBlock("text")),
            contentMetaData())),
            Format.NONE, Map.of("class", "box infomessage"));
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(new WordBlock("Before"), new SpaceBlock(),
            new MacroMarkerBlock("info", Map.of(), "text", List.of(box), true)))));

        convert(xdom);

        assertEquals("Before **Information:** text", toMarkdown(xdom));
    }

    @Test
    void keepOtherMacroOutput() throws Exception
    {
        XDOM xdom = new XDOM(List.of(new MacroMarkerBlock("box", Map.of(), "text",
            List.of(new GroupBlock(List.of(paragraph("Box text.")))), false)));
        String expectedMarkdown = toMarkdown(xdom);

        convert(xdom);

        assertEquals(expectedMarkdown, toMarkdown(xdom));
    }

    /**
     * @return the output of a standalone message macro, structured like the message macros of XWiki Rendering do
     */
    private static MacroMarkerBlock standaloneMessage(String id, List<Block> title, List<Block> content)
    {
        List<Block> textContent = new ArrayList<>();
        if (title != null) {
            textContent.add(new GroupBlock(List.of(new MetaDataBlock(title, new MetaData(Map.<String, Object>of(
                MetaData.NON_GENERATED_CONTENT, BLOCK_LIST_TYPE,
                MetaData.PARAMETER_NAME, "title")))), Map.of("class", "box-title")));
        }
        textContent.add(new MetaDataBlock(content,
            contentMetaData()));
        GroupBlock box = new GroupBlock(List.of(icon(), new GroupBlock(textContent)),
            Map.of("class", "box " + id + "message"));
        return new MacroMarkerBlock(id, Map.of(), "content", List.of(box), false);
    }

    private static Block icon()
    {
        return new CompositeBlock(List.of(
            new FormatBlock(List.of(new RawBlock("<span class=\"fa fa-info-circle\" aria-hidden=\"true\"></span>",
                Syntax.HTML_5_0)), Format.NONE, Map.of("class", "icon-block")),
            new FormatBlock(List.of(new WordBlock("Information")), Format.NONE, Map.of("class", "sr-only"))));
    }

    /**
     * @return the inline editing metadata that the message macros put around their content
     */
    private static MetaData contentMetaData()
    {
        return new MetaData(Map.<String, Object>of(MetaData.NON_GENERATED_CONTENT, BLOCK_LIST_TYPE));
    }

    private static Block list(String item)
    {
        return new BulletedListBlock(List.of(new ListItemBlock(List.of(new WordBlock(item)))));
    }

    private static ParagraphBlock paragraph(String text)
    {
        List<Block> words = new ArrayList<>();
        for (String word : text.split(" ")) {
            if (!words.isEmpty()) {
                words.add(new SpaceBlock());
            }
            words.add(new WordBlock(word));
        }
        return new ParagraphBlock(words);
    }

    private void convert(XDOM xdom) throws Exception
    {
        this.componentManager.<MessageBoxConverter>getInstance(MessageBoxConverter.class).convert(xdom);
    }

    private String toMarkdown(XDOM xdom) throws Exception
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        this.componentManager.<BlockRenderer>getInstance(BlockRenderer.class, "markdown/1.2").render(xdom, printer);
        return printer.toString();
    }
}
