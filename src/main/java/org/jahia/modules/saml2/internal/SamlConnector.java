package org.jahia.modules.saml2.internal;

import org.apache.commons.lang.StringUtils;
import org.jahia.modules.jahiaauth.service.ConnectorConfig;
import org.jahia.modules.jahiaauth.service.ConnectorPropertyInfo;
import org.jahia.modules.jahiaauth.service.ConnectorService;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.saml.profile.SAML2Profile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component(service = ConnectorService.class, immediate = true, property = "connectorServiceName=Saml")
public class SamlConnector implements ConnectorService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SamlConnector.class);

    @Reference
    private SAML2Util util;

    @Override
    public List<ConnectorPropertyInfo> getAvailableProperties() {
        LOGGER.debug("Get available properties");
        List<ConnectorPropertyInfo> array = new ArrayList<>();
        array.add(new ConnectorPropertyInfo("login", "string"));
        new CommonProfileDefinition<SAML2Profile>().getPrimaryAttributes().forEach(s -> array.add(new ConnectorPropertyInfo(s, s.equals(CommonProfileDefinition.EMAIL) ? "email" : "string")));
        return array;
    }

    public void validateSettings(ConnectorConfig settings) throws IOException {
        LOGGER.debug("Validating settings for Saml connector");
        util.validateSettings(settings);
        util.resetClient(settings.getSiteKey());
    }

    /**
     * The connect URL of the site, which starts the SAML login. Empty when the site has no identity provider
     * metadata. The return URL is dropped when the login cannot end there: see {@link SamlLoginEntryUrl}.
     */
    @Override
    public Optional<String> getLoginEntryUrl(ConnectorConfig config, HttpServletRequest request, String returnUrl) {
        if (config == null || StringUtils.isBlank(config.getSiteKey())
                || StringUtils.isBlank(config.getProperty(SAML2Constants.IDENTITY_PROVIDER_METADATA))) {
            return Optional.empty();
        }
        return Optional.of(SamlLoginEntryUrl.build(request.getContextPath(), config.getSiteKey(), returnUrl));
    }
}
