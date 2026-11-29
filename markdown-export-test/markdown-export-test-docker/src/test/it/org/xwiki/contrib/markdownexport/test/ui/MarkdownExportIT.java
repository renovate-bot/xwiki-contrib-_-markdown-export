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
package org.xwiki.contrib.markdownexport.test.ui;

import java.util.List;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.xwiki.contrib.markdownexport.test.po.MarkdownExportModal;
import org.xwiki.contrib.markdownexport.test.po.MarkdownExportTreeModal;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.SpaceReference;
import org.xwiki.test.docker.junit5.TestReference;
import org.xwiki.test.docker.junit5.UITest;
import org.xwiki.test.ui.TestUtils;
import org.xwiki.test.ui.po.ViewPage;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Functional tests of the Markdown export.
 *
 * @version $Id$
 */
@UITest
class MarkdownExportIT
{
    @Test
    @Order(1)
    void exportPagesSelectedInThePageTree(TestUtils setup, TestReference testReference)
    {
        setup.loginAsSuperAdmin();
        DocumentReference childReference =
            new DocumentReference("WebHome", new SpaceReference("Child", testReference.getLastSpaceReference()));
        setup.createPage(testReference,
            "Link to [[the child>>doc:" + setup.serializeReference(childReference) + "]].", "Parent");
        // The child page logs a warning when it's rendered, which the export reports.
        setup.createPage(childReference, String.join("\n",
            "{{velocity}}",
            "#set ($discard = $services.logging.getLogger('MarkdownExportIT').warn('Warning of the child page'))",
            "{{/velocity}}",
            "",
            "= Section =",
            "",
            "Child text."), "Child");

        setup.createUserAndLogin("Exporter", "pass");
        ViewPage parentPage = setup.gotoPage(testReference);
        // Only the current page is selected by default.
        MarkdownExportModal exportModal = MarkdownExportTreeModal.open(parentPage).selectPage(childReference)
            .exportPages();

        assertEquals("The pages are exported, but problems occurred.", exportModal.getMessage());
        assertEquals(List.of("Warning of the child page"), exportModal.getLogMessages());
        // The link to the child page points to its heading in the file.
        assertEquals("# Parent\n\nLink to [the child][export-link-1].\n\n# Child\n\n## Section\n\nChild text.\n\n"
            + "[export-link-1]: #child", exportModal.getMarkdownFile());
    }

    @Test
    @Order(2)
    void exportTerminalPage(TestUtils setup, TestReference testReference)
    {
        // Still logged in as the user of the previous test.
        DocumentReference terminalPage = new DocumentReference("Terminal", testReference.getLastSpaceReference());
        setup.createPage(terminalPage, "Some **bold** text.", "Terminal page");
        ViewPage page = setup.gotoPage(terminalPage);

        // A terminal page has no page tree to select pages from.
        MarkdownExportModal exportModal = MarkdownExportModal.exportPage(page);

        assertEquals("The pages are exported.", exportModal.getMessage());
        assertEquals(List.of(), exportModal.getLogMessages());
        assertEquals("# Terminal page\n\nSome **bold** text.", exportModal.getMarkdownFile());
    }
}
