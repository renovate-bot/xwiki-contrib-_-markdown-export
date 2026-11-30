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

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.ImageBlock;
import org.xwiki.rendering.block.WordBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.transformation.icon.IconTransformationConfiguration;

/**
 * Writes the images of icons that a symbol of XWiki's icon transformation stands for, e.g. those that the
 * transformation puts in place of {@code (/)}, as these symbols, which are easier to read in Markdown than images,
 * and don't depend on the wiki. The symbols are those of the configuration of the transformation. Icons that no
 * symbol stands for are kept.
 *
 * @version $Id$
 * @since 1.0.0
 */
@Component(roles = IconConverter.class)
@Singleton
public class IconConverter
{
    @Inject
    private IconTransformationConfiguration iconConfiguration;

    /**
     * @param xdom the rendered content or title of a page, modified in place
     */
    public void convert(XDOM xdom)
    {
        Map<String, String> symbols = getSymbols();
        for (ImageBlock image : xdom.<ImageBlock>getBlocks(new ClassBlockMatcher(ImageBlock.class),
            Block.Axes.DESCENDANT)) {
            String symbol = ResourceType.ICON.equals(image.getReference().getType())
                ? symbols.get(image.getReference().getReference()) : null;
            if (symbol != null) {
                image.getParent().replaceChild(new WordBlock(symbol), image);
            }
        }
    }

    /**
     * @return the symbol of each icon; if several symbols stand for an icon, the first of them in the natural order of
     *         strings, so that the export doesn't depend on the order of the configuration
     */
    private Map<String, String> getSymbols()
    {
        Properties mappings = this.iconConfiguration.getMappings();
        Map<String, String> symbols = new HashMap<>();
        for (String symbol : new TreeSet<>(mappings.stringPropertyNames())) {
            symbols.putIfAbsent(mappings.getProperty(symbol), symbol);
        }
        return symbols;
    }
}
