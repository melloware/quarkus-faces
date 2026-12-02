package org.primefaces.showcase.util;

import io.quarkus.arc.profile.UnlessBuildProfile;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.Router;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Makes sure the {@code JSESSIONID} cookie has {@code SameSite=Strict}, {@code Secure} and {@code HttpOnly}.
 * {@code HttpOnly} is also set by {@code web.xml}; it is enforced here as well so the three flags are guaranteed in
 * one place.
 * <p>
 * Neither standard mechanism reaches the servlet session cookie on Quarkus: {@code quarkus.http.same-site-cookie}
 * only applies to cookies added through the Vert.x cookie API, while Undertow writes {@code JSESSIONID} as a raw
 * {@code Set-Cookie} header; and the Undertow fork ignores the {@code SameSite} attribute of
 * {@code SessionCookieConfig} (and the matching {@code web.xml} {@code <attribute>}). So the header is rewritten
 * just before the response headers are sent.
 * <p>
 * Not active in dev mode, so the session works on plain HTTP hosts other than {@code localhost}.
 */
@ApplicationScoped
@UnlessBuildProfile("dev")
public class SessionCookieHardening {

    private static final String SESSION_COOKIE_PREFIX = "JSESSIONID=";

    void init(@Observes Router router) {
        // runs before the Undertow route so the hook is registered on every request
        router.route().order(Integer.MIN_VALUE).handler(ctx -> {
            ctx.addHeadersEndHandler(v -> harden(ctx.response().headers()));
            ctx.next();
        });
    }

    static void harden(MultiMap headers) {
        List<String> cookies = headers.getAll(HttpHeaders.SET_COOKIE);
        if (cookies.stream().noneMatch(c -> c.startsWith(SESSION_COOKIE_PREFIX))) {
            return;
        }
        List<String> fixed = new ArrayList<>(cookies.size());
        for (String cookie : cookies) {
            if (cookie.startsWith(SESSION_COOKIE_PREFIX)) {
                String lower = cookie.toLowerCase(Locale.ROOT);
                if (!lower.contains("samesite=")) {
                    cookie += "; SameSite=Strict";
                }
                if (!lower.contains("; secure")) {
                    cookie += "; Secure";
                }
                if (!lower.contains("; httponly")) {
                    cookie += "; HttpOnly";
                }
            }
            fixed.add(cookie);
        }
        headers.remove(HttpHeaders.SET_COOKIE);
        fixed.forEach(cookie -> headers.add(HttpHeaders.SET_COOKIE, cookie));
    }
}
