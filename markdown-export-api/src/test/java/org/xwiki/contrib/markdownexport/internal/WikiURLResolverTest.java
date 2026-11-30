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

import jakarta.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.bridge.SkinAccessBridge;
import org.xwiki.contrib.markdownexport.internal.WikiURLResolver.PageURL;
import org.xwiki.model.reference.AttachmentReference;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.AbstractResourceReference;
import org.xwiki.resource.CreateResourceTypeException;
import org.xwiki.resource.ResourceReferenceResolver;
import org.xwiki.resource.ResourceType;
import org.xwiki.resource.ResourceTypeResolver;
import org.xwiki.resource.entity.EntityResourceAction;
import org.xwiki.resource.entity.EntityResourceReference;
import org.xwiki.test.LogLevel;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.url.ExtendedURL;

import com.xpn.xwiki.XWiki;
import com.xpn.xwiki.XWikiContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WikiURLResolver}.
 *
 * @version $Id$
 */
@ComponentTest
class WikiURLResolverTest
{
    private static final DocumentReference PAGE = new DocumentReference("wiki", "Space", "Page");

    private static final DocumentReference TARGET = new DocumentReference("wiki", "Target", "Page");

    @InjectMockComponents
    private WikiURLResolver resolver;

    @MockComponent
    private SkinAccessBridge skinAccessBridge;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private Provider<XWikiContext> xcontextProvider;

    @MockComponent
    private ResourceTypeResolver<ExtendedURL> typeResolver;

    @MockComponent
    private ResourceReferenceResolver<ExtendedURL> referenceResolver;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @Mock
    private XWikiContext xcontext;

    @Mock
    private XWiki xwiki;

    @BeforeEach
    void beforeEach()
    {
        when(this.documentAccessBridge.getDocumentURL(PAGE, "view", null, null, true))
            .thenReturn("https://www.example.org/xwiki/bin/view/Space/Page");
        when(this.xcontextProvider.get()).thenReturn(this.xcontext);
        when(this.xcontext.getWiki()).thenReturn(this.xwiki);
        when(this.xwiki.getWebAppPath(this.xcontext)).thenReturn("xwiki/");
    }

    @Test
    void resolveRelativeURLsLikeABrowser()
    {
        assertEquals("https://www.example.org/xwiki/bin/download/XWiki/Alice/avatar.png?width=120",
            this.resolver.getAbsoluteURL("/xwiki/bin/download/XWiki/Alice/avatar.png?width=120", PAGE));
        assertEquals("https://www.example.org/xwiki/bin/view/Space/Other#HDetails",
            this.resolver.getAbsoluteURL("Other#HDetails", PAGE));
        assertEquals("https://www.xwiki.org/", this.resolver.getAbsoluteURL("https://www.xwiki.org/", PAGE));
    }

    @Test
    void getIconURL()
    {
        when(this.skinAccessBridge.getIconURL("accept")).thenReturn("/xwiki/resources/icons/silk/accept.png?v=1");

        assertEquals("https://www.example.org/xwiki/resources/icons/silk/accept.png?v=1",
            this.resolver.getIconURL("accept", PAGE));
    }

    @Test
    void keepURLsThatCannotBeResolved()
    {
        assertNull(this.resolver.getAbsoluteURL("unknown://x", PAGE));
        assertEquals("Failed to resolve the URL [unknown://x] of page [wiki:Space.Page]. "
            + "Root cause: [MalformedURLException: unknown protocol: unknown]", this.logCapture.getMessage(0));
    }

    @Test
    void resolvePageView() throws Exception
    {
        when(this.typeResolver.resolve(argThat(url -> url != null
            && List.of("bin", "view", "Target", "Page").equals(url.getSegments())), any()))
            .thenReturn(EntityResourceReference.TYPE);
        // The URL resolution of XWiki decodes the anchor.
        when(this.referenceResolver.resolve(any(), eq(EntityResourceReference.TYPE), any()))
            .thenReturn(new EntityResourceReference(TARGET, EntityResourceAction.VIEW, "HDétails"));

        assertEquals(new PageURL(TARGET, "HDétails"),
            this.resolver.getPageURL("https://www.example.org/xwiki/bin/view/Target/Page#HD%C3%A9tails", PAGE));
    }

    @Test
    void resolvePageViewWithEmptyAnchor() throws Exception
    {
        when(this.typeResolver.resolve(any(), any())).thenReturn(EntityResourceReference.TYPE);
        when(this.referenceResolver.resolve(any(), eq(EntityResourceReference.TYPE), any()))
            .thenReturn(new EntityResourceReference(TARGET, EntityResourceAction.VIEW, ""));

        assertEquals(new PageURL(TARGET, null),
            this.resolver.getPageURL("https://www.example.org/xwiki/bin/view/Target/Page#", PAGE));
    }

    @Test
    void ignoreURLsOfOtherServers()
    {
        assertNull(this.resolver.getPageURL("https://www.xwiki.org/xwiki/bin/view/Target/Page", PAGE));
        assertNull(this.resolver.getPageURL("http://www.example.org/xwiki/bin/view/Target/Page", PAGE));
        assertNull(this.resolver.getPageURL("https://www.example.org:8443/xwiki/bin/view/Target/Page", PAGE));
        verifyNoInteractions(this.typeResolver);
    }

    @Test
    void ignoreURLsOutsideTheWebApplication()
    {
        assertNull(this.resolver.getPageURL("https://www.example.org/other/bin/view/Target/Page", PAGE));
        verifyNoInteractions(this.typeResolver);
    }

    @Test
    void ignoreOtherActions() throws Exception
    {
        when(this.typeResolver.resolve(any(), any())).thenReturn(EntityResourceReference.TYPE);
        when(this.referenceResolver.resolve(any(), eq(EntityResourceReference.TYPE), any())).thenReturn(
            new EntityResourceReference(new AttachmentReference("avatar.png", TARGET),
                EntityResourceAction.fromString("download")));

        assertNull(this.resolver.getPageURL("https://www.example.org/xwiki/bin/download/Target/Page/avatar.png",
            PAGE));
    }

    @Test
    void ignoreURLsWithoutResourceType() throws Exception
    {
        when(this.typeResolver.resolve(any(), any())).thenThrow(new CreateResourceTypeException("No resource type"));

        assertNull(this.resolver.getPageURL("https://www.example.org/xwiki/", PAGE));
    }

    @Test
    void ignoreResourcesThatAreNoEntities() throws Exception
    {
        ResourceType skinsType = new ResourceType("skins");
        when(this.typeResolver.resolve(any(), any())).thenReturn(skinsType);
        when(this.referenceResolver.resolve(any(), eq(skinsType), any()))
            .thenReturn(new AbstractResourceReference()
            {
            });

        assertNull(this.resolver.getPageURL("https://www.example.org/xwiki/skins/flamingo/logo.svg", PAGE));
    }
}
