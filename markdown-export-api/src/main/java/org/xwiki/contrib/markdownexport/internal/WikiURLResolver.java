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

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.bridge.DocumentAccessBridge;
import org.xwiki.bridge.SkinAccessBridge;
import org.xwiki.component.annotation.Component;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.resource.CreateResourceReferenceException;
import org.xwiki.resource.CreateResourceTypeException;
import org.xwiki.resource.ResourceReference;
import org.xwiki.resource.ResourceReferenceResolver;
import org.xwiki.resource.ResourceType;
import org.xwiki.resource.ResourceTypeResolver;
import org.xwiki.resource.UnsupportedResourceReferenceException;
import org.xwiki.resource.entity.EntityResourceAction;
import org.xwiki.resource.entity.EntityResourceReference;
import org.xwiki.url.ExtendedURL;

import com.xpn.xwiki.XWikiContext;

/**
 * Resolves the URLs in the rendered content of a page, e.g. in the HTML that macros produce: relative URLs to
 * absolute ones, and URLs of the wiki to the pages they display; and gives the URLs of icons. The URLs of the wiki
 * are resolved like XWiki resolves the URLs of requests, with the URL scheme configured in {@code xwiki.properties}
 * ({@code url.format}); XWiki's {@code resource/standardURL} entity reference resolver isn't used because it falls
 * back to taking a URL that doesn't display a page for a page reference.
 *
 * @version $Id$
 * @since 0.1.0
 */
@Component(roles = WikiURLResolver.class)
@Singleton
public class WikiURLResolver
{
    /**
     * A URL that displays a page of the wiki.
     *
     * @param document the displayed page
     * @param anchor the anchor of the URL, or {@code null} if it has none
     */
    public record PageURL(DocumentReference document, String anchor)
    {
    }

    @Inject
    private DocumentAccessBridge documentAccessBridge;

    @Inject
    private SkinAccessBridge skinAccessBridge;

    @Inject
    private Provider<XWikiContext> xcontextProvider;

    @Inject
    private ResourceTypeResolver<ExtendedURL> typeResolver;

    @Inject
    private ResourceReferenceResolver<ExtendedURL> referenceResolver;

    @Inject
    private Logger logger;

    /**
     * @param url a URL in the rendered content of the given page, absolute or relative to the URL of the page, e.g.
     *            {@code /xwiki/bin/download/XWiki/Alice/avatar.png}
     * @param page the page
     * @return the absolute URL, as a browser resolves it when it displays the page, or {@code null} if it can't be
     *         resolved
     */
    public String getAbsoluteURL(String url, DocumentReference page)
    {
        try {
            return new URL(getViewURL(page), url).toString();
        } catch (MalformedURLException e) {
            this.logger.warn("Failed to resolve the URL [{}] of page [{}]. Root cause: [{}]", url, page,
                ExceptionUtils.getRootCauseMessage(e));
            return null;
        }
    }

    /**
     * @param iconName the name of an icon, e.g. {@code accept}, as in the images that the icon transformation puts in
     *            place of {@code (/)}
     * @param page the page that shows the icon
     * @return the absolute URL of the icon, as in the page in view mode, or {@code null} if it can't be resolved
     */
    public String getIconURL(String iconName, DocumentReference page)
    {
        return getAbsoluteURL(this.skinAccessBridge.getIconURL(iconName), page);
    }

    /**
     * @param url an absolute URL in the rendered content of the given page
     * @param page the page
     * @return the page that the URL displays, or {@code null} if it doesn't display a page, or isn't on the server of
     *         the given page; like XWiki when it serves a URL, the standard URL scheme (XWiki's default) takes a URL
     *         whose resource type it doesn't know, e.g. {@code /xwiki/unknown/x}, for a page
     */
    public PageURL getPageURL(String url, DocumentReference page)
    {
        try {
            URL parsedURL = new URL(url);
            if (!isOnSameServer(parsedURL, getViewURL(page))) {
                return null;
            }
            XWikiContext xcontext = this.xcontextProvider.get();
            // The path of the web application as in the URLs that XWiki generates.
            ExtendedURL extendedURL = new ExtendedURL(parsedURL, xcontext.getWiki().getWebAppPath(xcontext));
            ResourceType type = this.typeResolver.resolve(extendedURL, Map.of());
            ResourceReference reference = this.referenceResolver.resolve(extendedURL, type, Map.of());
            if (reference instanceof EntityResourceReference entityResourceReference
                && EntityResourceAction.VIEW.equals(entityResourceReference.getAction())) {
                return new PageURL(new DocumentReference(entityResourceReference.getEntityReference()),
                    StringUtils.defaultIfEmpty(entityResourceReference.getAnchor(), null));
            }
        } catch (MalformedURLException | CreateResourceReferenceException | CreateResourceTypeException
            | UnsupportedResourceReferenceException e) {
            // Not a URL of a resource of the wiki, e.g. outside of its web application.
        }
        return null;
    }

    private URL getViewURL(DocumentReference page) throws MalformedURLException
    {
        return new URL(this.documentAccessBridge.getDocumentURL(page, "view", null, null, true));
    }

    private static boolean isOnSameServer(URL url, URL otherURL)
    {
        return url.getProtocol().equalsIgnoreCase(otherURL.getProtocol())
            && url.getHost().equalsIgnoreCase(otherURL.getHost()) && getPort(url) == getPort(otherURL);
    }

    private static int getPort(URL url)
    {
        return url.getPort() == -1 ? url.getDefaultPort() : url.getPort();
    }
}
