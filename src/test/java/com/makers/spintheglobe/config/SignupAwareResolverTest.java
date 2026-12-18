package com.makers.spintheglobe.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SignupAwareResolverTest {

    private SignupAwareResolver resolver;

    @BeforeEach
    void setUp() {
        ClientRegistrationRepository clients = mock(ClientRegistrationRepository.class);
        when(clients.findByRegistrationId("zitadel")).thenReturn(ClientRegistration
                .withRegistrationId("zitadel")
                .clientId("client-id")
                .clientSecret("client-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "profile", "email")
                .authorizationUri("https://identity.example/authorize")
                .tokenUri("https://identity.example/token")
                .userInfoUri("https://identity.example/userinfo")
                .userNameAttributeName("sub")
                .clientName("Zitadel")
                .build());
        resolver = new SignupAwareResolver(clients);
    }

    @Test
    void signupParameterAddsCreatePrompt() {
        MockHttpServletRequest request = authorizationRequest();
        request.addParameter("signup", "true");

        OAuth2AuthorizationRequest result = resolver.resolve(request);

        assertThat(result).isNotNull();
        assertThat(result.getAdditionalParameters()).containsEntry("prompt", "create");
    }

    @Test
    void ordinaryLoginDoesNotAddPrompt() {
        OAuth2AuthorizationRequest result = resolver.resolve(authorizationRequest());

        assertThat(result).isNotNull();
        assertThat(result.getAdditionalParameters()).doesNotContainKey("prompt");
    }

    @Test
    void nonAuthorizationRequestIsLeftUnresolved() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/holidayPicker");
        request.addParameter("signup", "true");

        assertThat(resolver.resolve(request)).isNull();
    }

    @Test
    void explicitRegistrationResolutionAlsoAddsSignupPrompt() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("signup", "1");

        OAuth2AuthorizationRequest result = Objects.requireNonNull(resolver.resolve(request, "zitadel"));

        assertThat(result.getAdditionalParameters()).containsEntry("prompt", "create");
    }

    private static MockHttpServletRequest authorizationRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/zitadel");
        request.setServletPath("/oauth2/authorization/zitadel");
        return request;
    }
}