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
package org.xwiki.contrib.markdownexport.internal.script;

import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.component.util.DefaultParameterizedType;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobRequest;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobStatus;
import org.xwiki.logging.LogLevel;
import org.xwiki.logging.LoggerManager;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.observation.ObservationManager;
import org.xwiki.script.safe.ScriptSafeProvider;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SafeMarkdownExportJobStatusProvider} and the safe job status it provides.
 *
 * @version $Id$
 */
@ComponentTest
@SuppressWarnings("deprecation")
class SafeMarkdownExportJobStatusProviderTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference CAROL = new DocumentReference("wiki", "XWiki", "Carol");

    private static final DocumentReference DAVE = new DocumentReference("wiki", "XWiki", "Dave");

    /**
     * The author of the script that started the export.
     */
    private static final DocumentReference ERIN = new DocumentReference("wiki", "XWiki", "Erin");

    private static final DocumentReference MALLORY = new DocumentReference("wiki", "XWiki", "Mallory");

    @InjectMockComponents
    private SafeMarkdownExportJobStatusProvider provider;

    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    private MarkdownExportJobRequest request = new MarkdownExportJobRequest();

    private MarkdownExportJobStatus status;

    @BeforeEach
    void beforeEach()
    {
        this.request.setId("markdownexport", "42");
        this.request.setUserReference(CAROL);
        this.request.setAuthorReference(ERIN);
        this.request.setDocuments(List.of(ALICE));
        this.request.setFileName("Alice.md");
        this.request.setContext(new HashMap<>());
        this.status = new MarkdownExportJobStatus("markdownexport", this.request, mock(ObservationManager.class),
            mock(LoggerManager.class));
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(ERIN);
    }

    @Test
    void registeredForMarkdownExportStatuses() throws Exception
    {
        // The script service and XWiki's default script-safe provider look it up by this role.
        assertSame(this.provider, this.componentManager.getInstance(
            new DefaultParameterizedType(null, ScriptSafeProvider.class, MarkdownExportJobStatus.class)));
    }

    @Test
    void exposeTheExportToTheUserWhoStartedIt()
    {
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(CAROL);
        this.status.getLoggerTail().error("Failed to render [{}]", "page");
        Exception error = new Exception("failure");
        this.status.setError(error);

        SafeMarkdownExportJobStatus safeStatus = safe();

        assertEquals("Alice.md", safeStatus.getFileName());
        assertEquals(1, safeStatus.getLogTail().size());
        assertEquals(1, safeStatus.getLog().size());
        assertEquals(1, safeStatus.getLog(LogLevel.ERROR).size());
        assertSame(error, safeStatus.getError());
    }

    @Test
    void hideTheExportFromOtherUsers()
    {
        // The pages are rendered as the user who started the export, so its log, error and file name can reveal
        // what other users aren't allowed to see.
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(DAVE);
        this.status.getLoggerTail().error("Failed to render [{}]", "page");
        this.status.setError(new Exception("failure"));

        SafeMarkdownExportJobStatus safeStatus = safe();

        assertNull(safeStatus.getFileName());
        assertEquals(0, safeStatus.getLogTail().size());
        assertTrue(safeStatus.getLog().isEmpty());
        assertTrue(safeStatus.getLog(LogLevel.ERROR).isEmpty());
        assertNull(safeStatus.getError());
    }

    @Test
    void hideTheExportFromScriptsOfOtherAuthors()
    {
        // A script of another author, viewed by the user who started the export, must not get its details.
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(CAROL);
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(MALLORY);
        this.status.setError(new Exception("failure"));

        SafeMarkdownExportJobStatus safeStatus = safe();

        assertNull(safeStatus.getFileName());
        assertNull(safeStatus.getError());
    }

    @Test
    void preventScriptsOfOtherAuthorsFromCancelingTheExport()
    {
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(CAROL);
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(MALLORY);

        safe().cancel();

        assertFalse(this.status.isCanceled());
    }

    @Test
    void letTheUserWhoStartedTheExportCancelIt()
    {
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(CAROL);

        safe().cancel();

        assertTrue(this.status.isCanceled());
    }

    @Test
    void preventOtherUsersFromCancelingTheExport()
    {
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(DAVE);

        safe().cancel();

        assertFalse(this.status.isCanceled());
    }

    @Test
    void hideTheRequest()
    {
        // The request holds the context the export runs with, including the user, which scripts must not change.
        SafeMarkdownExportJobStatus safeStatus = safe();

        assertNotNull(safeStatus.getRequest());
        assertEquals(List.of("markdownexport", "42"), safeStatus.getRequest().getId());
        assertNull(safeStatus.getRequest().getContext());
        assertNull(safeStatus.getRequest().getProperty("documents"));
    }

    private SafeMarkdownExportJobStatus safe()
    {
        return this.provider.get(this.status);
    }
}
