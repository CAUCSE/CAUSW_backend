package net.causw.app.main.domain.user.auth.service.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

import net.causw.app.main.domain.user.account.enums.user.SocialType;
import net.causw.app.main.shared.exception.BaseRunTimeV2Exception;
import net.causw.app.main.shared.exception.errorcode.AuthErrorCode;

class OAuthAttributesTest {

	private static final String EMAIL = "user@test.com";

	@Nested
	@DisplayName("Google 응답 변환")
	class Google {

		@Test
		@DisplayName("정상 응답이면 모든 속성을 변환한다")
		void givenValidResponse_whenOf_thenMapsAttributes() {
			Map<String, Object> response = response();

			OAuthAttributes result = convert(response);

			assertThat(result.socialType()).isEqualTo(SocialType.GOOGLE);
			assertThat(result.socialId()).isEqualTo("google-id");
			assertThat(result.name()).isEqualTo("홍길동");
			assertThat(result.email()).isEqualTo(EMAIL);
			assertThat(result.isEmailVerified()).isTrue();
			assertThat(result.nameAttributeKey()).isEqualTo("sub");
			assertThat(result.attributes()).isEqualTo(response);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTextIdentifiers")
		@DisplayName("식별자가 없거나 문자열이 아니면 식별자 오류로 처리한다")
		void givenInvalidIdentifier_whenOf_thenThrowsInvalidSocialIdentifier(Object identifier) {
			Map<String, Object> response = response();
			response.put("sub", identifier);

			assertErrorCode(() -> convert(response), AuthErrorCode.INVALID_SOCIAL_IDENTIFIER);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#nonBooleanValues")
		@DisplayName("이메일 인증 여부가 없거나 boolean이 아니면 미인증으로 처리한다")
		void givenNonBooleanVerified_whenOf_thenReturnsUnverified(Object verified) {
			Map<String, Object> response = response();
			response.put("email_verified", verified);

			assertThat(convert(response).isEmailVerified()).isFalse();
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTexts")
		@DisplayName("이름을 사용할 수 없으면 이메일로 대체한다")
		void givenInvalidName_whenOf_thenUsesEmail(Object name) {
			Map<String, Object> response = response();
			response.put("name", name);

			assertThat(convert(response).name()).isEqualTo(EMAIL);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTexts")
		@DisplayName("이메일을 사용할 수 없으면 null로 변환한다")
		void givenInvalidEmail_whenOf_thenReturnsNullEmail(Object email) {
			Map<String, Object> response = response();
			response.put("email", email);

			assertThat(convert(response).email()).isNull();
		}

		private Map<String, Object> response() {
			Map<String, Object> response = new HashMap<>();
			response.put("sub", "google-id");
			response.put("name", "홍길동");
			response.put("email", EMAIL);
			response.put("email_verified", true);
			return response;
		}

		private OAuthAttributes convert(Map<String, Object> response) {
			return OAuthAttributes.of("google", "sub", response);
		}
	}

	@Nested
	@DisplayName("Kakao 응답 변환")
	class Kakao {

		@Test
		@DisplayName("정상 응답이면 중첩된 계정 정보를 변환한다")
		void givenValidResponse_whenOf_thenMapsNestedAccount() {
			Map<String, Object> response = response(account());

			OAuthAttributes result = convert(response);

			assertThat(result.socialType()).isEqualTo(SocialType.KAKAO);
			assertThat(result.socialId()).isEqualTo("1234567890");
			assertThat(result.name()).isEqualTo("홍길동");
			assertThat(result.email()).isEqualTo(EMAIL);
			assertThat(result.isEmailVerified()).isTrue();
			assertThat(result.nameAttributeKey()).isEqualTo("id");
			assertThat(result.attributes()).isEqualTo(response);
		}

		@ParameterizedTest
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#validKakaoIdentifiers")
		@DisplayName("식별자가 정수나 문자열이면 문자열로 변환한다")
		void givenIntegralOrTextIdentifier_whenOf_thenReturnsTextIdentifier(Object identifier) {
			Map<String, Object> response = response(account());
			response.put("id", identifier);

			assertThat(convert(response).socialId()).isEqualTo("1234567890");
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidKakaoIdentifiers")
		@DisplayName("식별자가 없거나 허용하지 않는 타입이면 식별자 오류로 처리한다")
		void givenInvalidIdentifier_whenOf_thenThrowsInvalidSocialIdentifier(Object identifier) {
			Map<String, Object> response = response(account());
			response.put("id", identifier);

			assertErrorCode(() -> convert(response), AuthErrorCode.INVALID_SOCIAL_IDENTIFIER);
		}

		@Test
		@DisplayName("계정 정보 항목이 없으면 이메일 확인 불가 오류로 처리한다")
		void givenMissingAccount_whenOf_thenThrowsSocialEmailRequired() {
			assertErrorCode(() -> convert(Map.of("id", 1234567890L)), AuthErrorCode.SOCIAL_EMAIL_REQUIRED);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#nonObjectValues")
		@DisplayName("계정 정보가 객체가 아니면 이메일 확인 불가 오류로 처리한다")
		void givenNonObjectAccount_whenOf_thenThrowsSocialEmailRequired(Object account) {
			assertErrorCode(() -> convert(response(account)), AuthErrorCode.SOCIAL_EMAIL_REQUIRED);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#nonBooleanValues")
		@DisplayName("이메일 인증 여부가 없거나 boolean이 아니면 미인증으로 처리한다")
		void givenNonBooleanVerified_whenOf_thenReturnsUnverified(Object verified) {
			Map<String, Object> account = account();
			account.put("is_email_verified", verified);

			assertThat(convert(response(account)).isEmailVerified()).isFalse();
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTexts")
		@DisplayName("이름을 사용할 수 없으면 이메일로 대체한다")
		void givenInvalidName_whenOf_thenUsesEmail(Object name) {
			Map<String, Object> account = account();
			account.put("name", name);

			assertThat(convert(response(account)).name()).isEqualTo(EMAIL);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTexts")
		@DisplayName("이메일을 사용할 수 없으면 null로 변환한다")
		void givenInvalidEmail_whenOf_thenReturnsNullEmail(Object email) {
			Map<String, Object> account = account();
			account.put("email", email);

			assertThat(convert(response(account)).email()).isNull();
		}

		private Map<String, Object> account() {
			Map<String, Object> account = new HashMap<>();
			account.put("name", "홍길동");
			account.put("email", EMAIL);
			account.put("is_email_verified", true);
			return account;
		}

		private Map<String, Object> response(Object account) {
			Map<String, Object> response = new HashMap<>();
			response.put("id", 1234567890L);
			response.put("kakao_account", account);
			return response;
		}

		private OAuthAttributes convert(Map<String, Object> response) {
			return OAuthAttributes.of("kakao", "id", response);
		}
	}

	@Nested
	@DisplayName("Apple 응답 변환")
	class Apple {

		@Test
		@DisplayName("정상 응답이면 모든 속성을 변환한다")
		void givenValidResponse_whenOf_thenMapsAttributes() {
			OAuthAttributes result = convert(response());

			assertThat(result.socialType()).isEqualTo(SocialType.APPLE);
			assertThat(result.socialId()).isEqualTo("apple-id");
			assertThat(result.name()).isEqualTo("홍길동");
			assertThat(result.email()).isEqualTo(EMAIL);
			assertThat(result.isEmailVerified()).isTrue();
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTextIdentifiers")
		@DisplayName("식별자가 없거나 문자열이 아니면 식별자 오류로 처리한다")
		void givenInvalidIdentifier_whenOf_thenThrowsInvalidSocialIdentifier(Object identifier) {
			Map<String, Object> response = response();
			response.put("sub", identifier);

			assertErrorCode(() -> convert(response), AuthErrorCode.INVALID_SOCIAL_IDENTIFIER);
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTextIdentifiers")
		@DisplayName("지정한 식별자를 사용할 수 없으면 sub를 사용한다")
		void givenInvalidPrimaryIdentifier_whenOf_thenUsesSub(Object identifier) {
			Map<String, Object> response = response();
			response.put("user_id", identifier);

			assertThat(OAuthAttributes.of("apple", "user_id", response).socialId()).isEqualTo("apple-id");
		}

		@Test
		@DisplayName("이메일 인증 여부가 문자열 true이면 인증으로 처리한다")
		void givenTextTrueVerified_whenOf_thenReturnsVerified() {
			Map<String, Object> response = response();
			response.put("email_verified", "true");

			assertThat(convert(response).isEmailVerified()).isTrue();
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#unverifiedAppleValues")
		@DisplayName("이메일 인증 여부가 없거나 true로 해석되지 않으면 미인증으로 처리한다")
		void givenUnverifiedValue_whenOf_thenReturnsUnverified(Object verified) {
			Map<String, Object> response = response();
			response.put("email_verified", verified);

			assertThat(convert(response).isEmailVerified()).isFalse();
		}

		@ParameterizedTest
		@NullSource
		@MethodSource("net.causw.app.main.domain.user.auth.service.dto.OAuthAttributesTest#invalidTexts")
		@DisplayName("이름을 사용할 수 없으면 이메일로 대체한다")
		void givenInvalidName_whenOf_thenUsesEmail(Object name) {
			Map<String, Object> response = response();
			response.put("name", name);

			assertThat(convert(response).name()).isEqualTo(EMAIL);
		}

		private Map<String, Object> response() {
			Map<String, Object> response = new HashMap<>();
			response.put("sub", "apple-id");
			response.put("name", "홍길동");
			response.put("email", EMAIL);
			response.put("email_verified", true);
			return response;
		}

		private OAuthAttributes convert(Map<String, Object> response) {
			return OAuthAttributes.of("apple", "sub", response);
		}
	}

	private static void assertErrorCode(Runnable conversion, AuthErrorCode errorCode) {
		assertThatThrownBy(conversion::run)
			.isInstanceOf(BaseRunTimeV2Exception.class)
			.hasFieldOrPropertyWithValue("errorCode", errorCode);
	}

	static Stream<Object> invalidTexts() {
		return Stream.of("", " ", 123, List.of("value"), Map.of("key", "value"));
	}

	static Stream<Object> invalidTextIdentifiers() {
		return Stream.of("", " ", 123L, true, List.of("id"), Map.of("id", "value"));
	}

	static Stream<Object> validKakaoIdentifiers() {
		return Stream.of("1234567890", 1234567890, 1234567890L, new BigInteger("1234567890"));
	}

	static Stream<Object> invalidKakaoIdentifiers() {
		return Stream.of("", " ", 1.5, true, List.of(1L), Map.of("id", 1L));
	}

	static Stream<Object> nonObjectValues() {
		return Stream.of("account", 1, true, List.of("account"));
	}

	static Stream<Object> nonBooleanValues() {
		return Stream.of("true", "false", 1, List.of(true), Map.of("value", true));
	}

	static Stream<Object> unverifiedAppleValues() {
		return Stream.of(false, "false", "yes", "", 1, List.of(true), new StringBuilder("true"));
	}
}
