package org.jahia.modules.saml2.internal;

import org.apache.commons.lang.StringUtils;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.regex.Pattern;

/**
 * The {@code redirect} cookie: the page to return to once the identity provider signs the user in.
 * <p>
 * The identity provider returns with a POST from its own site. A browser sends a cookie on that POST only when
 * the cookie is {@code SameSite=None}, and it treats a cookie with no {@code SameSite} as {@code Lax}. So over
 * HTTPS the cookie is written {@code SameSite=None; Secure}. Over HTTP a browser refuses {@code SameSite=None},
 * so the cookie keeps the container's defaults there.
 */
final class RedirectCookie {

    /** RFC 6265 cookie-octet: what Tomcat accepts in a cookie value. */
    private static final Pattern COOKIE_VALUE = Pattern.compile("[\\x21\\x23-\\x2B\\x2D-\\x3A\\x3C-\\x5B\\x5D-\\x7E]*");

    private RedirectCookie() {
    }

    static void write(HttpServletRequest request, HttpServletResponse response, String target) {
        String path = StringUtils.defaultIfEmpty(request.getContextPath(), "/");
        if (isHttps(request) && COOKIE_VALUE.matcher(target).matches()) {
            // javax.servlet.http.Cookie has no SameSite attribute
            response.addHeader("Set-Cookie", SAML2Constants.REDIRECT + "=" + target + "; Path=" + path + "; Secure; HttpOnly; SameSite=None");
            return;
        }
        Cookie cookie = new Cookie(SAML2Constants.REDIRECT, target);
        cookie.setPath(path);
        cookie.setSecure(request.isSecure());
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }

    /**
     * HTTPS as the browser sees it, also when TLS ends at a proxy. A forged {@code X-Forwarded-Proto} only marks
     * the cookie Secure on an HTTP connection, where the browser of the forger drops it.
     */
    private static boolean isHttps(HttpServletRequest request) {
        if (request.isSecure()) {
            return true;
        }
        // chained proxies append theirs: the first entry is the scheme the browser used
        String clientScheme = StringUtils.substringBefore(request.getHeader("X-Forwarded-Proto"), ",");
        return "https".equalsIgnoreCase(StringUtils.trim(clientScheme));
    }
}
