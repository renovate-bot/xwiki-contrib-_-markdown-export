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

import java.util.List;

import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.contrib.markdownexport.internal.job.MarkdownExportJobStatus;
import org.xwiki.job.DefaultRequest;
import org.xwiki.job.Request;
import org.xwiki.job.internal.script.safe.SafeCancelableJobStatus;
import org.xwiki.logging.LogLevel;
import org.xwiki.logging.LogQueue;
import org.xwiki.logging.event.LogEvent;
import org.xwiki.logging.tail.LogTail;
import org.xwiki.script.safe.ScriptSafeProvider;

/**
 * The status of a Markdown export, as exposed to scripts. The pages are rendered as the user who started the export,
 * so only this user gets the name of the file, the log and the error, and can cancel the export, through scripts of
 * the author of the script that started it. The request isn't exposed at all.
 *
 * @version $Id$
 * @since 1.0.0
 */
@SuppressWarnings("deprecation")
public class SafeMarkdownExportJobStatus extends SafeCancelableJobStatus<MarkdownExportJobStatus>
{
    private final DocumentAccessBridge documentAccessBridge;

    /**
     * @param status the wrapped status
     * @param safeProvider the provider of instances safe for public scripts
     * @param documentAccessBridge used to get the current user and author
     */
    public SafeMarkdownExportJobStatus(MarkdownExportJobStatus status, ScriptSafeProvider<?> safeProvider,
        DocumentAccessBridge documentAccessBridge)
    {
        super(status, safeProvider);

        this.documentAccessBridge = documentAccessBridge;
    }

    /**
     * @return the name of the Markdown file, or {@code null} if the current user didn't start the export through a
     *         script of the current author
     */
    public String getFileName()
    {
        return isStartedByCurrentUser() ? getWrapped().getRequest().getFileName() : null;
    }

    @Override
    public void cancel()
    {
        if (isStartedByCurrentUser()) {
            getWrapped().cancel();
        }
    }

    /**
     * @return a request with the id of the export only: the request holds the context the export runs with, including
     *         the user, which scripts must not change while the export waits to start
     */
    @Override
    public Request getRequest()
    {
        DefaultRequest request = new DefaultRequest();
        request.setId(getWrapped().getRequest().getId());
        return request;
    }

    @Override
    public Throwable getError()
    {
        return isStartedByCurrentUser() ? getWrapped().getError() : null;
    }

    @Override
    public LogTail getLogTail()
    {
        return isStartedByCurrentUser() ? getWrapped().getLogTail() : new LogQueue();
    }

    @Override
    @Deprecated
    public LogQueue getLog()
    {
        return isStartedByCurrentUser() ? getWrapped().getLog() : new LogQueue();
    }

    @Override
    @Deprecated
    public List<LogEvent> getLog(LogLevel level)
    {
        return isStartedByCurrentUser() ? getWrapped().getLog(level) : List.of();
    }

    private boolean isStartedByCurrentUser()
    {
        return getWrapped().getRequest().isStartedBy(this.documentAccessBridge.getCurrentUserReference(),
            this.documentAccessBridge.getCurrentAuthorReference());
    }
}
