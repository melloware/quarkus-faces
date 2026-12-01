package org.primefaces.showcase.util;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Up to PrimeFaces 16 the demos of QuarkusFaces lived below {@code /ui/}. Since PrimeFaces 17 the pages use the
 * same paths as the PrimeFaces showcase, so old bookmarks and search results are permanently redirected:
 * {@code /ui/input/autoComplete.xhtml} becomes {@code /input/autoComplete.xhtml}, {@code /ui/ajax/basic}
 * becomes {@code /ajax/basic.xhtml}.
 */
@WebFilter("/ui/*")
public class LegacyUiRedirectFilter implements Filter {

    private static final String LEGACY_PREFIX = "/ui";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        if (!path.startsWith(LEGACY_PREFIX + "/")) {
            chain.doFilter(request, response);
            return;
        }

        String target = httpRequest.getContextPath() + path.substring(LEGACY_PREFIX.length());
        // the pages are served with their .xhtml extension (no extensionless mapping on Quarkus)
        if (!target.substring(target.lastIndexOf('/') + 1).contains(".")) {
            target += ".xhtml";
        }
        String query = httpRequest.getQueryString();
        if (query != null) {
            target += "?" + query;
        }

        httpResponse.setStatus(HttpServletResponse.SC_MOVED_PERMANENTLY);
        httpResponse.setHeader("Location", target);
    }
}
