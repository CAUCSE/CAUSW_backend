package net.causw.app.main.domain.user.auth.service.implementation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;

import net.causw.app.main.domain.user.auth.service.dto.OAuthAttributes;
import net.causw.app.main.shared.exception.BaseRunTimeV2Exception;
import net.causw.app.main.shared.exception.errorcode.AuthErrorCode;

@ExtendWith(MockitoExtension.class)
class OAuthAttributesResolverTest {

	private static final String ACCESS_TOKEN = "kakao-access-token";

	@InjectMocks
	private OAuthAttributesResolver oAuthAttributesResolver;

	@Mock
	private ClientRegistrationRepository clientRegistrationRepository;

	@Mock
	private JwtDecoderFactory<ClientRegistration> oidcIdTokenDecoderFactory;

	@BeforeEach
	void setUp() {
		ClientRegistration kakao = ClientRegistration.withRegistrationId("kakao")
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.clientId("kakao-client")
			.authorizationUri("https://auth.uri")
			.tokenUri("https://token.uri")
			.userInfoUri("https://userinfo.uri")
			.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
			.scope("name", "account_email")
			.userNameAttributeName("id")
			.build();
		given(clientRegistrationRepository.findByRegistrationId("kakao")).willReturn(kakao);
	}

	@Test
	@DisplayName("Kakao 응답이 정상이면 소셜 계정 속성을 반환한다")
	void givenValidKakaoResponse_whenResolveAttributes_thenReturnsAttributes() {
		OAuth2User oAuth2User = kakaoUser(Map.of(
			"id", 1234567890L,
			"kakao_account", Map.of("email", "user@test.com", "is_email_verified", true)));

		try (MockedConstruction<DefaultOAuth2UserService> mocked = mockConstruction(DefaultOAuth2UserService.class,
			(mock, context) -> when(mock.loadUser(any())).thenReturn(oAuth2User))) {
			OAuthAttributes result = oAuthAttributesResolver.resolveAttributes("kakao", ACCESS_TOKEN, null);

			assertThat(result.socialId()).isEqualTo("1234567890");
			assertThat(result.email()).isEqualTo("user@test.com");
		}
	}

	@Test
	@DisplayName("Kakao 계정 정보가 없으면 원래 오류 코드를 유지한다")
	void givenMissingKakaoAccount_whenResolveAttributes_thenKeepsSocialEmailRequired() {
		OAuth2User oAuth2User = kakaoUser(Map.of("id", 1234567890L));

		try (MockedConstruction<DefaultOAuth2UserService> mocked = mockConstruction(DefaultOAuth2UserService.class,
			(mock, context) -> when(mock.loadUser(any())).thenReturn(oAuth2User))) {
			assertThatThrownBy(() -> oAuthAttributesResolver.resolveAttributes("kakao", ACCESS_TOKEN, null))
				.isInstanceOf(BaseRunTimeV2Exception.class)
				.hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.SOCIAL_EMAIL_REQUIRED);
		}
	}

	@Test
	@DisplayName("Kakao 호출이 실패하면 유효하지 않은 토큰으로 처리한다")
	void givenKakaoRequestFailure_whenResolveAttributes_thenThrowsInvalidToken() {
		try (MockedConstruction<DefaultOAuth2UserService> mocked = mockConstruction(DefaultOAuth2UserService.class,
			(mock, context) -> when(mock.loadUser(any()))
				.thenThrow(new OAuth2AuthenticationException("invalid_user_info_response")))) {
			assertThatThrownBy(() -> oAuthAttributesResolver.resolveAttributes("kakao", ACCESS_TOKEN, null))
				.isInstanceOf(BaseRunTimeV2Exception.class)
				.hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.INVALID_TOKEN);
		}
	}

	private OAuth2User kakaoUser(Map<String, Object> attributes) {
		return new DefaultOAuth2User(Set.of(), attributes, "id");
	}
}
