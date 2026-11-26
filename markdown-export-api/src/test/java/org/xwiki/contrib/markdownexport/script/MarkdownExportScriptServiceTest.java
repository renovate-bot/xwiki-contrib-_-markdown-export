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
package org.xwiki.contrib.markdownexport.script;

import java.io.StringWriter;
import java.io.Writer;
import java.util.List;
import java.util.Set;

import jakarta.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.context.Execution;
import org.xwiki.context.ExecutionContext;
import org.xwiki.contrib.markdownexport.internal.MarkdownExporter;
import org.xwiki.export.pdf.internal.job.NavigationTreeDocumentReferenceComparator;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.security.authorization.ContextualAuthorizationManager;
import org.xwiki.security.authorization.Right;
import org.xwiki.test.LogLevel;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;

import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.internal.export.DocumentSelectionResolver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MarkdownExportScriptService}.
 *
 * @version $Id$
 */
@ComponentTest
class MarkdownExportScriptServiceTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference BOB = new DocumentReference("wiki", "Space", "Bob");

    private static final DocumentReference CAROL = new DocumentReference("wiki", "Space", "Carol");

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @InjectMockComponents
    private MarkdownExportScriptService scriptService;

    @MockComponent
    private ContextualAuthorizationManager authorization;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private DocumentSelectionResolver documentSelectionResolver;

    @MockComponent
    private Provider<NavigationTreeDocumentReferenceComparator> comparatorProvider;

    @MockComponent
    private MarkdownExporter exporter;

    @MockComponent
    private Execution execution;

    @Mock
    private NavigationTreeDocumentReferenceComparator comparator;

    @BeforeEach
    void beforeEach() throws Exception
    {
        when(this.execution.getContext()).thenReturn(new ExecutionContext());
        when(this.authorization.hasAccess(eq(Right.VIEW), any(DocumentReference.class))).thenReturn(true);
        when(this.documentAccessBridge.exists(any(DocumentReference.class))).thenReturn(true);
        when(this.comparatorProvider.get()).thenReturn(this.comparator);
    }

    @Test
    void getSelectedDocumentsInPageTreeOrder()
    {
        // Ask for the hidden pages to be filtered out.
        when(this.documentSelectionResolver.getSelectedDocuments(true)).thenReturn(Set.of(BOB, CAROL, ALICE));
        List<DocumentReference> pageTreeOrder = List.of(CAROL, ALICE, BOB);
        when(this.comparator.compare(any(), any())).thenAnswer(invocation -> pageTreeOrder
            .indexOf(invocation.<DocumentReference>getArgument(0))
            - pageTreeOrder.indexOf(invocation.<DocumentReference>getArgument(1)));

        assertEquals(pageTreeOrder, this.scriptService.getSelectedDocuments());
    }

    @Test
    void getSelectedDocumentsTheUserCanView()
    {
        when(this.documentSelectionResolver.getSelectedDocuments(true)).thenReturn(Set.of(ALICE, BOB));
        when(this.authorization.hasAccess(Right.VIEW, BOB)).thenReturn(false);

        assertEquals(List.of(ALICE), this.scriptService.getSelectedDocuments());
    }

    @Test
    void getSelectedDocumentsThatExist() throws Exception
    {
        when(this.documentSelectionResolver.getSelectedDocuments(true)).thenReturn(Set.of(ALICE, BOB));
        when(this.documentAccessBridge.exists(BOB)).thenReturn(false);

        assertEquals(List.of(ALICE), this.scriptService.getSelectedDocuments());
    }

    @Test
    void getSelectedDocumentsFailure() throws Exception
    {
        when(this.documentSelectionResolver.getSelectedDocuments(true)).thenReturn(Set.of(ALICE));
        Exception exception = new Exception("Database unavailable");
        when(this.documentAccessBridge.exists(ALICE)).thenThrow(exception);

        assertNull(this.scriptService.getSelectedDocuments());
        assertSame(exception, this.scriptService.getLastError());
        assertEquals("Failed to resolve the pages selected for the Markdown export.", this.logCapture.getMessage(0));
    }

    @Test
    void getSelectedDocumentsWithoutSelection()
    {
        assertEquals(List.of(), this.scriptService.getSelectedDocuments());
    }

    @Test
    void export() throws Exception
    {
        StringWriter writer = new StringWriter();
        doAnswer(invocation -> invocation.<Writer>getArgument(1).append("# Alice")).when(this.exporter)
            .export(List.of(ALICE), writer);

        assertTrue(this.scriptService.export(List.of(ALICE), writer));
        assertEquals("# Alice", writer.toString());
        assertNull(this.scriptService.getLastError());
    }

    @Test
    void exportFailure() throws Exception
    {
        StringWriter writer = new StringWriter();
        XWikiException exception = new XWikiException();
        doThrow(exception).when(this.exporter).export(List.of(ALICE, BOB), writer);

        assertFalse(this.scriptService.export(List.of(ALICE, BOB), writer));
        assertSame(exception, this.scriptService.getLastError());
        assertEquals("Failed to export [2] pages to Markdown.", this.logCapture.getMessage(0));
    }
}
