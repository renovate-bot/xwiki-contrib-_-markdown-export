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
package org.xwiki.contrib.markdownexport.internal.job;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.xwiki.context.concurrent.ContextStoreManager;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;

import com.xpn.xwiki.XWiki;
import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.doc.XWikiDocument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MarkdownExportRequestFactory}.
 *
 * @version $Id$
 */
@ComponentTest
class MarkdownExportRequestFactoryTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference BOB = new DocumentReference("wiki", "Space", "Bob");

    private static final DocumentReference CAROL = new DocumentReference("wiki", "XWiki", "Carol");

    private static final DocumentReference DAVE = new DocumentReference("wiki", "XWiki", "Dave");

    @InjectMockComponents
    private MarkdownExportRequestFactory requestFactory;

    @MockComponent
    private Provider<XWikiContext> xcontextProvider;

    @MockComponent
    private ContextStoreManager contextStoreManager;

    @Mock
    private XWikiContext xcontext;

    @Mock
    private XWiki xwiki;

    @Mock
    private XWikiDocument aliceDocument;

    @Mock
    private XWikiDocument translatedAliceDocument;

    @BeforeEach
    void beforeEach() throws Exception
    {
        when(this.xcontextProvider.get()).thenReturn(this.xcontext);
        when(this.xcontext.getWiki()).thenReturn(this.xwiki);
        when(this.xcontext.getUserReference()).thenReturn(CAROL);
        when(this.xcontext.getAuthorReference()).thenReturn(DAVE);
        when(this.xwiki.getDocument(ALICE, this.xcontext)).thenReturn(this.aliceDocument);
        when(this.aliceDocument.getTranslatedDocument(this.xcontext)).thenReturn(this.translatedAliceDocument);
        when(this.translatedAliceDocument.getRenderedTitle(Syntax.PLAIN_1_0, this.xcontext)).thenReturn("Alice Title");
        when(this.contextStoreManager.getSupportedEntries()).thenReturn(Set.of("user", "action"));
        when(this.contextStoreManager.save(Set.of("user", "action")))
            .thenReturn(new HashMap<>(Map.<String, Serializable>of("user", "wiki:XWiki.Carol", "action", "get")));
    }

    @Test
    void createRequest() throws Exception
    {
        MarkdownExportJobRequest request = this.requestFactory.createRequest(List.of(ALICE, BOB));

        assertEquals(List.of(ALICE, BOB), request.getDocuments());
        // The file is named after the first page.
        assertEquals("Alice Title.md", request.getFileName());
        assertEquals(CAROL, request.getUserReference());
        // Only the pages that both the user and the author of the calling script can view are exported.
        assertTrue(request.isCheckRights());
        assertTrue(request.isCheckAuthorRights());
        assertEquals(DAVE, request.getAuthorReference());
        // The Markdown file doesn't survive a restart, so neither does the status that refers to it.
        assertFalse(request.isStatusSerialized());
        // The pages are rendered as the current user, with the export action, like in the other export formats.
        assertEquals(Map.of("user", "wiki:XWiki.Carol", "action", "export"), request.getContext());
    }

    @Test
    void createRequestsWithDistinctIds() throws Exception
    {
        List<String> id = this.requestFactory.createRequest(List.of(ALICE)).getId();

        assertEquals("markdownexport", id.get(0));
        assertNotEquals(id, this.requestFactory.createRequest(List.of(ALICE)).getId());
    }
}
