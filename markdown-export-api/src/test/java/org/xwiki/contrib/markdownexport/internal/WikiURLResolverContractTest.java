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
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.bridge.SkinAccessBridge;
import org.xwiki.component.manager.ComponentManager;
import org.xwiki.context.Execution;
import org.xwiki.context.ExecutionContext;
import org.xwiki.contrib.markdownexport.internal.WikiURLResolver.PageURL;
import org.xwiki.model.EntityType;
import org.xwiki.model.ModelConfiguration;
import org.xwiki.model.internal.reference.DefaultEntityReferenceProvider;
import org.xwiki.model.internal.reference.DefaultReferenceEntityReferenceResolver;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.internal.entity.EntityResourceActionLister;
import org.xwiki.test.annotation.BeforeComponent;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;
import org.xwiki.url.URLConfiguration;
import org.xwiki.url.internal.DefaultResourceReferenceResolver;
import org.xwiki.url.internal.DefaultResourceTypeResolver;
import org.xwiki.url.internal.DefaultStringResourceTypeResolver;
import org.xwiki.url.internal.GenericResourceReferenceResolver;
import org.xwiki.url.internal.GenericStringResourceTypeResolver;
import org.xwiki.url.internal.standard.DomainWikiReferenceExtractor;
import org.xwiki.url.internal.standard.PathWikiReferenceExtractor;
import org.xwiki.url.internal.standard.StandardExtendedURLResourceReferenceResolver;
import org.xwiki.url.internal.standard.StandardExtendedURLResourceTypeResolver;
import org.xwiki.url.internal.standard.StandardStringResourceTypeResolver;
import org.xwiki.url.internal.standard.StandardURLConfiguration;
import org.xwiki.url.internal.standard.resources.ResourcesResourceReferenceResolver;
import org.xwiki.url.internal.standard.skins.SkinsResourceReferenceResolver;
import org.xwiki.wiki.descriptor.WikiDescriptorManager;

import com.xpn.xwiki.XWiki;
import com.xpn.xwiki.XWikiContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks {@link WikiURLResolver} against the URL resolution of XWiki, configured with the standard URL scheme as in
 * XWiki's own integration test of the scheme.
 *
 * @version $Id$
 */
@ComponentTest
@ComponentList({
    WikiURLResolver.class,
    DefaultResourceTypeResolver.class,
    DefaultResourceReferenceResolver.class,
    GenericResourceReferenceResolver.class,
    StandardExtendedURLResourceTypeResolver.class,
    StandardExtendedURLResourceReferenceResolver.class,
    DefaultStringResourceTypeResolver.class,
    GenericStringResourceTypeResolver.class,
    StandardStringResourceTypeResolver.class,
    DomainWikiReferenceExtractor.class,
    PathWikiReferenceExtractor.class,
    DefaultEntityReferenceProvider.class,
    DefaultReferenceEntityReferenceResolver.class,
    ResourcesResourceReferenceResolver.class,
    SkinsResourceReferenceResolver.class
})
class WikiURLResolverContractTest
{
    private static final DocumentReference PAGE = new DocumentReference("xwiki", "Space", "Page");

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private SkinAccessBridge skinAccessBridge;

    @MockComponent
    private Provider<XWikiContext> xcontextProvider;

    @BeforeComponent
    void configure() throws Exception
    {
        URLConfiguration urlConfiguration = this.componentManager.registerMockComponent(URLConfiguration.class);
        when(urlConfiguration.getURLFormatId()).thenReturn("standard");
        StandardURLConfiguration standardURLConfiguration =
            this.componentManager.registerMockComponent(StandardURLConfiguration.class);
        when(standardURLConfiguration.getEntityPathPrefix()).thenReturn("bin");
        when(standardURLConfiguration.getWikiPathPrefix()).thenReturn("wiki");
        ModelConfiguration modelConfiguration = this.componentManager.registerMockComponent(ModelConfiguration.class);
        when(modelConfiguration.getDefaultReferenceValue(EntityType.WIKI)).thenReturn("xwiki");
        WikiDescriptorManager wikiDescriptorManager =
            this.componentManager.registerMockComponent(WikiDescriptorManager.class);
        when(wikiDescriptorManager.getMainWikiId()).thenReturn("xwiki");
        EntityResourceActionLister actionLister =
            this.componentManager.registerMockComponent(EntityResourceActionLister.class);
        when(actionLister.listActions()).thenReturn(List.of("view", "download"));
        Execution execution = this.componentManager.registerMockComponent(Execution.class);
        when(execution.getContext()).thenReturn(new ExecutionContext());
        this.componentManager.registerComponent(ComponentManager.class, "context", this.componentManager);
    }

    @BeforeEach
    void beforeEach()
    {
        when(this.documentAccessBridge.getDocumentURL(PAGE, "view", null, null, true))
            .thenReturn("http://localhost:8080/xwiki/bin/view/Space/Page");
        XWikiContext xcontext = mock(XWikiContext.class);
        XWiki xwiki = mock(XWiki.class);
        when(this.xcontextProvider.get()).thenReturn(xcontext);
        when(xcontext.getWiki()).thenReturn(xwiki);
        when(xwiki.getWebAppPath(xcontext)).thenReturn("xwiki/");
    }

    @Test
    void resolvePageView() throws Exception
    {
        assertEquals(new PageURL(new DocumentReference("xwiki", "Target", "Page"), "HDétails"), getResolver()
            .getPageURL("http://localhost:8080/xwiki/bin/view/Target/Page?viewer=history#HD%C3%A9tails", PAGE));
    }

    @Test
    void ignoreDownloads() throws Exception
    {
        assertNull(getResolver().getPageURL("http://localhost:8080/xwiki/bin/download/Target/Page/file.png", PAGE));
    }

    @Test
    void ignoreURLsOfOtherResources() throws Exception
    {
        assertNull(getResolver().getPageURL("http://localhost:8080/xwiki/resources/icons/xwiki/noavatar.png", PAGE));
    }

    @Test
    void ignoreURLsWithoutResourceType() throws Exception
    {
        assertNull(getResolver().getPageURL("http://localhost:8080/xwiki/", PAGE));
    }

    @Test
    void resolveURLsOfUnknownResourceTypesToPages() throws Exception
    {
        // As when XWiki serves the URL.
        assertEquals(new PageURL(new DocumentReference("xwiki", "unknown", "x"), null),
            getResolver().getPageURL("http://localhost:8080/xwiki/unknown/x", PAGE));
    }

    private WikiURLResolver getResolver() throws Exception
    {
        return this.componentManager.getInstance(WikiURLResolver.class);
    }
}
