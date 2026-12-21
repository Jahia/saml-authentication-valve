package org.jahia.modules.saml2.internal;

import org.junit.Test;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RedirectCookieTest {

    private final List<String> headers = new ArrayList<>();
    private final List<Cookie> cookies = new ArrayList<>();

    @Test
    public void writesASameSiteNoneCookieOverHttps() {
        RedirectCookie.write(request("/dx", true, Collections.emptyMap()), response(), "/dx/sites/digitall/home.html?tab=2");
        assertEquals(Collections.singletonList("redirect=/dx/sites/digitall/home.html?tab=2; Path=/dx; Secure; HttpOnly; SameSite=None"), headers);
        assertTrue(cookies.isEmpty());
    }

    @Test
    public void writesASameSiteNoneCookieBehindATlsProxy() {
        RedirectCookie.write(request("", false, Collections.singletonMap("X-Forwarded-Proto", "https, http")), response(), "/home.html");
        assertEquals(Collections.singletonList("redirect=/home.html; Path=/; Secure; HttpOnly; SameSite=None"), headers);
    }

    @Test
    public void keepsTheContainerCookieOverHttp() {
        RedirectCookie.write(request("/dx", false, Collections.singletonMap("X-Forwarded-Proto", "http")), response(), "/dx/home.html");
        assertTrue(headers.isEmpty());
        assertEquals(1, cookies.size());
        Cookie cookie = cookies.get(0);
        assertEquals("redirect", cookie.getName());
        assertEquals("/dx/home.html", cookie.getValue());
        assertEquals("/dx", cookie.getPath());
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
    }

    @Test
    public void neverWritesAValueThatWouldAddAnAttribute() {
        RedirectCookie.write(request("", true, Collections.emptyMap()), response(), "/home.html; Domain=evil.example");
        assertTrue(headers.isEmpty());
        assertEquals(1, cookies.size());
    }

    private static HttpServletRequest request(String contextPath, boolean secure, Map<String, String> headers) {
        return (HttpServletRequest) Proxy.newProxyInstance(RedirectCookieTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getContextPath":
                            return contextPath;
                        case "isSecure":
                            return secure;
                        case "getHeader":
                            return headers.get((String) args[0]);
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    private HttpServletResponse response() {
        return (HttpServletResponse) Proxy.newProxyInstance(RedirectCookieTest.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class}, (proxy, method, args) -> {
                    if ("addHeader".equals(method.getName()) && "Set-Cookie".equals(args[0])) {
                        headers.add((String) args[1]);
                        return null;
                    }
                    if ("addCookie".equals(method.getName())) {
                        cookies.add((Cookie) args[0]);
                        return null;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
