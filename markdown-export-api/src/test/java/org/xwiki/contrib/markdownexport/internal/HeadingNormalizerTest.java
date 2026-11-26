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
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.xwiki.rendering.block.XDOM;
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
 * Unit tests for {@link HeadingNormalizer}.
 *
 * @version $Id$
 */
@ComponentTest
@AllComponents
class HeadingNormalizerTest
{
    @InjectComponentManager
    private MockitoComponentManager componentManager;

    static Stream<Arguments> normalize()
    {
        return Stream.of(
            // The topmost heading moves down to level 2, the others keep their distance to it.
            Arguments.of("= A =\n\nText\n\n== B ==\n\n==== C ====", "## A\n\nText\n\n### B\n\n##### C"),
            // The topmost heading moves up to level 2.
            Arguments.of("=== A ===\n\n==== B ====", "## A\n\n### B"),
            // Headings that would go beyond level 6 stay at level 6.
            Arguments.of("= A =\n\n====== F ======", "## A\n\n###### F"),
            // Content without headings is left as it is.
            Arguments.of("Text only", "Text only"));
    }

    @ParameterizedTest
    @MethodSource
    void normalize(String content, String expectedMarkdown) throws Exception
    {
        XDOM xdom = parse(content);

        this.componentManager.<HeadingNormalizer>getInstance(HeadingNormalizer.class).normalize(xdom);

        assertEquals(expectedMarkdown, toMarkdown(xdom));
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
