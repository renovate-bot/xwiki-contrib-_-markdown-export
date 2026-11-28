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

import java.io.File;
import java.io.Writer;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.xwiki.contrib.markdownexport.internal.MarkdownExporter;
import org.xwiki.job.GroupedJob;
import org.xwiki.job.JobGroupPath;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.temporary.TemporaryResourceReference;
import org.xwiki.resource.temporary.TemporaryResourceStore;
import org.xwiki.security.authorization.AuthorizationManager;
import org.xwiki.security.authorization.Right;
import org.xwiki.test.junit5.XWikiTempDir;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;

import com.xpn.xwiki.XWikiException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MarkdownExportJob}.
 *
 * @version $Id$
 */
@ComponentTest
class MarkdownExportJobTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference BOB = new DocumentReference("wiki", "Space", "Bob");

    private static final DocumentReference CAROL = new DocumentReference("wiki", "XWiki", "Carol");

    private static final DocumentReference DAVE = new DocumentReference("wiki", "XWiki", "Dave");

    @InjectMockComponents
    private MarkdownExportJob job;

    @MockComponent
    private MarkdownExporter exporter;

    @MockComponent
    private TemporaryResourceStore temporaryResourceStore;

    @MockComponent
    private AuthorizationManager authorization;

    @XWikiTempDir
    private File temporaryDirectory;

    private File markdownFile;

    private final MarkdownExportJobRequest request = new MarkdownExportJobRequest();

    @BeforeEach
    void beforeEach() throws Exception
    {
        this.request.setDocuments(List.of(ALICE, BOB));
        this.request.setFileName("Alice.md");
        this.request.setContext(new HashMap<>(Map.of("user", "wiki:XWiki.Carol", "request.session", "session",
            "request.headers", "headers", "request.cookies", "cookies")));
        // The temporary file is in a directory that doesn't exist yet.
        this.markdownFile = new File(this.temporaryDirectory, "markdownexport/export.md");
        when(this.temporaryResourceStore.getTemporaryFile(any(TemporaryResourceReference.class)))
            .thenReturn(this.markdownFile);
        when(this.authorization.hasAccess(eq(Right.VIEW), any(), any(DocumentReference.class))).thenReturn(true);
    }

    @Test
    void writeTheMarkdownFile() throws Exception
    {
        doAnswer(invocation -> {
            invocation.<Writer>getArgument(1).write("# Alice");
            return null;
        }).when(this.exporter).export(eq(List.of(ALICE, BOB)), any(), any());

        this.job.initialize(this.request);
        this.job.runInternal();

        TemporaryResourceReference markdownFileReference = this.job.getStatus().getMarkdownFileReference();
        verify(this.temporaryResourceStore).getTemporaryFile(markdownFileReference);
        assertEquals("# Alice", Files.readString(this.markdownFile.toPath()));
    }

    @Test
    void exportThePagesTheUserAndTheAuthorCanView() throws Exception
    {
        this.request.setDocuments(List.of(ALICE, BOB, new DocumentReference("wiki", "Space", "Eve")));
        this.request.setCheckRights(true);
        this.request.setUserReference(CAROL);
        this.request.setAuthorReference(DAVE);
        when(this.authorization.hasAccess(Right.VIEW, CAROL, ALICE)).thenReturn(false);
        when(this.authorization.hasAccess(Right.VIEW, DAVE, BOB)).thenReturn(false);

        this.job.initialize(this.request);
        this.job.runInternal();

        verify(this.exporter).export(eq(List.of(new DocumentReference("wiki", "Space", "Eve"))), any(), any());
    }

    @Test
    void exportAllPagesWithoutCheckingRights() throws Exception
    {
        this.request.setCheckRights(false);
        this.request.setCheckAuthorRights(false);
        when(this.authorization.hasAccess(eq(Right.VIEW), any(), any(DocumentReference.class))).thenReturn(false);

        this.job.initialize(this.request);
        this.job.runInternal();

        verify(this.exporter).export(eq(List.of(ALICE, BOB)), any(), any());
    }

    @Test
    void markdownFileReference()
    {
        this.job.initialize(this.request);

        TemporaryResourceReference markdownFileReference = this.job.getStatus().getMarkdownFileReference();
        assertEquals("markdownexport", markdownFileReference.getModuleId());
        // The name of the temporary resource can't be guessed, and it belongs to the first page.
        assertEquals(ALICE, markdownFileReference.getOwningEntityReference());
        assertTrue(markdownFileReference.getResourceName().matches("[0-9a-f-]{36}\\.md"));
        assertEquals("Alice.md", markdownFileReference.getParameterValue("fileName"));
    }

    @Test
    void deleteTheMarkdownFileWhenCanceled() throws Exception
    {
        doAnswer(invocation -> {
            invocation.<Writer>getArgument(1).write("# Alice");
            this.job.getStatus().cancel();
            return null;
        }).when(this.exporter).export(eq(List.of(ALICE, BOB)), any(), any());

        this.job.initialize(this.request);
        this.job.runInternal();

        ArgumentCaptor<BooleanSupplier> canceled = ArgumentCaptor.forClass(BooleanSupplier.class);
        verify(this.exporter).export(eq(List.of(ALICE, BOB)), any(), canceled.capture());
        assertTrue(canceled.getValue().getAsBoolean());
        assertFalse(this.markdownFile.exists());
    }

    @Test
    void deleteTheMarkdownFileWhenTheExportFails() throws Exception
    {
        XWikiException exception = new XWikiException();
        doThrow(exception).when(this.exporter).export(eq(List.of(ALICE, BOB)), any(), any());

        this.job.initialize(this.request);

        assertSame(exception, assertThrows(XWikiException.class, () -> this.job.runInternal()));
        assertFalse(this.markdownFile.exists());
    }

    @Test
    void removeSensitiveContextEntries() throws Exception
    {
        this.job.initialize(this.request);
        this.job.runInternal();

        // The job status, which holds the request, is saved, while the session and the headers aren't needed anymore.
        assertEquals(Map.of("user", "wiki:XWiki.Carol"), this.request.getContext());
    }

    @Test
    void runOneExportAtATime()
    {
        // The jobs of a group run one after the other.
        GroupedJob groupedJob = assertInstanceOf(GroupedJob.class, this.job);
        assertEquals(new JobGroupPath(List.of("markdownexport")), groupedJob.getGroupPath());
    }

    @Test
    void exportNothing() throws Exception
    {
        this.request.setDocuments(List.of());

        this.job.initialize(this.request);
        this.job.runInternal();

        assertNull(this.job.getStatus().getMarkdownFileReference());
        verify(this.exporter, never()).export(any(), any(), any());
    }
}
