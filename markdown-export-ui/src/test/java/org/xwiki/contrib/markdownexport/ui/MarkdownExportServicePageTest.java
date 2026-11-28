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
package org.xwiki.contrib.markdownexport.ui;

import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.contrib.markdownexport.internal.job.LimitedLogQueue;
import org.xwiki.contrib.markdownexport.internal.script.SafeMarkdownExportJobStatus;
import org.xwiki.contrib.markdownexport.script.MarkdownExportScriptService;
import org.xwiki.csrf.script.CSRFTokenScriptService;
import org.xwiki.job.DefaultRequest;
import org.xwiki.job.event.status.JobProgress;
import org.xwiki.job.event.status.JobStatus.State;
import org.xwiki.localization.macro.internal.TranslationMacro;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.properties.internal.converter.ListConverter;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.script.service.ScriptService;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.page.HTML50ComponentList;
import org.xwiki.test.page.PageTest;
import org.xwiki.test.page.XWikiSyntax21ComponentList;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.web.XWikiServletRequestStub;
import com.xpn.xwiki.web.XWikiServletResponseStub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Page tests for the service page {@code MarkdownExport.Code.ExportService} of the export dialog.
 *
 * @version $Id$
 */
@HTML50ComponentList
@XWikiSyntax21ComponentList
// The page passes the job id from the request, a String[], to a List parameter, through the converter of the wiki.
@ComponentList({ TranslationMacro.class, ListConverter.class })
class MarkdownExportServicePageTest extends PageTest
{
    private static final DocumentReference SERVICE_PAGE =
        new DocumentReference("xwiki", List.of("MarkdownExport", "Code"), "ExportService");

    // The build inserts the code of the page from its own file when it packages the page.
    private static final Path SERVICE_PAGE_CONTENT =
        Path.of("src/main/resources/MarkdownExport/Code/ExportService.content.xwiki");

    private static final DocumentReference ALICE = new DocumentReference("xwiki", "Space", "Alice");

    private static final List<String> JOB_ID = List.of("markdownexport", "42");

    private static final String ERROR = "error";

    private MarkdownExportScriptService markdownExport;

    private CSRFTokenScriptService csrf;

    private XWikiServletRequestStub spiedRequest;

    private XWikiServletResponseStub spiedResponse;

    private final StringWriter responseContent = new StringWriter();

    @BeforeEach
    void beforeEach() throws Exception
    {
        this.markdownExport = this.componentManager.registerMockComponent(ScriptService.class, "markdownExport",
            MarkdownExportScriptService.class, false);
        this.csrf = this.componentManager.registerMockComponent(ScriptService.class, "csrf",
            CSRFTokenScriptService.class, false);
        when(this.csrf.isTokenValid("valid")).thenReturn(true);

        // The stubs don't implement the HTTP method, the status and the writer, and XWikiContext only takes the
        // deprecated request and response types in XWiki 17.10.
        this.spiedRequest = spy(this.request);
        this.context.setRequest(this.spiedRequest);
        this.spiedResponse = spy(this.response);
        doReturn(new PrintWriter(this.responseContent)).when(this.spiedResponse).getWriter();
        this.context.setResponse(this.spiedResponse);
    }

    @Test
    void rejectActionsWithoutPost() throws Exception
    {
        this.spiedRequest.put("action", "export");
        when(this.spiedRequest.getMethod()).thenReturn("GET");

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(405);
        verify(this.spiedResponse).setHeader("Allow", "POST");
        assertEquals("markdownExport.invalidRequest", error.get(ERROR).asText());
    }

    @Test
    void rejectUnknownActions() throws Exception
    {
        post("delete");

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(400);
        assertEquals("markdownExport.invalidRequest", error.get(ERROR).asText());
    }

    @Test
    void rejectInvalidToken() throws Exception
    {
        post("export", "forged");

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(403);
        assertEquals("markdownExport.invalidToken", error.get(ERROR).asText());
        verify(this.markdownExport, never()).startExport(any());
    }

    @Test
    void startExport() throws Exception
    {
        post("export");
        when(this.markdownExport.getSelectedDocuments()).thenReturn(List.of(ALICE));
        when(this.markdownExport.startExport(List.of(ALICE))).thenReturn(JOB_ID);
        SafeMarkdownExportJobStatus status = mockStatus(State.RUNNING);
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        JsonNode json = renderJSON("get");

        assertEquals("{\"id\":[\"markdownexport\",\"42\"],\"state\":\"RUNNING\",\"canceled\":false,"
            + "\"progress\":{\"offset\":0.5}}", json.toString());
    }

    @Test
    void startExportWithoutPages() throws Exception
    {
        post("export");
        when(this.markdownExport.getSelectedDocuments()).thenReturn(List.of());

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(404);
        assertEquals("markdownExport.noPages", error.get(ERROR).asText());
        verify(this.markdownExport, never()).startExport(any());
    }

    @Test
    void startExportFailure() throws Exception
    {
        post("export");
        when(this.markdownExport.getSelectedDocuments()).thenReturn(List.of(ALICE));
        when(this.markdownExport.startExport(List.of(ALICE))).thenReturn(null);
        when(this.markdownExport.getLastError()).thenReturn(new Exception("Job queue full"));

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(500);
        assertEquals("markdownExport.failed [Exception: Job queue full]", error.get(ERROR).asText());
    }

    @Test
    void getStatusOfFinishedExport() throws Exception
    {
        putJobId();
        SafeMarkdownExportJobStatus status = mockStatus(State.FINISHED);
        LimitedLogQueue log = new LimitedLogQueue(50);
        log.warn("Deprecated usage of a method");
        when(status.getLogTail()).thenReturn(log);
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        JsonNode json = renderJSON("get");

        assertEquals("/xwiki/bin/get/MarkdownExport/Code/ExportService?jobId=markdownexport&jobId=42&download=true",
            json.get("downloadURL").asText());
        JsonNode jsonLog = json.get("log");
        assertEquals(0, jsonLog.get("errorCount").asInt());
        assertEquals(1, jsonLog.get("warningCount").asInt());
        assertEquals(1, jsonLog.get("size").asInt());
        assertTrue(jsonLog.get("complete").asBoolean());
        assertTrue(jsonLog.get("html").asText().contains("Deprecated usage of a method"));
    }

    @Test
    void escapeLogMessages() throws Exception
    {
        // The dialog inserts the HTML of the log into the page.
        putJobId();
        SafeMarkdownExportJobStatus status = mockStatus(State.FINISHED);
        LimitedLogQueue log = new LimitedLogQueue(50);
        log.warn("Failed to render <img src=x onerror=alert(1)>");
        when(status.getLogTail()).thenReturn(log);
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        String html = renderJSON("get").get("log").get("html").asText();

        assertTrue(html.contains("Failed to render &#60;img src=x onerror=alert(1)&#62;"), html);
        assertFalse(html.contains("<img"), html);
    }

    @Test
    void getStatusOfFailedExport() throws Exception
    {
        putJobId();
        SafeMarkdownExportJobStatus status = mockStatus(State.FINISHED);
        when(status.getError()).thenReturn(new Exception("Disk full"));
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        JsonNode json = renderJSON("get");

        assertEquals("markdownExport.finish.error [Exception: Disk full]", json.get(ERROR).asText());
        assertFalse(json.has("downloadURL"));
    }

    @Test
    void getStatusOfUnknownExport() throws Exception
    {
        putJobId();

        JsonNode error = renderJSON("get");

        verify(this.spiedResponse).setStatus(404);
        assertEquals("markdownExport.notFound", error.get(ERROR).asText());
    }

    @Test
    void cancelExport() throws Exception
    {
        post("cancel");
        putJobId();
        SafeMarkdownExportJobStatus status = mockStatus(State.RUNNING);
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        JsonNode json = renderJSON("get");

        verify(status).cancel();
        assertEquals("RUNNING", json.get("state").asText());
    }

    @Test
    void downloadMarkdownFile() throws Exception
    {
        putJobId();
        this.spiedRequest.put("download", "true");
        SafeMarkdownExportJobStatus status = mockStatus(State.FINISHED);
        when(status.getFileName()).thenReturn("Ä*b c.md");
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);
        when(this.markdownExport.writeMarkdownFile(eq(JOB_ID), any(OutputStream.class))).thenReturn(true);

        render("get");

        verify(this.markdownExport).writeMarkdownFile(eq(JOB_ID), any(OutputStream.class));
        verify(this.spiedResponse).setContentType("text/markdown; charset=UTF-8");
        verify(this.spiedResponse).setHeader("X-Content-Type-Options", "nosniff");
        verify(this.spiedResponse).setHeader("Content-Disposition", "attachment; filename*=UTF-8''%C3%84%2Ab%20c.md");
    }

    @Test
    void downloadMissingMarkdownFile() throws Exception
    {
        putJobId();
        this.spiedRequest.put("download", "true");
        SafeMarkdownExportJobStatus status = mockStatus(State.FINISHED);
        when(status.getFileName()).thenReturn("Alice.md");
        when(this.markdownExport.getJobStatus(JOB_ID)).thenReturn(status);

        render("get");

        // The browser displays the error itself, since it requested the file.
        verify(this.spiedResponse).setStatus(404);
        verify(this.spiedResponse).setContentType("text/plain");
        assertEquals("markdownExport.noFile", this.responseContent.toString());
    }

    @Test
    void viewDescription() throws Exception
    {
        XWikiDocument page = loadServicePage();
        this.context.setAction("view");

        assertTrue(page.getRenderedContent(this.context).contains("markdownExport.description"));
    }

    private void post(String action)
    {
        post(action, "valid");
    }

    private void post(String action, String token)
    {
        when(this.spiedRequest.getMethod()).thenReturn("POST");
        this.spiedRequest.put("action", action);
        this.spiedRequest.put("form_token", token);
    }

    private void putJobId()
    {
        JOB_ID.forEach(jobIdPart -> this.spiedRequest.put("jobId", jobIdPart));
    }

    private SafeMarkdownExportJobStatus mockStatus(State state)
    {
        SafeMarkdownExportJobStatus status = mock(SafeMarkdownExportJobStatus.class);
        DefaultRequest request = new DefaultRequest();
        request.setId(JOB_ID);
        when(status.getRequest()).thenReturn(request);
        when(status.getState()).thenReturn(state);
        JobProgress progress = mock(JobProgress.class);
        when(progress.getOffset()).thenReturn(0.5);
        when(status.getProgress()).thenReturn(progress);
        when(status.getLogTail()).thenReturn(new LimitedLogQueue(50));
        return status;
    }

    private XWikiDocument loadServicePage() throws Exception
    {
        XWikiDocument page = loadPage(SERVICE_PAGE);
        page.setContent(Files.readString(SERVICE_PAGE_CONTENT));
        page.setSyntax(Syntax.XWIKI_2_1);
        this.context.setDoc(page);
        return page;
    }

    private JsonNode renderJSON(String action) throws Exception
    {
        render(action);
        return new ObjectMapper().readTree(this.responseContent.toString());
    }

    private void render(String action) throws Exception
    {
        XWikiDocument page = loadServicePage();
        this.context.setAction(action);
        page.getRenderedContent(this.context);
    }
}
