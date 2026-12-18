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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.markdownexport.internal.MarkdownExporter;
import org.xwiki.job.AbstractJob;
import org.xwiki.job.GroupedJob;
import org.xwiki.job.JobGroupPath;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.temporary.TemporaryResourceReference;
import org.xwiki.resource.temporary.TemporaryResourceStore;
import org.xwiki.security.authorization.AuthorizationManager;
import org.xwiki.security.authorization.Right;

/**
 * Exports pages to a Markdown file, stored as a temporary resource. Like the PDF exports, the Markdown exports run one
 * after the other, those of all users in a single queue.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component
@Named(MarkdownExportJob.JOB_TYPE)
public class MarkdownExportJob extends AbstractJob<MarkdownExportJobRequest, MarkdownExportJobStatus>
    implements GroupedJob
{
    /**
     * The type of the Markdown export job.
     */
    public static final String JOB_TYPE = "markdownexport";

    private static final JobGroupPath GROUP_PATH = new JobGroupPath(List.of(JOB_TYPE));

    /**
     * The context entries that aren't needed once the pages are exported, and that aren't saved with the job status.
     */
    private static final List<String> SENSITIVE_CONTEXT_ENTRIES =
        List.of("request.session", "request.headers", "request.cookies");

    @Inject
    private MarkdownExporter exporter;

    @Inject
    private TemporaryResourceStore temporaryResourceStore;

    @Inject
    private AuthorizationManager authorization;

    @Override
    public String getType()
    {
        return JOB_TYPE;
    }

    @Override
    public JobGroupPath getGroupPath()
    {
        return GROUP_PATH;
    }

    @Override
    protected MarkdownExportJobStatus createNewStatus(MarkdownExportJobRequest request)
    {
        return new MarkdownExportJobStatus(getType(), request, this.observationManager, this.loggerManager);
    }

    @Override
    protected void runInternal() throws Exception
    {
        try {
            TemporaryResourceReference markdownFileReference = this.status.getMarkdownFileReference();
            if (markdownFileReference != null) {
                export(this.temporaryResourceStore.getTemporaryFile(markdownFileReference));
            }
        } finally {
            this.request.getContext().keySet().removeAll(SENSITIVE_CONTEXT_ENTRIES);
        }
    }

    /**
     * @return the pages to export that the user and the author recorded in the request are allowed to view, if the
     *         request asks to check their rights
     */
    private List<DocumentReference> getViewableDocuments()
    {
        return this.request.getDocuments().stream().filter(this::canView).toList();
    }

    private boolean canView(DocumentReference documentReference)
    {
        return (!this.request.isCheckRights()
            || this.authorization.hasAccess(Right.VIEW, this.request.getUserReference(), documentReference))
            && (!this.request.isCheckAuthorRights()
                || this.authorization.hasAccess(Right.VIEW, this.request.getAuthorReference(), documentReference));
    }

    private void export(File markdownFile) throws Exception
    {
        Files.createDirectories(markdownFile.getParentFile().toPath());
        boolean complete = false;
        try (Writer writer = Files.newBufferedWriter(markdownFile.toPath(), StandardCharsets.UTF_8)) {
            this.exporter.export(getViewableDocuments(), writer, this.status::isCanceled);
            complete = !this.status.isCanceled();
        } finally {
            // Nobody downloads an incomplete file.
            if (!complete) {
                Files.deleteIfExists(markdownFile.toPath());
            }
        }
    }
}
