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

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.component.annotation.Component;
import org.xwiki.context.Execution;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJob;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobRequest;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobStatus;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportRequestFactory;
import org.xwiki.export.pdf.internal.job.NavigationTreeDocumentReferenceComparator;
import org.xwiki.job.Job;
import org.xwiki.job.JobExecutor;
import org.xwiki.job.JobStatusStore;
import org.xwiki.job.event.status.JobStatus;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.temporary.TemporaryResourceStore;
import org.xwiki.script.safe.ScriptSafeProvider;
import org.xwiki.script.service.ScriptService;
import org.xwiki.security.authorization.AuthorizationManager;
import org.xwiki.security.authorization.Right;
import org.xwiki.stability.Unstable;

import com.xpn.xwiki.internal.export.DocumentSelectionResolver;

/**
 * Scripting API to export wiki pages to a single Markdown document.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component
@Named(MarkdownExportScriptService.ROLE_HINT)
@Singleton
@Unstable
public class MarkdownExportScriptService implements ScriptService
{
    /**
     * The role hint of this script service.
     */
    public static final String ROLE_HINT = "markdownExport";

    /**
     * The key under which the last encountered error is stored in the current execution context.
     */
    private static final String ERROR_KEY = String.format("scriptservice.%s.error", ROLE_HINT);

    @Inject
    private Logger logger;

    @Inject
    private AuthorizationManager authorization;

    @Inject
    private DocumentAccessBridge documentAccessBridge;

    @Inject
    private DocumentSelectionResolver documentSelectionResolver;

    /**
     * The comparator caches the page tree, so a new one is needed for each export.
     */
    @Inject
    private Provider<NavigationTreeDocumentReferenceComparator> documentReferenceComparatorProvider;

    @Inject
    private MarkdownExportRequestFactory requestFactory;

    @Inject
    private JobExecutor jobExecutor;

    @Inject
    private JobStatusStore jobStatusStore;

    @Inject
    private ScriptSafeProvider<MarkdownExportJobStatus> safeStatusProvider;

    @Inject
    private TemporaryResourceStore temporaryResourceStore;

    @Inject
    private Execution execution;

    /**
     * @return the existing pages selected for export by the current request, through the {@code pages},
     *         {@code excludes} and {@code filter} parameters of the export tree, that the current user and the
     *         current author (of the calling script) are allowed to view, ordered as in the page tree; hidden pages
     *         are included only when selected explicitly; {@code null} if the selection could not be resolved, see
     *         {@link #getLastError()}
     */
    public List<DocumentReference> getSelectedDocuments()
    {
        setError(null);

        try {
            List<DocumentReference> selectedDocuments = new ArrayList<>();
            // Pages selected explicitly are returned by the resolver whether they exist or not.
            for (DocumentReference documentReference : this.documentSelectionResolver.getSelectedDocuments(true)) {
                if (canView(documentReference) && this.documentAccessBridge.exists(documentReference)) {
                    selectedDocuments.add(documentReference);
                }
            }
            selectedDocuments.sort(this.documentReferenceComparatorProvider.get());
            return selectedDocuments;
        } catch (Exception e) {
            this.logger.error("Failed to resolve the pages selected for the Markdown export.", e);
            setError(e);
            return null;
        }
    }

    /**
     * Starts exporting the given pages, in the given order, to a Markdown file, as the current user. Pages that the
     * current user or the current author (of the calling script) is not allowed to view are skipped. The export runs
     * as a job: follow it with {@link #getJobStatus(List)}, and get the file with
     * {@link #writeMarkdownFile(List, OutputStream)}.
     *
     * @param documentReferences the pages to export
     * @return the id of the export job, or {@code null} if the export couldn't be started, see
     *         {@link #getLastError()}
     */
    public List<String> startExport(List<DocumentReference> documentReferences)
    {
        setError(null);

        // The first page gives its title to the file and owns it, so the user and the author have to be allowed to view
        // it as well. The job checks the rights again, since they can change while the export waits for the others.
        List<DocumentReference> viewableDocuments = documentReferences.stream().filter(this::canView).toList();
        if (viewableDocuments.isEmpty()) {
            setError(new IllegalArgumentException("No pages to export."));
            return null;
        }

        try {
            MarkdownExportJobRequest request = this.requestFactory.createRequest(viewableDocuments);
            this.jobExecutor.execute(MarkdownExportJob.JOB_TYPE, request);
            return request.getId();
        } catch (Exception e) {
            this.logger.error("Failed to start the Markdown export of [{}] pages.", viewableDocuments.size(), e);
            setError(e);
            return null;
        }
    }

    /**
     * The status of an export is only available to the user who started it, through scripts of the author of the
     * script that started it, since the pages are rendered as this user. Unlike {@code $services.job}, which restricts
     * the status only for scripts without programming right, this holds for all scripts.
     *
     * @param jobId the id of an export, as returned by {@link #startExport(List)}
     * @return the status of the export if the current user started it, through a script of the current author,
     *         {@code null} otherwise
     */
    public JobStatus getJobStatus(List<String> jobId)
    {
        MarkdownExportJobStatus status = getStatusOfCurrentUser(jobId);
        return status != null ? this.safeStatusProvider.get(status) : null;
    }

    /**
     * Writes the Markdown file of an export that finished successfully, if the current user started it, through a
     * script of the current author (see {@link #getJobStatus(List)}). The file is served this way, with a content type
     * the caller sets, rather than through the URL of its temporary resource, whose content type the browser would
     * guess from the content, e.g. HTML.
     *
     * @param jobId the id of an export, as returned by {@link #startExport(List)}
     * @param output where to write the file
     * @return {@code true} if the file was written, {@code false} if the current user didn't start the export, or the
     *         export has no complete file (yet or anymore), e.g. because it's running or was canceled, see
     *         {@link #getLastError()}
     */
    public boolean writeMarkdownFile(List<String> jobId, OutputStream output)
    {
        setError(null);

        try {
            File file = getCompleteMarkdownFile(jobId);
            if (file == null) {
                setError(new IllegalArgumentException("The export has no Markdown file."));
                return false;
            }
            Files.copy(file.toPath(), output);
            return true;
        } catch (IOException e) {
            // Mostly the browser aborting the download.
            this.logger.warn("Failed to write the Markdown file of the export [{}]. Root cause: [{}]", jobId,
                ExceptionUtils.getRootCauseMessage(e));
            setError(e);
            return false;
        }
    }

    private File getCompleteMarkdownFile(List<String> jobId) throws IOException
    {
        MarkdownExportJobStatus status = getStatusOfCurrentUser(jobId);
        if (status == null || !isFinishedSuccessfully(status) || status.getMarkdownFileReference() == null) {
            return null;
        }
        File file = this.temporaryResourceStore.getTemporaryFile(status.getMarkdownFileReference());
        return file.exists() ? file : null;
    }

    private static boolean isFinishedSuccessfully(MarkdownExportJobStatus status)
    {
        return status.getState() == JobStatus.State.FINISHED && !status.isCanceled() && status.getError() == null;
    }

    private MarkdownExportJobStatus getStatusOfCurrentUser(List<String> jobId)
    {
        Job job = this.jobExecutor.getJob(jobId);
        JobStatus status = job != null ? job.getStatus() : this.jobStatusStore.getJobStatus(jobId);
        if (status instanceof MarkdownExportJobStatus exportStatus
            && exportStatus.getRequest().isStartedBy(this.documentAccessBridge.getCurrentUserReference(),
                this.documentAccessBridge.getCurrentAuthorReference())) {
            return exportStatus;
        }
        return null;
    }

    /**
     * A script must not reach pages through the current user that the author of the script isn't allowed to view, so
     * the rights of both are checked, as the Security guide of XWiki requires, and as the PDF export does.
     */
    private boolean canView(DocumentReference documentReference)
    {
        return this.authorization.hasAccess(Right.VIEW, this.documentAccessBridge.getCurrentUserReference(),
            documentReference)
            && this.authorization.hasAccess(Right.VIEW, this.documentAccessBridge.getCurrentAuthorReference(),
                documentReference);
    }

    /**
     * @return the last error encountered by this script service in the current execution context, or {@code null}
     */
    public Exception getLastError()
    {
        return (Exception) this.execution.getContext().getProperty(ERROR_KEY);
    }

    private void setError(Exception e)
    {
        this.execution.getContext().setProperty(ERROR_KEY, e);
    }
}
