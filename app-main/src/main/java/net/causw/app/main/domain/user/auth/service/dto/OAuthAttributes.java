package net.causw.app.main.domain.user.auth.service.dto;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

import net.causw.app.main.domain.user.account.enums.user.SocialType;
import net.causw.app.main.shared.exception.errorcode.AuthErrorCode;

import lombok.Builder;

@Builder
public record OAuthAttributes(
	Map<String, Object> attributes,
	String nameAttributeKey,
	String name,
	String email,
	SocialType socialType,
	String socialId,
	boolean isEmailVerified) {
	public static OAuthAttributes of(String registrationId, String userNameAttributeName,
		Map<String, Object> attributes) {
		SocialType socialType = SocialType.from(registrationId);

		return switch (socialType) {
			case GOOGLE -> ofGoogle(userNameAttributeName, attributes);
			case APPLE -> ofApple(userNameAttributeName, attributes);
			case KAKAO -> ofKakao(userNameAttributeName, attributes);
		};
	}

	private static OAuthAttributes ofGoogle(String userNameAttributeName, Map<String, Object> attributes) {
		String email = getString(attributes, "email");

		return OAuthAttributes.builder()
			.name(resolveName(attributes, email))
			.email(email)
			.attributes(attributes)
			.nameAttributeKey(userNameAttributeName)
			.socialType(SocialType.GOOGLE)
			.socialId(requireSocialId(getString(attributes, userNameAttributeName)))
			.isEmailVerified(Boolean.TRUE.equals(attributes.get("email_verified")))
			.build();
	}

	private static OAuthAttributes ofKakao(String userNameAttributeName, Map<String, Object> attributes) {
		String socialId = requireSocialId(getKakaoId(attributes, userNameAttributeName));
		Map<String, Object> kakaoAccount = getKakaoAccount(attributes);
		String email = getString(kakaoAccount, "email");

		return OAuthAttributes.builder()
			.name(resolveName(kakaoAccount, email))
			.email(email)
			.attributes(attributes)
			.nameAttributeKey(userNameAttributeName)
			.socialType(SocialType.KAKAO)
			.socialId(socialId)
			.isEmailVerified(Boolean.TRUE.equals(kakaoAccount.get("is_email_verified")))
			.build();
	}

	private static OAuthAttributes ofApple(String userNameAttributeName, Map<String, Object> attributes) {
		String socialId = getString(attributes, userNameAttributeName);
		if (socialId == null) {
			socialId = getString(attributes, "sub");
		}
		String email = getString(attributes, "email");

		return OAuthAttributes.builder()
			.name(resolveName(attributes, email))
			.email(email)
			.attributes(attributes)
			.nameAttributeKey(userNameAttributeName)
			.socialType(SocialType.APPLE)
			.socialId(requireSocialId(socialId))
			.isEmailVerified(isAppleEmailVerified(attributes.get("email_verified")))
			.build();
	}

	// Apple은 인증 여부를 boolean 또는 문자열로 전달한다.
	private static boolean isAppleEmailVerified(Object value) {
		return Boolean.TRUE.equals(value) || value instanceof String text && Boolean.parseBoolean(text);
	}

	private static String requireSocialId(String socialId) {
		if (socialId == null) {
			throw AuthErrorCode.INVALID_SOCIAL_IDENTIFIER.toBaseException();
		}
		return socialId;
	}

	// Kakao 회원번호는 정수로 내려온다.
	private static String getKakaoId(Map<String, Object> attributes, String key) {
		Object value = attributes.get(key);
		if (value instanceof Long || value instanceof Integer || value instanceof BigInteger) {
			return value.toString();
		}
		return getString(attributes, key);
	}

	private static Map<String, Object> getKakaoAccount(Map<String, Object> attributes) {
		if (!(attributes.get("kakao_account") instanceof Map<?, ?> account)) {
			throw AuthErrorCode.SOCIAL_EMAIL_REQUIRED.toBaseException();
		}

		Map<String, Object> result = new HashMap<>();
		account.forEach((key, value) -> result.put(String.valueOf(key), value));
		return result;
	}

	// 가입 완료 전까지 쓰는 임시 이름이라, 이름이 없으면 이메일로 대신한다.
	private static String resolveName(Map<String, Object> attributes, String email) {
		String name = getString(attributes, "name");
		return name != null ? name : email;
	}

	private static String getString(Map<String, Object> attributes, String key) {
		return attributes.get(key) instanceof String text && !text.isBlank() ? text : null;
	}
}
