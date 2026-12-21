package org.jahia.modules.saml2.internal;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/**
 * The URL that starts the SAML login of a site: its connect endpoint, with the page to return to.
 * <p>
 * The connect endpoint keeps the return URL in the {@code redirect} cookie, and the callback sends the
 * browser there. So the entry URL carries a return URL only when the cookie can hold it and the login
 * can end there. Otherwise it carries none, and the callback uses the site's post-login path.
 */
final class SamlLoginEntryUrl {

    private static final String CONNECT_PATH = "/home.connect.saml";
    private static final int MAX_RETURN_URL_LENGTH = 2048;

    /** RFC 6265 cookie-octet: what Tomcat accepts in a cookie value. */
    private static final Pattern COOKIE_VALUE = Pattern.compile("[\\x21\\x23-\\x2B\\x2D-\\x3A\\x3C-\\x5B\\x5D-\\x7E]+");

    /** Paths that Shiro guards, from applicationcontext-security.xml of jahia-impl 8.2.3. */
    private static final String[] SHIRO_GUARDED_TREES = {"/tools", "/modules/tools", "/cms/serverstats", "/cms/text-extract"};
    private static final String[] SHIRO_GUARDED_SUFFIXES = {".raw", ".raw.ajax"};

    private SamlLoginEntryUrl() {
    }

    /**
     * The connect URL of the site, such as {@code /dx/home.connect.saml?siteKey=digitall&redirect=%2Fdx%2Fsites%2Fdigitall%2Fhome.html}.
     *
     * @param contextPath the context path of the request, empty at the root
     * @param siteKey     the site whose SAML settings sign the user in
     * @param returnUrl   the page to return to, a path that starts with the context path, or {@code null}
     */
    static String build(String contextPath, String siteKey, String returnUrl) {
        String context = contextPath == null ? "" : contextPath;
        StringBuilder url = new StringBuilder(context).append(CONNECT_PATH)
                .append("?siteKey=").append(URLEncoder.encode(siteKey, StandardCharsets.UTF_8));
        if (isKeptReturnUrl(returnUrl, context)) {
            url.append("&redirect=").append(URLEncoder.encode(returnUrl, StandardCharsets.UTF_8));
        }
        return url.toString();
    }

    /**
     * Whether the entry URL carries this return URL: a path of this server under the context path, that the
     * {@code redirect} cookie can hold, that is not a SAML endpoint (a loop), and that Shiro does not guard.
     * A SAML login that ends on a Shiro-guarded path fails with an invalid session.
     */
    static boolean isKeptReturnUrl(String returnUrl, String contextPath) {
        if (returnUrl == null || returnUrl.length() > MAX_RETURN_URL_LENGTH || !returnUrl.startsWith(contextPath + "/")
                || returnUrl.startsWith("//") || !COOKIE_VALUE.matcher(returnUrl).matches()) {
            return false;
        }
        String path = applicationPath(returnUrl, contextPath);
        return path != null && !path.endsWith(".saml") && !isShiroGuarded(path);
    }

    /**
     * The path as the container resolves it, without the context path, in lower case: decoded, with empty
     * segments and path parameters removed. {@code null} when it has a scheme, a host or a dot segment.
     */
    private static String applicationPath(String returnUrl, String contextPath) {
        URI uri;
        try {
            uri = new URI(returnUrl);
        } catch (URISyntaxException e) {
            return null;
        }
        if (uri.getScheme() != null || uri.getRawAuthority() != null || uri.getPath() == null) {
            return null;
        }
        StringJoiner path = new StringJoiner("/", "/", "");
        for (String segment : uri.getPath().substring(contextPath.length()).split("/")) {
            int parameters = segment.indexOf(';');
            String name = parameters < 0 ? segment : segment.substring(0, parameters);
            if (".".equals(name) || "..".equals(name)) {
                return null;
            }
            if (!name.isEmpty()) {
                path.add(name);
            }
        }
        return path.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean isShiroGuarded(String path) {
        for (String tree : SHIRO_GUARDED_TREES) {
            if (path.equals(tree) || path.startsWith(tree + "/")) {
                return true;
            }
        }
        for (String suffix : SHIRO_GUARDED_SUFFIXES) {
            if (path.endsWith(suffix)) {
                return true;
            }
        }
        return path.startsWith("/modules/") && path.endsWith(".jsp");
    }
}
