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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.slf4j.LoggerFactory;
import org.xwiki.logging.LoggerManager;
import org.xwiki.logging.logback.internal.DefaultLoggerManager;
import org.xwiki.logging.logback.internal.LogbackEventGenerator;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.observation.EventListener;
import org.xwiki.observation.ObservationManager;
import org.xwiki.observation.internal.DefaultObservationManager;
import org.xwiki.test.LogLevel;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectComponentManager;
import org.xwiki.test.mockito.MockitoComponentManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Unit tests for {@link MarkdownExportJobStatus}.
 *
 * @version $Id$
 */
@ComponentTest
@ComponentList({DefaultLoggerManager.class, DefaultObservationManager.class, LogbackEventGenerator.class})
class MarkdownExportJobStatusTest
{
    @InjectComponentManager
    private MockitoComponentManager componentManager;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @Test
    void keepALimitedLogAndLeaveTheWholeLogToTheServerLog() throws Exception
    {
        MarkdownExportJobRequest request = new MarkdownExportJobRequest();
        request.setDocuments(List.of(new DocumentReference("wiki", "Space", "Alice")));
        // Turns the log into the events that a job status records, as in XWiki.
        this.componentManager.getInstance(EventListener.class, "LogbackEventGenerator");
        // Looked up here, so that the logger manager filters the appender of the log capture when it isolates the log.
        MarkdownExportJobStatus status = new MarkdownExportJobStatus(MarkdownExportJob.JOB_TYPE, request,
            this.componentManager.getInstance(ObservationManager.class),
            this.componentManager.getInstance(LoggerManager.class));

        status.startListening();
        try {
            for (int i = 0; i < 51; i++) {
                LoggerFactory.getLogger(MarkdownExportJobStatusTest.class).warn("Deprecated usage of a method");
            }
        } finally {
            status.stopListening();
        }

        LimitedLogQueue log = assertInstanceOf(LimitedLogQueue.class, status.getLogTail());
        assertEquals(50, log.size());
        assertEquals(51, log.getWarningCount());
        assertEquals("Deprecated usage of a method", log.getFirstLogEvent().getFormattedMessage());
        for (int i = 0; i < 51; i++) {
            assertEquals("Deprecated usage of a method", this.logCapture.getMessage(i));
        }
    }
}
