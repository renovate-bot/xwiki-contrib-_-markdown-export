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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.xwiki.configuration.ConfigurationSource;
import org.xwiki.configuration.internal.MemoryConfigurationSource;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.ParagraphBlock;
import org.xwiki.rendering.block.RawBlock;
import org.xwiki.rendering.block.SpaceBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.parser.ParseException;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.rendering.syntax.SyntaxType;
import org.xwiki.test.LogLevel;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link HTMLConverter}.
 *
 * @version $Id$
 */
@ComponentTest
@AllComponents
class HTMLConverterTest
{
    private static final DocumentReference PAGE = new DocumentReference("wiki", "Space", "Page");

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @BeforeEach
    void beforeEach() throws Exception
    {
        // The HTML parser reads xwiki.properties, which can't be loaded outside a servlet container.
        this.componentManager.registerComponent(ConfigurationSource.class, "xwikiproperties",
            new MemoryConfigurationSource());
    }

    @Test
    void convertStandaloneHTML() throws Exception
    {
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(new WordBlock("Before"))),
            html("<p>raw <b>html</b></p><script>alert(1)</script><ul><li>one</li></ul>", false)));

        convert(xdom);

        assertEquals("Before\n\nraw **html**\n\n* one", toMarkdown(xdom));
    }

    @Test
    void convertInlineHTML() throws Exception
    {
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(
            List.of(new WordBlock("Before"), new SpaceBlock(), html("<em>inline</em>", true)))));

        convert(xdom);

        assertEquals("Before _inline_", toMarkdown(xdom));
    }

    @Test
    void removeEmptyHTML() throws Exception
    {
        // E.g. an icon.
        XDOM xdom = new XDOM(List.of(new ParagraphBlock(List.of(new WordBlock("Before"), new SpaceBlock(),
            html("<span class=\"fa fa-info-circle\" aria-hidden=\"true\"></span>", true), new WordBlock("after")))));

        convert(xdom);

        assertEquals("Before after", toMarkdown(xdom));
    }

    @Test
    void convertImageSourcesToURLs() throws Exception
    {
        // The source of an image is a URL, e.g. the avatar of a user, never a reference to an attachment of the page.
        XDOM xdom = new XDOM(List.of(html("<a href=\"/xwiki/bin/view/XWiki/Alice\"><img "
            + "src=\"/xwiki/bin/download/XWiki/Alice/avatar.png?width=120\" alt=\"Alice\"/>Alice</a> "
            + "<img src=\"https://www.example.org/logo.png\" alt=\"Logo\"/>", true)));

        convert(xdom);

        assertEquals(List.of("path:/xwiki/bin/download/XWiki/Alice/avatar.png?width=120",
            "url:https://www.example.org/logo.png"),
            xdom.<ImageBlock>getBlocks(new ClassBlockMatcher(ImageBlock.class), Block.Axes.DESCENDANT).stream()
                .map(image -> image.getReference().getType().getScheme() + ':' + image.getReference().getReference())
                .toList());
    }

    @Test
    void convertLinkTargetsWithSchemeToURLs() throws Exception
    {
        // The HTML parser recognizes URLs in links by "scheme://" only.
        XDOM xdom = new XDOM(List.of(html("<a href=\"tel:+49123\">call</a> <a href=\"/xwiki/bin/view/Main/\">home</a>",
            true)));

        convert(xdom);

        assertEquals(List.of("url:tel:+49123", "path:/xwiki/bin/view/Main/"),
            xdom.<LinkBlock>getBlocks(new ClassBlockMatcher(LinkBlock.class), Block.Axes.DESCENDANT).stream()
                .map(link -> link.getReference().getType().getScheme() + ':' + link.getReference().getReference())
                .toList());
    }

    @Test
    void keepOtherRawContent() throws Exception
    {
        XDOM xdom = new XDOM(List.of(new RawBlock("\\begin{x}", new Syntax(SyntaxType.TEX, "1.0"))));

        convert(xdom);

        assertEquals("\\begin{x}", toMarkdown(xdom));
    }

    @Test
    void keepHTMLThatCannotBeParsed() throws Exception
    {
        Parser htmlParser = this.componentManager.registerMockComponent(Parser.class, "html/5.0");
        when(htmlParser.parse(any())).thenThrow(new ParseException("Broken HTML"));
        XDOM xdom = new XDOM(List.of(html("<p>broken", false)));

        convert(xdom);

        assertEquals("<p>broken", toMarkdown(xdom));
        assertEquals("Failed to convert HTML of page [wiki:Space.Page] to Markdown, keeping it as HTML: [<p>broken]. "
            + "Root cause: [ParseException: Broken HTML]", this.logCapture.getMessage(0));
    }

    private static Block html(String html, boolean inline)
    {
        return new MacroMarkerBlock("html", Map.of(), html, List.of(new RawBlock(html, Syntax.HTML_5_0)), inline);
    }

    private void convert(XDOM xdom) throws Exception
    {
        this.componentManager.<HTMLConverter>getInstance(HTMLConverter.class).convert(xdom, PAGE);
    }

    private String toMarkdown(XDOM xdom) throws Exception
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        this.componentManager.<BlockRenderer>getInstance(BlockRenderer.class, "markdown/1.2").render(xdom, printer);
        return printer.toString();
    }
}
