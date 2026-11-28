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

import java.util.Map;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.MacroBlock;
import org.xwiki.rendering.block.MacroMarkerBlock;
import org.xwiki.rendering.block.VerbatimBlock;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;

/**
 * Turns code into calls of the {@code code} macro, which the Markdown renderer writes as code spans and code blocks.
 * <ul>
 * <li>The output of the {@code code} macro is highlighted code, which has no Markdown representation, so it is
 * replaced by the macro call.</li>
 * <li>Verbatim text is preformatted text, which is what Markdown code is; the Markdown renderer drops verbatim text
 * otherwise.</li>
 * </ul>
 *
 * @version $Id$
 * @since 1.0.0
 */
@Component(roles = CodeBlockConverter.class)
@Singleton
public class CodeBlockConverter
{
    private static final String CODE_MACRO = "code";

    @Inject
    @Named("plain/1.0")
    private BlockRenderer plainTextRenderer;

    /**
     * @param content the rendered content of a page, modified in place
     */
    public void convert(Block content)
    {
        // Code nested in replaced code macro output ends up detached, where replacing it changes nothing.
        for (MacroMarkerBlock codeMacroOutput : content.<MacroMarkerBlock>getBlocks(
            block -> block instanceof MacroMarkerBlock marker && CODE_MACRO.equals(marker.getId()),
            Block.Axes.DESCENDANT)) {
            codeMacroOutput.getParent().replaceChild(new MacroBlock(CODE_MACRO, codeMacroOutput.getParameters(),
                getCode(codeMacroOutput), codeMacroOutput.isInline()), codeMacroOutput);
        }

        for (VerbatimBlock verbatim : content.<VerbatimBlock>getBlocks(new ClassBlockMatcher(VerbatimBlock.class),
            Block.Axes.DESCENDANT)) {
            verbatim.getParent().replaceChild(
                new MacroBlock(CODE_MACRO, Map.of(), verbatim.getProtectedString(), verbatim.isInline()), verbatim);
        }
    }

    private String getCode(MacroMarkerBlock codeMacroOutput)
    {
        String code = codeMacroOutput.getContent();
        if (code == null) {
            // The code macro has no content when it displays the code from its source parameter.
            WikiPrinter printer = new DefaultWikiPrinter();
            this.plainTextRenderer.render(codeMacroOutput.getChildren(), printer);
            code = printer.toString();
        }
        return code;
    }
}
