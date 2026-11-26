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

import java.util.List;
import java.util.UUID;

import org.xwiki.job.DefaultJobStatus;
import org.xwiki.logging.LoggerManager;
import org.xwiki.observation.ObservationManager;
import org.xwiki.resource.temporary.TemporaryResourceReference;

/**
 * The status of a Markdown export, which refers to the Markdown file.
 *
 * @version $Id$
 * @since 1.0
 */
public class MarkdownExportJobStatus extends DefaultJobStatus<MarkdownExportJobRequest>
{
    /**
     * The temporary resource module of the Markdown files.
     */
    public static final String TEMPORARY_RESOURCE_MODULE = "markdownexport";

    private final TemporaryResourceReference markdownFileReference;

    /**
     * @param jobType the type of the job
     * @param request the request of the export
     * @param observationManager the observation manager component
     * @param loggerManager the logger manager component
     */
    public MarkdownExportJobStatus(String jobType, MarkdownExportJobRequest request,
        ObservationManager observationManager, LoggerManager loggerManager)
    {
        super(jobType, request, null, observationManager, loggerManager);

        setCancelable(true);
        if (request.getDocuments().isEmpty()) {
            this.markdownFileReference = null;
        } else {
            // The URL of the temporary resource isn't handed out (see the script service), but its name can't be
            // guessed anyway, and only users who can view the first page could use it.
            this.markdownFileReference = new TemporaryResourceReference(TEMPORARY_RESOURCE_MODULE,
                List.of(UUID.randomUUID() + ".md"), request.getDocuments().get(0));
            this.markdownFileReference.addParameter("fileName", request.getFileName());
        }
    }

    /**
     * Doesn't isolate the log of the export, so that it goes to the server log like the log of a page view.
     *
     * @return {@code false}
     */
    @Override
    public boolean isIsolated()
    {
        return false;
    }

    /**
     * Doesn't record the log of the export: the exported pages log what they log when they are viewed, e.g.
     * deprecation warnings, tens of thousands of messages for a large export. The status would keep them in memory, and
     * XWiki's job status display renders all of them in a single request.
     */
    @Override
    public void startListening()
    {
        super.startListening();
        ignoreLogs(true);
    }

    /**
     * @return the Markdown file, available once the export is finished without errors, or {@code null} if there are
     *         no pages to export
     */
    public TemporaryResourceReference getMarkdownFileReference()
    {
        return this.markdownFileReference;
    }
}
