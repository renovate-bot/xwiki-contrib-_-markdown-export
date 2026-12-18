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
package org.xwiki.contrib.markdownexport.internal;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.renderer.printer.WikiPrinter;

/**
 * The anchors of the headings of one export, and the links to them.
 * <p>
 * Markdown has no syntax for heading anchors. Markdown viewers generate them from the heading text instead, each in
 * its own way; the anchors are those GitHub generates. Other viewers, e.g. GitLab, generate different anchors for
 * some headings. A link can point to a page that comes later in the export, whose anchors aren't known yet, so links
 * are written as reference links, and the link reference definitions are written after the last page.
 *
 * @version $Id$
 * @since 0.1.0
 */
public class InternalLinks
{
    private static final String NEW_LINE = "\n";

    /**
     * GitHub removes the characters that aren't letters, marks, decimal digits, connector punctuation, hyphens or
     * spaces, i.e. word characters without the join controls.
     */
    private static final Pattern REMOVED_CHARACTERS =
        Pattern.compile("[^\\w\\- ]|\\p{IsJoin_Control}", Pattern.UNICODE_CHARACTER_CLASS);

    /**
     * The prefix of the reference labels, so that they don't match text in brackets, which the Markdown renderer
     * doesn't escape.
     */
    private static final String REFERENCE_PREFIX = "export-link-";

    private record Target(DocumentReference document, String anchor, String url)
    {
    }

    private final Set<DocumentReference> exportedDocuments;

    /**
     * The anchors generated so far, with the number of duplicates of each one.
     */
    private final Map<String, Integer> anchorOccurrences = new HashMap<>();

    private final Map<DocumentReference, String> titleAnchors = new HashMap<>();

    /**
     * The anchors of the headings of each page, by heading id.
     */
    private final Map<DocumentReference, Map<String, String>> headingAnchors = new HashMap<>();

    /**
     * The number of the reference label of each link target.
     */
    private final Map<Target, Integer> references = new LinkedHashMap<>();

    /**
     * @param exportedDocuments the pages of the export, which internal links can point to
     */
    public InternalLinks(Collection<DocumentReference> exportedDocuments)
    {
        this.exportedDocuments = Set.copyOf(exportedDocuments);
    }

    /**
     * @param document a page
     * @return {@code true} if the page is part of the export
     */
    public boolean isExported(DocumentReference document)
    {
        return this.exportedDocuments.contains(document);
    }

    /**
     * Registers the title heading of a page, which links to the page point to. Headings have to be registered in the
     * order of the export, since the anchors of duplicate headings are numbered.
     *
     * @param document the page
     * @param text the plain text of the title
     * @return the anchor of the title heading
     */
    public String addPageTitle(DocumentReference document, String text)
    {
        String anchor = generateAnchor(text);
        this.titleAnchors.put(document, anchor);
        return anchor;
    }

    /**
     * Registers a heading of the content of a page. Headings have to be registered in the order of the export, since
     * the anchors of duplicate headings are numbered.
     *
     * @param document the page
     * @param headingId the id of the heading in the page, which links to the heading use as anchor
     * @param text the plain text of the heading
     * @return the anchor of the heading in the export
     */
    public String addHeading(DocumentReference document, String headingId, String text)
    {
        String anchor = generateAnchor(text);
        this.headingAnchors.computeIfAbsent(document, key -> new HashMap<>()).put(headingId, anchor);
        return anchor;
    }

    /**
     * @param document an exported page
     * @param anchor the anchor in the page, i.e. the id of one of its headings, or {@code null} to point to the page
     * @param url the URL to point to if the page has no heading with the given id
     * @return the label to use in a reference link, e.g. {@code [text][export-link-1]}
     */
    public String getReference(DocumentReference document, String anchor, String url)
    {
        return REFERENCE_PREFIX
            + this.references.computeIfAbsent(new Target(document, anchor, url), target -> this.references.size() + 1);
    }

    /**
     * Prints the link reference definitions of the references returned by
     * {@link #getReference(DocumentReference, String, String)}, once all the headings are registered.
     *
     * @param printer where to print the definitions
     */
    public void printDefinitions(WikiPrinter printer)
    {
        if (!this.references.isEmpty()) {
            // Separate the definitions from the last block.
            printer.print(NEW_LINE);
        }
        for (Map.Entry<Target, Integer> reference : this.references.entrySet()) {
            printer.print(NEW_LINE + '[' + REFERENCE_PREFIX + reference.getValue() + "]: "
                + getDestination(reference.getKey()));
        }
    }

    private String getDestination(Target target)
    {
        String anchor;
        if (target.anchor() == null) {
            anchor = this.titleAnchors.get(target.document());
        } else {
            anchor = this.headingAnchors.getOrDefault(target.document(), Map.of()).get(target.anchor());
        }
        return anchor != null ? '#' + anchor : target.url();
    }

    /**
     * Generates the anchor of a heading like GitHub does (see https://github.com/Flet/github-slugger).
     */
    private String generateAnchor(String text)
    {
        String baseAnchor = REMOVED_CHARACTERS.matcher(text.trim().toLowerCase(Locale.ROOT)).replaceAll("")
            .replace(' ', '-');
        String anchor = baseAnchor;
        while (this.anchorOccurrences.containsKey(anchor)) {
            anchor = baseAnchor + '-' + this.anchorOccurrences.merge(baseAnchor, 1, Integer::sum);
        }
        this.anchorOccurrences.put(anchor, 0);
        return anchor;
    }
}
