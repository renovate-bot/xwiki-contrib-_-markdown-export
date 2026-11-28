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
import java.util.Objects;

import org.xwiki.job.api.AbstractCheckRightsRequest;
import org.xwiki.model.reference.DocumentReference;

/**
 * The request of a Markdown export: the pages to export, in their order in the export, and the name of the file.
 *
 * @version $Id$
 * @since 1.0.0
 */
public class MarkdownExportJobRequest extends AbstractCheckRightsRequest
{
    private static final long serialVersionUID = 1L;

    private static final String PROPERTY_DOCUMENTS = "documents";

    private static final String PROPERTY_FILE_NAME = "fileName";

    /**
     * @return the pages to export
     */
    public List<DocumentReference> getDocuments()
    {
        return getProperty(PROPERTY_DOCUMENTS, List.of());
    }

    /**
     * @param documents the pages to export
     */
    public void setDocuments(List<DocumentReference> documents)
    {
        setProperty(PROPERTY_DOCUMENTS, documents);
    }

    /**
     * @param user a user, {@code null} for guests
     * @param author the author of the script that asks, which has to be the author of the script that started the
     *            export, so that the scripts of other authors that the user views don't get the export
     * @return {@code true} if the given user, through a script of the given author, started the export; all guests
     *         count as the same user
     */
    public boolean isStartedBy(DocumentReference user, DocumentReference author)
    {
        return Objects.equals(getUserReference(), user) && Objects.equals(getAuthorReference(), author);
    }

    /**
     * @return the name of the Markdown file
     */
    public String getFileName()
    {
        return getProperty(PROPERTY_FILE_NAME);
    }

    /**
     * @param fileName the name of the Markdown file
     */
    public void setFileName(String fileName)
    {
        setProperty(PROPERTY_FILE_NAME, fileName);
    }
}
