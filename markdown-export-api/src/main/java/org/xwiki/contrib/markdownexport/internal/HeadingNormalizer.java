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

import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.HeaderBlock;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.HeaderLevel;

/**
 * Shifts the heading levels of the content of an exported page so that its topmost heading gets level 2, just below
 * the page title, which is exported as a level 1 heading. The other headings keep their distance to the topmost one,
 * except that no heading goes beyond level 6, the deepest level there is.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component(roles = HeadingNormalizer.class)
@Singleton
public class HeadingNormalizer
{
    private static final int TOP_CONTENT_LEVEL = 2;

    /**
     * @param content the rendered content of a page, modified in place
     */
    public void normalize(Block content)
    {
        List<HeaderBlock> headings = content.getBlocks(new ClassBlockMatcher(HeaderBlock.class), Block.Axes.DESCENDANT);
        int topLevel =
            headings.stream().mapToInt(heading -> heading.getLevel().getAsInt()).min().orElse(TOP_CONTENT_LEVEL);
        int shift = TOP_CONTENT_LEVEL - topLevel;
        for (HeaderBlock heading : headings) {
            int level = Math.min(heading.getLevel().getAsInt() + shift, HeaderLevel.LEVEL6.getAsInt());
            heading.getParent().replaceChild(new HeaderBlock(heading.getChildren(), HeaderLevel.parseInt(level),
                heading.getParameters(), heading.getId()), heading);
        }
    }
}
