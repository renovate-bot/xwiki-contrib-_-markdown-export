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
 * @since 0.1.0
 */
public class MarkdownExportJobStatus extends DefaultJobStatus<MarkdownExportJobRequest>
{
    /**
     * The temporary resource module of the Markdown files.
     */
    public static final String TEMPORARY_RESOURCE_MODULE = "markdownexport";

    /**
     * The maximum number of warnings and errors that the status keeps.
     */
    private static final int LOG_LIMIT = 50;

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
        // The exported pages log what they log when they are viewed, e.g. deprecation warnings, which can be tens of
        // thousands of messages for a large export. XWiki's default log queue would keep all of them in memory, and its
        // job status display would render all of them in a single request.
        setLoggerTail(new LimitedLogQueue(LOG_LIMIT));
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
     * Doesn't isolate the log of the export, so that it goes to the server log like the log of a page view, which keeps
     * all of it, while the status keeps a limited part of it.
     *
     * @return {@code false}
     */
    @Override
    public boolean isIsolated()
    {
        return false;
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
