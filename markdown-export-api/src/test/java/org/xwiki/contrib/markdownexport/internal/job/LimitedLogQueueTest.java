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
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;
import org.xwiki.logging.event.LogEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link LimitedLogQueue}.
 *
 * @version $Id$
 */
class LimitedLogQueueTest
{
    private final LimitedLogQueue log = new LimitedLogQueue(3);

    @Test
    void keepWarningsAndErrorsOnly()
    {
        this.log.debug("debug");
        this.log.info("info");
        this.log.warn("warning");
        this.log.error("error");

        assertEquals(List.of("warning", "error"), getMessages());
        assertEquals(1, this.log.getWarningCount());
        assertEquals(1, this.log.getErrorCount());
        assertTrue(this.log.isComplete());
    }

    @Test
    void keepTheFirstWarnings()
    {
        for (int i = 1; i <= 5; i++) {
            this.log.warn("warning {}", i);
        }

        assertEquals(List.of("warning 1", "warning 2", "warning 3"), getMessages());
        assertEquals(5, this.log.getWarningCount());
        assertFalse(this.log.isComplete());
    }

    @Test
    void replaceTheOldestWarningsWithErrors()
    {
        this.log.warn("warning 1");
        this.log.error("error 1");
        this.log.warn("warning 2");
        this.log.warn("warning 3");
        this.log.error("error 2");
        this.log.error("error 3");

        assertEquals(List.of("error 1", "error 2", "error 3"), getMessages());
        assertEquals(3, this.log.getWarningCount());
        assertEquals(3, this.log.getErrorCount());
        assertFalse(this.log.isComplete());
    }

    @Test
    void replaceTheOldestWarningWithAnError()
    {
        this.log.warn("warning 1");
        this.log.warn("warning 2");
        this.log.warn("warning 3");
        this.log.error("error 1");

        assertEquals(List.of("warning 2", "warning 3", "error 1"), getMessages());
        assertFalse(this.log.isComplete());
    }

    @Test
    void keepTheFirstErrors()
    {
        for (int i = 1; i <= 4; i++) {
            this.log.error("error {}", i);
        }

        assertEquals(List.of("error 1", "error 2", "error 3"), getMessages());
        assertEquals(4, this.log.getErrorCount());
        assertFalse(this.log.isComplete());
    }

    private List<String> getMessages()
    {
        return StreamSupport.stream(this.log.spliterator(), false).map(LogEvent::getFormattedMessage).toList();
    }
}
