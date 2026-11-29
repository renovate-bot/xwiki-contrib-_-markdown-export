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

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.xwiki.flamingo.skin.test.po.ExportModal;
import org.xwiki.test.ui.po.BaseModal;
import org.xwiki.test.ui.po.ViewPage;

/**
 * The modal in which the Markdown export runs: it shows the progress and the result of the export, the warnings and
 * errors that the export logged, and offers the Markdown file for download.
 *
 * @version $Id$
 * @since 1.0.0
 */
public class MarkdownExportModal extends BaseModal
{
    private static final By MESSAGE = By.className("markdown-export-message");

    // The message of an export that is finished, successfully or not.
    private static final By FINAL_MESSAGE = By.cssSelector(".markdown-export-message.successmessage, "
        + ".markdown-export-message.warningmessage, .markdown-export-message.errormessage");

    // In seconds: the export runs in the background, and the modal polls its status.
    private static final int EXPORT_TIMEOUT = 60;

    private static final long HTTP_OK = 200;

    /**
     * Default constructor. The modal is present but hidden once the page is loaded: create the page object before
     * opening the modal (see {@link BaseModal}).
     */
    public MarkdownExportModal()
    {
        super(By.className("markdown-export-modal"));
    }

    /**
     * Exports a terminal page, which the Export modal exports directly, without the export tree, and waits until the
     * export is finished.
     *
     * @param viewPage the page to export
     * @return the modal of the finished export
     */
    public static MarkdownExportModal exportPage(ViewPage viewPage)
    {
        MarkdownExportModal exportModal = new MarkdownExportModal();
        ExportModal.open(viewPage).exportAs(MarkdownExportTreeModal.EXPORT_FORMAT);
        exportModal.waitUntilFinished();
        return exportModal;
    }

    /**
     * Waits until the export that runs in the modal is finished.
     */
    void waitUntilFinished()
    {
        // Not XWikiWebDriver#waitUntilCondition(condition, timeout), which leaves the implicit wait of the driver at
        // that timeout, so that every later lookup of a missing element would wait as long.
        new WebDriverWait(getDriver(), Duration.ofSeconds(EXPORT_TIMEOUT))
            .until(driver -> getDriver().hasElementWithoutWaiting(this.container, FINAL_MESSAGE));
    }

    /**
     * @return the message that tells the state of the export, e.g. that it's finished
     */
    public String getMessage()
    {
        return this.container.findElement(MESSAGE).getText();
    }

    /**
     * @return the messages of the warnings and errors that the export logged, as listed in the modal once the export
     *     is finished
     */
    public List<String> getLogMessages()
    {
        // The list is complete once the export is finished, so there's nothing to wait for.
        return getDriver().findElementsWithoutWaiting(this.container, By.cssSelector(".markdown-export-log .log-item"))
            .stream().map(WebElement::getText).toList();
    }

    /**
     * Downloads the Markdown file of the finished export, as the download button of the modal does.
     *
     * @return the content of the Markdown file
     * @throws IllegalStateException if the modal offers no file, or the file couldn't be downloaded
     */
    public String getMarkdownFile()
    {
        WebElement downloadButton = this.container.findElement(By.className("markdown-export-download"));
        String url = downloadButton.getAttribute("href");
        if (url == null || !downloadButton.isDisplayed()) {
            throw new IllegalStateException("The modal offers no Markdown file: " + getMessage());
        }
        // The browser downloads the file, since the test reaches XWiki under another host name than the browser, and
        // only the user who started the export gets the file.
        @SuppressWarnings("unchecked")
        Map<String, Object> response = (Map<String, Object>) getDriver().executeAsyncScript(String.join("\n",
            "const [url, callback] = arguments;",
            "fetch(url).then(async response => callback({status: response.status, text: await response.text()}))",
            "  .catch(error => callback({status: 0, text: String(error)}));"), url);
        Object status = response.get("status");
        if (!Long.valueOf(HTTP_OK).equals(status)) {
            throw new IllegalStateException(String.format(
                "Failed to download the Markdown file from [%s]: status [%s], response [%s]", url, status,
                response.get("text")));
        }
        return (String) response.get("text");
    }
}
