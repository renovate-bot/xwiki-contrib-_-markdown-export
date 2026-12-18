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

import org.xwiki.logging.LogLevel;
import org.xwiki.logging.LogQueue;
import org.xwiki.logging.event.LogEvent;

/**
 * A job log that is bounded in size however much the job logs: it keeps the first warnings and errors up to the limit,
 * an error replacing the oldest warning once the limit is reached, and counts all of them. Messages below the warning
 * level are neither kept nor counted. The limit applies to the logging methods, not to the methods of {@link
 * java.util.Queue} such as {@code add}, which change the log without counting.
 *
 * @version $Id$
 * @since 0.1.0
 */
public class LimitedLogQueue extends LogQueue
{
    private static final long serialVersionUID = 1L;

    private final int limit;

    private int warningCount;

    private int errorCount;

    private boolean complete = true;

    /**
     * @param limit the maximum number of messages to keep
     */
    public LimitedLogQueue(int limit)
    {
        this.limit = limit;
    }

    @Override
    public synchronized void log(LogEvent logEvent)
    {
        if (logEvent.getLevel() == LogLevel.ERROR) {
            this.errorCount++;
            if (size() < this.limit || removeOldestWarning()) {
                add(logEvent);
            } else {
                this.complete = false;
            }
        } else if (logEvent.getLevel() == LogLevel.WARN) {
            this.warningCount++;
            if (size() < this.limit) {
                add(logEvent);
            } else {
                this.complete = false;
            }
        }
    }

    private boolean removeOldestWarning()
    {
        boolean removed = stream().filter(logEvent -> logEvent.getLevel() == LogLevel.WARN).findFirst()
            .map(this::remove).orElse(false);
        if (removed) {
            this.complete = false;
        }
        return removed;
    }

    /**
     * @return the number of warnings logged, including those that aren't kept
     */
    public synchronized int getWarningCount()
    {
        return this.warningCount;
    }

    /**
     * @return the number of errors logged, including those that aren't kept
     */
    public synchronized int getErrorCount()
    {
        return this.errorCount;
    }

    /**
     * @return {@code true} if all the warnings and errors logged are kept
     */
    public synchronized boolean isComplete()
    {
        return this.complete;
    }
}
