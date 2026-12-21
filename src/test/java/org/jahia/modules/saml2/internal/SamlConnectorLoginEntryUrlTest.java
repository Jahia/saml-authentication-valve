package org.jahia.modules.saml2.internal;

import org.jahia.modules.jahiaauth.service.ConnectorConfig;
import org.jahia.modules.jahiaauth.service.Settings;
import org.junit.Test;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SamlConnectorLoginEntryUrlTest {

    private final SamlConnector connector = new SamlConnector();

    @Test
    public void givesTheConnectUrlOfTheSiteAtTheRoot() {
        assertEquals(Optional.of("/home.connect.saml?siteKey=digitall"),
                connector.getLoginEntryUrl(config("digitall"), request(""), null));
    }

    @Test
    public void givesTheConnectUrlUnderTheContextPath() {
        assertEquals(Optional.of("/dx/home.connect.saml?siteKey=digitall"),
                connector.getLoginEntryUrl(config("digitall"), request("/dx"), null));
    }

    @Test
    public void carriesASafeReturnUrlAtTheRoot() {
        assertEquals(Optional.of("/home.connect.saml?siteKey=digitall&redirect=%2Fsites%2Fdigitall%2Fhome%2Fnews.html%3Ftab%3D2"),
                connector.getLoginEntryUrl(config("digitall"), request(""), "/sites/digitall/home/news.html?tab=2"));
    }

    @Test
    public void carriesASafeReturnUrlUnderTheContextPath() {
        assertEquals(Optional.of("/dx/home.connect.saml?siteKey=digitall&redirect=%2Fdx%2Fsites%2Fdigitall%2Fhome%2Fnews.html"),
                connector.getLoginEntryUrl(config("digitall"), request("/dx"), "/dx/sites/digitall/home/news.html"));
    }

    @Test
    public void dropsAnUnsafeReturnUrl() {
        String[] unsafe = {
                "https://evil.example/", "//evil.example/", "/\\evil.example/", "javascript:alert(1)",
                "/sites/digitall/home.html", "/dxother/home.html", "/dx", "/dx/../evil", "/dx/%2e%2e/evil", "/dx/a/./b",
                "/dx/a b.html", "/dx/a\tb.html", "/dx/home.html?q=\"x\"", "/dx/é.html"
        };
        for (String returnUrl : unsafe) {
            assertEquals(returnUrl, Optional.of("/dx/home.connect.saml?siteKey=digitall"),
                    connector.getLoginEntryUrl(config("digitall"), request("/dx"), returnUrl));
        }
    }

    @Test
    public void dropsAReturnUrlTheRedirectCookieCannotHold() {
        for (String returnUrl : new String[]{"/dx/list.html?ids=1,2", "/dx/home.html;jsessionid=1", longPath("/dx/", 2049)}) {
            assertEquals(returnUrl, Optional.of("/dx/home.connect.saml?siteKey=digitall"),
                    connector.getLoginEntryUrl(config("digitall"), request("/dx"), returnUrl));
        }
    }

    @Test
    public void dropsAReturnUrlThatShiroGuards() {
        String[] guarded = {
                "/dx/tools", "/dx/tools/", "/dx/tools/index.jsp", "/dx/modules/tools/x", "/dx/modules/news/configs/a.jsp",
                "/dx/modules/news/x.jsp", "/dx/sites/digitall/home.raw", "/dx/sites/digitall/home.raw.ajax?x=1",
                "/dx/cms/serverStats", "/dx/cms/serverStats/x", "/dx/cms/text-extract", "/dx//tools/", "/dx/%74ools/",
                "/dx/TOOLS/", "/dx/tools;x=1/"
        };
        for (String returnUrl : guarded) {
            assertEquals(returnUrl, Optional.of("/dx/home.connect.saml?siteKey=digitall"),
                    connector.getLoginEntryUrl(config("digitall"), request("/dx"), returnUrl));
        }
    }

    @Test
    public void keepsAReturnUrlThatOnlyLooksLikeAGuardedOne() {
        for (String returnUrl : new String[]{"/dx/toolsbox.html", "/dx/sites/digitall/tools/page.html", "/dx/sites/a.jsp", "/dx/cms/serverStatsPage"}) {
            assertTrue(returnUrl, SamlLoginEntryUrl.isKeptReturnUrl(returnUrl, "/dx"));
        }
    }

    @Test
    public void dropsAReturnUrlToASamlEndpoint() {
        assertEquals(Optional.of("/dx/home.connect.saml?siteKey=digitall"),
                connector.getLoginEntryUrl(config("digitall"), request("/dx"), "/dx/home.connect.saml?siteKey=digitall"));
    }

    @Test
    public void encodesTheSiteKey() {
        assertEquals(Optional.of("/home.connect.saml?siteKey=a%26b"),
                connector.getLoginEntryUrl(config("a&b"), request(""), null));
    }

    @Test
    public void givesNothingForAnUnknownSite() {
        assertFalse(connector.getLoginEntryUrl(config(null), request("/dx"), "/dx/home.html").isPresent());
        assertFalse(connector.getLoginEntryUrl(null, request("/dx"), "/dx/home.html").isPresent());
    }

    @Test
    public void givesNothingForASiteWithNoIdentityProvider() {
        Settings settings = new Settings();
        settings.setSiteKey("digitall");
        settings.getProperties().put("Saml.enabled", "true");
        assertFalse(connector.getLoginEntryUrl(new ConnectorConfig(settings, "Saml"), request(""), null).isPresent());
    }

    private static ConnectorConfig config(String siteKey) {
        Settings settings = new Settings();
        if (siteKey != null) {
            settings.setSiteKey(siteKey);
        }
        settings.getProperties().put("Saml.enabled", "true");
        settings.getProperties().put("Saml." + SAML2Constants.IDENTITY_PROVIDER_METADATA, "PG1kOkVudGl0eURlc2NyaXB0b3IvPg==");
        return new ConnectorConfig(settings, "Saml");
    }

    private static String longPath(String prefix, int length) {
        StringBuilder path = new StringBuilder(prefix);
        while (path.length() < length) {
            path.append('a');
        }
        return path.toString();
    }

    private static HttpServletRequest request(String contextPath) {
        return (HttpServletRequest) Proxy.newProxyInstance(SamlConnectorLoginEntryUrlTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class}, (proxy, method, args) -> {
                    if ("getContextPath".equals(method.getName())) {
                        return contextPath;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
