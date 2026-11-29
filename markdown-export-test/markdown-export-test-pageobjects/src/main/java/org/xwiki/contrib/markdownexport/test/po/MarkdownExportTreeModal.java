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
package org.xwiki.contrib.markdownexport.test.po;

import org.openqa.selenium.By;
import org.xwiki.flamingo.skin.test.po.ExportModal;
import org.xwiki.flamingo.skin.test.po.ExportTreeModal;
import org.xwiki.index.tree.test.po.DocumentTreeElement;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.test.ui.po.ViewPage;

/**
 * The export tree, opened for the Markdown export format, in which the pages to export are selected.
 *
 * @version $Id$
 * @since 1.0.0
 */
public class MarkdownExportTreeModal extends ExportTreeModal
{
    /**
     * The label of the Markdown export format in the Export modal.
     */
    static final String EXPORT_FORMAT = "Markdown";

    private final DocumentTreeElement documentTree;

    /**
     * Default constructor.
     */
    public MarkdownExportTreeModal()
    {
        // The export tree is ready once the parent constructor returns.
        this.documentTree = new DocumentTreeElement(getContainer().findElement(By.className("export-tree")));
    }

    /**
     * Opens the export tree of the Markdown export for a page that isn't a terminal page.
     *
     * @param viewPage the page whose Export modal to open
     * @return the export tree
     */
    public static MarkdownExportTreeModal open(ViewPage viewPage)
    {
        ExportModal.open(viewPage).exportAs(EXPORT_FORMAT);
        return new MarkdownExportTreeModal();
    }

    /**
     * Selects a page to export, in addition to the selected ones.
     *
     * @param page the page to select, shown in the export tree
     * @return this export tree
     */
    public MarkdownExportTreeModal selectPage(EntityReference page)
    {
        this.documentTree.getNode(page).select();
        return this;
    }

    /**
     * Exports the selected pages, and waits until the export is finished.
     *
     * @return the modal of the finished export
     */
    public MarkdownExportModal exportPages()
    {
        MarkdownExportModal exportModal = new MarkdownExportModal();
        export();
        exportModal.waitUntilFinished();
        return exportModal;
    }
}
