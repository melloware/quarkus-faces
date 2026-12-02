package org.primefaces.showcase.util;

import io.quarkus.runtime.LaunchMode;
import io.undertow.server.handlers.CookieSameSiteMode;
import io.undertow.server.handlers.SameSiteCookieHandler;
import io.undertow.servlet.spec.ServletContextImpl;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.annotation.WebListener;

/**
 * Makes sure the {@code JSESSIONID} cookie has {@code SameSite=Strict}, {@code Secure} and {@code HttpOnly}.
 * <p>
 * {@code quarkus.http.same-site-cookie} doesn't reach the servlet session cookie (it only applies to cookies added
 * through the Vert.x cookie API), and the Quarkus Undertow fork ignores the {@code SameSite} attribute of
 * {@code SessionCookieConfig} (and the matching {@code web.xml} {@code <attribute>}). So SameSite is set by Undertow's
 * {@link SameSiteCookieHandler}, added to the handler chain here: listeners run before the deployment builds its
 * initial handler chain. {@code Secure} and {@code HttpOnly} are set on the session cookie config, which overrides
 * {@code web.xml}.
 * <p>
 * Not active in dev mode, so the session works on plain HTTP hosts other than {@code localhost}.
 */
@WebListener
public class SessionCookieHardeningListener implements ServletContextListener {

    private static final String SESSION_COOKIE_NAME = "JSESSIONID";

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        if (LaunchMode.current() == LaunchMode.DEVELOPMENT) {
            return;
        }

        SessionCookieConfig cookieConfig = sce.getServletContext().getSessionCookieConfig();
        cookieConfig.setSecure(true);
        cookieConfig.setHttpOnly(true);

        ((ServletContextImpl) sce.getServletContext()).getDeployment().getDeploymentInfo()
                .addInitialHandlerChainWrapper(handler -> new SameSiteCookieHandler(handler,
                        CookieSameSiteMode.STRICT.toString(), SESSION_COOKIE_NAME));
    }
}
