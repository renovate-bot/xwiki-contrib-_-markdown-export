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
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.xwiki.rendering.block.FormatBlock;
import org.xwiki.rendering.block.GroupBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.NewLineBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.listener.Format;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link CodeBlockConverter}.
 *
 * @version $Id$
 */
@ComponentTest
@AllComponents
class CodeBlockConverterTest
{
    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @Test
    void convertVerbatim() throws Exception
    {
        XDOM xdom = parse("Before\n\n{{{verbatim block}}}\n\nInline {{{x}}} text.");

        convert(xdom);

        assertEquals("Before\n\n    verbatim block\n\nInline `x` text.", toMarkdown(xdom));
    }

    @Test
    void convertCodeMacroOutput() throws Exception
    {
        XDOM xdom = parse("Before");
        // The output of the code macro is highlighted code, which Markdown cannot represent.
        xdom.addChild(new MacroMarkerBlock("code", Map.of("language", "java"), "public class A {}",
            List.of(new GroupBlock(List.of(new WordBlock("highlighted")))), false));
        xdom.addChild(new ParagraphBlock(List.of(new WordBlock("Inline"), new SpaceBlock(),
            new MacroMarkerBlock("code", Map.of(), "x", List.of(new WordBlock("highlighted")), true))));

        convert(xdom);

        assertEquals("Before\n\n```java\npublic class A {}\n```\n\nInline `x`", toMarkdown(xdom));
    }

    @Test
    void convertCodeMacroOutputWithoutContent() throws Exception
    {
        XDOM xdom = parse("Before");
        // The code macro has no content when it displays the code from its source parameter.
        xdom.addChild(new MacroMarkerBlock("code", Map.of("language", "java", "source", "attachment:A.java"), null,
            List.of(new GroupBlock(List.of(new FormatBlock(List.of(new WordBlock("class")), Format.BOLD),
                new SpaceBlock(), new WordBlock("A"), new NewLineBlock(), new WordBlock("{}")))), false));

        convert(xdom);

        assertEquals("Before\n\n```java\nclass A\n{}\n```", toMarkdown(xdom));
    }

    @Test
    void keepTheRenderedOutputOfOtherMacros() throws Exception
    {
        // Other macros are already executed: only their output is in the content, and it's kept.
        XDOM xdom = parse("Before");
        xdom.addChild(new MacroMarkerBlock("info", Map.of(), "content",
            List.of(new ParagraphBlock(List.of(new WordBlock("output")))), false));

        convert(xdom);

        assertEquals("Before\n\noutput", toMarkdown(xdom));
    }

    private void convert(XDOM xdom) throws Exception
    {
        this.componentManager.<CodeBlockConverter>getInstance(CodeBlockConverter.class).convert(xdom);
    }

    private XDOM parse(String content) throws Exception
    {
        return this.componentManager.<Parser>getInstance(Parser.class, "xwiki/2.1").parse(new StringReader(content));
    }

    private String toMarkdown(XDOM xdom) throws Exception
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        this.componentManager.<BlockRenderer>getInstance(BlockRenderer.class, "markdown/1.2").render(xdom, printer);
        return printer.toString();
    }
}
