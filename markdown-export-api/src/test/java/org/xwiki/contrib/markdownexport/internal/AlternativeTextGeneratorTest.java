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

import jakarta.inject.Named;

import org.junit.jupiter.api.Test;
import org.xwiki.component.manager.ComponentManager;
import org.xwiki.rendering.listener.reference.AttachmentResourceReference;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;
import org.xwiki.rendering.renderer.reference.link.URILabelGenerator;
import org.xwiki.test.annotation.BeforeComponent;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link AlternativeTextGenerator}.
 *
 * @version $Id$
 */
@ComponentTest
@ComponentList(AlternativeTextGenerator.class)
class AlternativeTextGeneratorTest
{
    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    @Named("attach")
    private URILabelGenerator attachmentLabelGenerator;

    @BeforeComponent
    void registerContextComponentManager() throws Exception
    {
        this.componentManager.registerComponent(ComponentManager.class, "context", this.componentManager);
    }

    @Test
    void generateLabelOfReferenceType() throws Exception
    {
        ResourceReference reference = new AttachmentResourceReference("Space.Page@logo.png");
        when(this.attachmentLabelGenerator.generateLabel(reference)).thenReturn("logo.png");

        assertEquals("logo.png", getGenerator().generate(reference));
    }

    @Test
    void useReferenceWithoutLabelGenerator() throws Exception
    {
        assertEquals("accept", getGenerator().generate(new ResourceReference("accept", ResourceType.ICON)));
    }

    private AlternativeTextGenerator getGenerator() throws Exception
    {
        return this.componentManager.getInstance(AlternativeTextGenerator.class);
    }
}
