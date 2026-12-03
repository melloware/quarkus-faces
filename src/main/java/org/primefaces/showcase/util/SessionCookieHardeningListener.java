package org.primefaces.showcase.util;

import java.util.List;

import io.undertow.server.HttpServerExchange;
import io.undertow.server.handlers.Cookie;
import io.undertow.server.handlers.CookieSameSiteMode;
import io.undertow.servlet.spec.ServletContextImpl;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/**
 * Makes sure the {@code JSESSIONID} cookie has {@code SameSite=Strict} and {@code Secure} when the request came in over
 * HTTPS ({@code HttpOnly} comes from {@code web.xml}).
 * <p>
 * {@code quarkus.http.same-site-cookie} doesn't reach the servlet session cookie (it only applies to cookies added
 * through the Vert.x cookie API), and the Quarkus Undertow fork ignores the {@code SameSite} attribute of
 * {@code SessionCookieConfig} (and the matching {@code web.xml} {@code <attribute>}). So the cookie is rewritten by a
 * handler added to Undertow's handler chain here: listeners run before the deployment builds its initial handler chain.
 * <p>
 * This is decided per request instead of once on {@code SessionCookieConfig}: a {@code Secure} session cookie sent
 * over plain HTTP (a jar run locally and opened through {@code 127.0.0.1} or a LAN address) is dropped by the browser,
 * so every request gets a new session and every postback fails with {@code ViewExpiredException}. HTTPS is either the
 * request scheme or {@code X-Forwarded-Proto} (Koyeb terminates TLS and forwards plain HTTP).
 */
@WebListener
public class SessionCookieHardeningListener implements ServletContextListener {

    private static final String SESSION_COOKIE_NAME = "JSESSIONID";
    private static final String STRICT = CookieSameSiteMode.STRICT.toString();

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ((ServletContextImpl) sce.getServletContext()).getDeployment().getDeploymentInfo()
                .addInitialHandlerChainWrapper(next -> exchange -> {
                    if (isHttps(exchange)) {
                        exchange.addResponseCommitListener(SessionCookieHardeningListener::hardenSessionCookie);
                    }
                    next.handleRequest(exchange);
                });
    }

    private static boolean isHttps(HttpServerExchange exchange) {
        if (exchange.isSecure()) {
            return true;
        }
        List<String> forwardedProto = exchange.getRequestHeaders("X-Forwarded-Proto");
        return forwardedProto != null && forwardedProto.stream()
                .anyMatch(proto -> proto.trim().regionMatches(true, 0, "https", 0, 5));
    }

    private static void hardenSessionCookie(HttpServerExchange exchange) {
        Cookie cookie = exchange.getResponseCookies().get(SESSION_COOKIE_NAME);
        if (cookie != null) {
            cookie.setSecure(true);
            cookie.setHttpOnly(true);
            cookie.setSameSiteMode(STRICT);
        }
    }
}
