package net.causw.app.main.domain.user.account.service.implementation;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import net.causw.app.main.domain.user.account.entity.user.SocialAccount;
import net.causw.app.main.domain.user.account.entity.user.User;
import net.causw.app.main.domain.user.account.enums.user.UserState;
import net.causw.app.main.domain.user.account.repository.user.SocialAccountRepository;
import net.causw.app.main.domain.user.auth.service.dto.OAuthAttributes;
import net.causw.app.main.shared.exception.errorcode.AuthErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 소셜 계정 연동 공통 정책을 적용하는 컴포넌트입니다.
 * <p>
 * OAuth 연동 플로우({@link net.causw.app.main.domain.user.auth.service.CustomOAuth2UserService})와
 * Native 연동 플로우({@link net.causw.app.main.domain.user.account.service.SocialLinkService}) 양쪽에서
 * 공통으로 사용합니다.
 */
@Component
@RequiredArgsConstructor
public class SocialAccountLinker {

	private final UserReader userReader;
	private final UserValidator userValidator;
	private final SocialAccountWriter socialAccountWriter;
	private final SocialAccountRepository socialAccountRepository;

	/**
	 * 소셜 계정을 현재 사용자에게 연결합니다.
	 * <ul>
	 *   <li>SocialAccount 없음 + 현재 유저에 동일 provider 없음 → 신규 생성 후 연결</li>
	 *   <li>SocialAccount 있음 + 다른 GUEST 유저에 연결됨 → 현재 유저로 재연결</li>
	 *   <li>SocialAccount 있음 + GUEST가 아닌 다른 유저에 연결됨 → 관리자 문의 에러</li>
	 * </ul>
	 *
	 * @param userId     연동할 사용자의 고유 식별자 (PK)
	 * @param attributes 소셜 provider에서 추출한 표준 속성 (socialType/socialId/email 포함)
	 * @throws net.causw.app.main.shared.exception.BaseRunTimeV2Exception
	 * [INVALID_REGISTRATION_STATUS] ACTIVE 상태가 아닌 유저가 요청한 경우,
	 * [ALREADY_LINKED_SOCIAL_PROVIDER] 현재 유저에 동일 provider가 이미 연동된 경우,
	 * [SOCIAL_EMAIL_REQUIRED] 새로 연동할 소셜 계정의 이메일이 없는 경우,
	 * [SOCIAL_ACCOUNT_LINKED_TO_OTHER_USER] 해당 소셜 계정이 다른 활성 유저에 연결된 경우
	 */
	public void linkSocialAccount(String userId, OAuthAttributes attributes) {
		User currentUser = userReader.findUserById(userId);

		if (currentUser.getState() != UserState.ACTIVE) {
			throw AuthErrorCode.INVALID_REGISTRATION_STATUS.toBaseException();
		}

		// 현재 유저에 동일 provider 이미 연동됐는지 먼저 확인 (신규 SocialAccount 존재 여부 무관)
		userValidator.checkAccountExistByUserAndSocialType(currentUser, attributes.socialType());

		Optional<SocialAccount> existingSocialAccount = socialAccountRepository
			.findBySocialIdAndSocialType(attributes.socialId(), attributes.socialType());

		if (existingSocialAccount.isEmpty()) {
			// 1. SocialAccount 없음 → 신규 생성 + 현재 유저에 연결
			if (!StringUtils.hasText(attributes.email())) {
				throw AuthErrorCode.SOCIAL_EMAIL_REQUIRED.toBaseException();
			}
			socialAccountWriter.save(
				SocialAccount.of(attributes.socialType(), attributes.socialId(), attributes.email(), currentUser));
			return;
		}

		SocialAccount socialAccount = existingSocialAccount.get();
		User linkedUser = socialAccount.getUser();

		if (linkedUser.getState() == UserState.GUEST) {
			// 2. 다른 GUEST 유저에 연결됨 → 현재 유저로 재연결
			socialAccount.relink(currentUser);
			return;
		}

		// 3. GUEST가 아닌 다른 유저에 연결됨 → 관리자 문의
		throw AuthErrorCode.SOCIAL_ACCOUNT_LINKED_TO_OTHER_USER.toBaseException();
	}
}
