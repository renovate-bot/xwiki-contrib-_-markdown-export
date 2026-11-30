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

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.component.manager.ComponentLookupException;
import org.xwiki.component.manager.ComponentManager;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.renderer.reference.link.URILabelGenerator;

/**
 * Generates the alternative text that XWiki's HTML gives an image without one, e.g. the name of an attachment.
 *
 * @version $Id$
 * @since 1.0.0
 */
@Component(roles = AlternativeTextGenerator.class)
@Singleton
public class AlternativeTextGenerator
{
    @Inject
    @Named("context")
    private Provider<ComponentManager> componentManagerProvider;

    /**
     * @param reference the reference of an image
     * @return the label of the reference, from the label generator of its type, or the reference itself
     */
    public String generate(ResourceReference reference)
    {
        try {
            return this.componentManagerProvider.get()
                .<URILabelGenerator>getInstance(URILabelGenerator.class, reference.getType().getScheme())
                .generateLabel(reference);
        } catch (ComponentLookupException e) {
            // Most types have no label generator.
            return reference.getReference();
        }
    }
}
