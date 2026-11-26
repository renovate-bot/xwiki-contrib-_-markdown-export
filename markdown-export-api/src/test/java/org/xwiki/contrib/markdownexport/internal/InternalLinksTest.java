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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link InternalLinks}.
 *
 * @version $Id$
 */
class InternalLinksTest
{
    private static final DocumentReference ALICE = new DocumentReference("wiki", "Space", "Alice");

    private static final DocumentReference BOB = new DocumentReference("wiki", "Space", "Bob");

    private static final DocumentReference CAROL = new DocumentReference("wiki", "Space", "Carol");

    private final InternalLinks internalLinks = new InternalLinks(List.of(ALICE, BOB));

    @Test
    void isExported()
    {
        assertTrue(this.internalLinks.isExported(ALICE));
        assertFalse(this.internalLinks.isExported(CAROL));
    }

    @Test
    void anchorsFollowGitHub()
    {
        // Lower case, spaces become hyphens, punctuation and symbols are removed, letters of any script are kept.
        assertEquals("section-a", this.internalLinks.addPageTitle(ALICE, "Section A"));
        assertEquals("whats-new-in-20", this.internalLinks.addHeading(ALICE, "H1", "What's new in 2.0?"));
        assertEquals("übersicht--größen_1",
            this.internalLinks.addHeading(ALICE, "H2", " Übersicht – Größen_1 "));
        // Only decimal digits are kept among numbers, and letters include alphabetic symbols.
        assertEquals("fläche-in-m", this.internalLinks.addHeading(ALICE, "H3", "Fläche in m²"));
        assertEquals("ⓐ-option", this.internalLinks.addHeading(ALICE, "H4", "Ⓐ Option"));
        // Join controls, e.g. the zero-width non-joiner of Persian, are removed.
        assertEquals("میخواهم", this.internalLinks.addHeading(ALICE, "H5", "می\u200Cخواهم"));
    }

    @Test
    void anchorsAreUniqueAcrossPages()
    {
        assertEquals("intro", this.internalLinks.addPageTitle(ALICE, "Intro"));
        assertEquals("intro-1", this.internalLinks.addHeading(ALICE, "HIntro", "Intro"));
        // An anchor that a heading text produces itself is not reused for a duplicate either.
        assertEquals("intro-2", this.internalLinks.addHeading(BOB, "HIntro2", "Intro-2"));
        assertEquals("intro-3", this.internalLinks.addHeading(BOB, "HIntro", "Intro"));
    }

    @Test
    void printDefinitions()
    {
        // A link to a page that comes later in the export is resolved once all pages are exported.
        assertEquals("export-link-1", this.internalLinks.getReference(BOB, null, "https://example.org/Bob"));
        assertEquals("export-link-2",
            this.internalLinks.getReference(BOB, "HDetails", "https://example.org/Bob#HDetails"));
        assertEquals("export-link-3",
            this.internalLinks.getReference(BOB, "HNoSuchHeading", "https://example.org/Bob#HNo"));
        // The same target gets the same reference.
        assertEquals("export-link-1", this.internalLinks.getReference(BOB, null, "https://example.org/Bob"));
        this.internalLinks.addPageTitle(ALICE, "Alice");
        this.internalLinks.addPageTitle(BOB, "Bob");
        this.internalLinks.addHeading(BOB, "HDetails", "Details");

        DefaultWikiPrinter printer = new DefaultWikiPrinter();
        this.internalLinks.printDefinitions(printer);

        assertEquals("\n\n[export-link-1]: #bob\n[export-link-2]: #details\n"
            + "[export-link-3]: https://example.org/Bob#HNo", printer.toString());
    }

    @Test
    void printNoDefinitions()
    {
        this.internalLinks.addPageTitle(ALICE, "Alice");

        DefaultWikiPrinter printer = new DefaultWikiPrinter();
        this.internalLinks.printDefinitions(printer);

        assertEquals("", printer.toString());
    }
}
