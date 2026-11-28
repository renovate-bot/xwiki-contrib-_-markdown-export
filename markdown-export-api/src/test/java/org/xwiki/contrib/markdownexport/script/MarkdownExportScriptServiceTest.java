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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobRequest;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobStatus;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportRequestFactory;
import org.xwiki.contrib.markdownexport.internal.script.SafeMarkdownExportJobStatus;
import org.xwiki.export.pdf.internal.job.NavigationTreeDocumentReferenceComparator;
import org.xwiki.job.Job;
import org.xwiki.job.JobException;
import org.xwiki.job.JobExecutor;
import org.xwiki.job.JobStatusStore;
import org.xwiki.job.event.status.JobStatus;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.temporary.TemporaryResourceReference;
import org.xwiki.resource.temporary.TemporaryResourceStore;
import org.xwiki.script.safe.ScriptSafeProvider;
import org.xwiki.security.authorization.AuthorizationManager;
import org.xwiki.security.authorization.Right;
import org.xwiki.test.LogLevel;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.XWikiTempDir;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;

import com.xpn.xwiki.internal.export.DocumentSelectionResolver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

    /**
     * The author of the script that calls the script service.
     */
    private static final DocumentReference DAVE = new DocumentReference("wiki", "XWiki", "Dave");

    private static final DocumentReference MALLORY = new DocumentReference("wiki", "XWiki", "Mallory");

    private static final List<String> EXPORT_ID = List.of("markdownexport", "42");

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @InjectMockComponents
    private MarkdownExportScriptService scriptService;

    @MockComponent
    private AuthorizationManager authorization;

    @MockComponent
    private DocumentAccessBridge documentAccessBridge;

    @MockComponent
    private DocumentSelectionResolver documentSelectionResolver;

    @MockComponent
    private Provider<NavigationTreeDocumentReferenceComparator> comparatorProvider;

    @MockComponent
    private MarkdownExportRequestFactory requestFactory;

    @MockComponent
    private JobExecutor jobExecutor;

    @MockComponent
    private JobStatusStore jobStatusStore;

    @MockComponent
    private ScriptSafeProvider<MarkdownExportJobStatus> safeStatusProvider;

    @MockComponent
    private TemporaryResourceStore temporaryResourceStore;

    @XWikiTempDir
    private File temporaryDirectory;

    @MockComponent
    private Execution execution;

    @Mock
    private NavigationTreeDocumentReferenceComparator comparator;

    @BeforeEach
    void beforeEach() throws Exception
    {
        when(this.execution.getContext()).thenReturn(new ExecutionContext());
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(CAROL);
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(DAVE);
        when(this.authorization.hasAccess(eq(Right.VIEW), any(), any(DocumentReference.class))).thenReturn(true);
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
        when(this.authorization.hasAccess(Right.VIEW, CAROL, BOB)).thenReturn(false);

        assertEquals(List.of(ALICE), this.scriptService.getSelectedDocuments());
    }

    @Test
    void getSelectedDocumentsTheAuthorCanView()
    {
        // A script must not get pages its author can't view, through a user who can.
        when(this.documentSelectionResolver.getSelectedDocuments(true)).thenReturn(Set.of(ALICE, BOB));
        when(this.authorization.hasAccess(Right.VIEW, DAVE, BOB)).thenReturn(false);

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
    void startExport() throws Exception
    {
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setId("markdownexport", "42");
        when(this.requestFactory.createRequest(List.of(ALICE, BOB))).thenReturn(request);

        assertEquals(List.of("markdownexport", "42"), this.scriptService.startExport(List.of(ALICE, BOB)));
        verify(this.jobExecutor).execute("markdownexport", request);
        assertNull(this.scriptService.getLastError());
    }

    @Test
    void startExportOfPagesTheUserCanView() throws Exception
    {
        // A page the user can't view would give its title to the file and own the file.
        when(this.authorization.hasAccess(Right.VIEW, CAROL, ALICE)).thenReturn(false);
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setId("markdownexport", "42");
        when(this.requestFactory.createRequest(List.of(BOB))).thenReturn(request);

        assertEquals(List.of("markdownexport", "42"), this.scriptService.startExport(List.of(ALICE, BOB)));
        verify(this.jobExecutor).execute("markdownexport", request);
    }

    @Test
    void startExportOfPagesTheAuthorCanView() throws Exception
    {
        when(this.authorization.hasAccess(Right.VIEW, DAVE, ALICE)).thenReturn(false);
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setId("markdownexport", "42");
        when(this.requestFactory.createRequest(List.of(BOB))).thenReturn(request);

        assertEquals(List.of("markdownexport", "42"), this.scriptService.startExport(List.of(ALICE, BOB)));
        verify(this.jobExecutor).execute("markdownexport", request);
    }

    @Test
    void startExportOfPagesTheUserCannotView() throws Exception
    {
        when(this.authorization.hasAccess(Right.VIEW, CAROL, ALICE)).thenReturn(false);

        assertNull(this.scriptService.startExport(List.of(ALICE)));
        assertEquals("No pages to export.", this.scriptService.getLastError().getMessage());
        verify(this.jobExecutor, never()).execute(any(), any());
    }

    @Test
    void writeMarkdownFile() throws Exception
    {
        TemporaryResourceReference fileReference = mockFinishedExport(CAROL);
        File file = new File(this.temporaryDirectory, "export.md");
        Files.writeString(file.toPath(), "# Alice");
        when(this.temporaryResourceStore.getTemporaryFile(fileReference)).thenReturn(file);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertTrue(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals("# Alice", output.toString(StandardCharsets.UTF_8));
    }

    @Test
    void writeMarkdownFileOfOtherUser() throws Exception
    {
        mockFinishedExport(CAROL);
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(BOB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMarkdownFileFromScriptsOfOtherAuthors() throws Exception
    {
        TemporaryResourceReference fileReference = mockFinishedExport(CAROL);
        File file = new File(this.temporaryDirectory, "export.md");
        Files.writeString(file.toPath(), "# Alice");
        when(this.temporaryResourceStore.getTemporaryFile(fileReference)).thenReturn(file);
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(MALLORY);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMissingMarkdownFile() throws Exception
    {
        // E.g. a canceled export.
        TemporaryResourceReference fileReference = mockFinishedExport(CAROL);
        when(this.temporaryResourceStore.getTemporaryFile(fileReference))
            .thenReturn(new File(this.temporaryDirectory, "missing.md"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMarkdownFileOfRunningExport() throws Exception
    {
        // The job is still writing the file.
        TemporaryResourceReference fileReference = mockFinishedExport(CAROL);
        File file = new File(this.temporaryDirectory, "export.md");
        Files.writeString(file.toPath(), "# Ali");
        when(this.temporaryResourceStore.getTemporaryFile(fileReference)).thenReturn(file);
        MarkdownExportJobStatus status = (MarkdownExportJobStatus) this.jobStatusStore.getJobStatus(EXPORT_ID);
        when(status.getState()).thenReturn(JobStatus.State.RUNNING);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMarkdownFileOfCanceledExport() throws Exception
    {
        mockFinishedExport(CAROL);
        MarkdownExportJobStatus status = (MarkdownExportJobStatus) this.jobStatusStore.getJobStatus(EXPORT_ID);
        when(status.isCanceled()).thenReturn(true);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMarkdownFileOfFailedExport() throws Exception
    {
        mockFinishedExport(CAROL);
        MarkdownExportJobStatus status = (MarkdownExportJobStatus) this.jobStatusStore.getJobStatus(EXPORT_ID);
        when(status.getError()).thenReturn(new Exception("failure"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertEquals(0, output.size());
    }

    @Test
    void writeMarkdownFileOfExportWithoutPages() throws Exception
    {
        // An export without pages has no file.
        MarkdownExportJobStatus status = exportStatus(CAROL);
        when(status.getState()).thenReturn(JobStatus.State.FINISHED);
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(status);

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, new ByteArrayOutputStream()));
        assertEquals("The export has no Markdown file.", this.scriptService.getLastError().getMessage());
    }

    @Test
    void writeMarkdownFileFailure() throws Exception
    {
        TemporaryResourceReference fileReference = mockFinishedExport(CAROL);
        File file = new File(this.temporaryDirectory, "export.md");
        Files.writeString(file.toPath(), "# Alice");
        when(this.temporaryResourceStore.getTemporaryFile(fileReference)).thenReturn(file);
        IOException exception = new IOException("Connection reset");
        OutputStream output = mock(OutputStream.class);
        doThrow(exception).when(output).write(any(byte[].class), anyInt(), anyInt());

        assertFalse(this.scriptService.writeMarkdownFile(EXPORT_ID, output));
        assertSame(exception, this.scriptService.getLastError());
        // E.g. the browser aborted the download.
        assertEquals("Failed to write the Markdown file of the export [[markdownexport, 42]]. "
            + "Root cause: [IOException: Connection reset]", this.logCapture.getMessage(0));
    }

    @Test
    void startExportWithoutPages() throws Exception
    {
        assertNull(this.scriptService.startExport(List.of()));
        assertEquals("No pages to export.", this.scriptService.getLastError().getMessage());
        verify(this.jobExecutor, never()).execute(any(), any());
    }

    @Test
    void getJobStatusOfRunningExport()
    {
        MarkdownExportJobStatus status = exportStatus(CAROL);
        Job job = mock(Job.class);
        when(job.getStatus()).thenReturn(status);
        when(this.jobExecutor.getJob(EXPORT_ID)).thenReturn(job);
        SafeMarkdownExportJobStatus safeStatus = mock(SafeMarkdownExportJobStatus.class);
        when(this.safeStatusProvider.get(status)).thenReturn(safeStatus);

        assertSame(safeStatus, this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void getJobStatusOfFinishedExport()
    {
        MarkdownExportJobStatus status = exportStatus(CAROL);
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(status);
        SafeMarkdownExportJobStatus safeStatus = mock(SafeMarkdownExportJobStatus.class);
        when(this.safeStatusProvider.get(status)).thenReturn(safeStatus);

        assertSame(safeStatus, this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void hideJobStatusFromOtherUsers()
    {
        // Even from scripts with programming right: the export page has it.
        MarkdownExportJobStatus status = exportStatus(CAROL);
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(status);
        when(this.safeStatusProvider.get(status)).thenReturn(mock(SafeMarkdownExportJobStatus.class));
        when(this.documentAccessBridge.getCurrentUserReference()).thenReturn(BOB);

        assertNull(this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void hideJobStatusFromScriptsOfOtherAuthors()
    {
        // A script of another author, viewed by the user who started the export, must not get the export.
        MarkdownExportJobStatus status = exportStatus(CAROL);
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(status);
        when(this.safeStatusProvider.get(status)).thenReturn(mock(SafeMarkdownExportJobStatus.class));
        when(this.documentAccessBridge.getCurrentAuthorReference()).thenReturn(MALLORY);

        assertNull(this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void getJobStatusOfOtherJobs()
    {
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(mock(JobStatus.class));

        assertNull(this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void getJobStatusOfUnknownJob()
    {
        assertNull(this.scriptService.getJobStatus(EXPORT_ID));
    }

    @Test
    void startExportFailure() throws Exception
    {
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        when(this.requestFactory.createRequest(List.of(ALICE, BOB))).thenReturn(request);
        JobException exception = new JobException("Job executor stopped");
        when(this.jobExecutor.execute("markdownexport", request)).thenThrow(exception);

        assertNull(this.scriptService.startExport(List.of(ALICE, BOB)));
        assertSame(exception, this.scriptService.getLastError());
        assertEquals("Failed to start the Markdown export of [2] pages.", this.logCapture.getMessage(0));
    }

    private TemporaryResourceReference mockFinishedExport(DocumentReference user)
    {
        MarkdownExportJobStatus status = exportStatus(user);
        TemporaryResourceReference fileReference = new TemporaryResourceReference("markdownexport", "export.md");
        when(status.getMarkdownFileReference()).thenReturn(fileReference);
        when(status.getState()).thenReturn(JobStatus.State.FINISHED);
        when(this.jobStatusStore.getJobStatus(EXPORT_ID)).thenReturn(status);
        return fileReference;
    }

    private static MarkdownExportJobStatus exportStatus(DocumentReference user)
    {
        MarkdownExportJobStatus status = mock(MarkdownExportJobStatus.class);
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setUserReference(user);
        request.setAuthorReference(DAVE);
        when(status.getRequest()).thenReturn(request);
        return status;
    }
}
