package net.causw.app.main.domain.user.account.service.implementation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import net.causw.app.main.domain.user.account.entity.user.SocialAccount;
import net.causw.app.main.domain.user.account.entity.user.User;
import net.causw.app.main.domain.user.account.enums.user.SocialType;
import net.causw.app.main.domain.user.account.enums.user.UserState;
import net.causw.app.main.domain.user.account.repository.user.SocialAccountRepository;
import net.causw.app.main.domain.user.auth.service.dto.OAuthAttributes;
import net.causw.app.main.shared.exception.BaseRunTimeV2Exception;
import net.causw.app.main.shared.exception.errorcode.AuthErrorCode;
import net.causw.app.main.util.ObjectFixtures;

@ExtendWith(MockitoExtension.class)
class SocialAccountLinkerTest {

	private static final String USER_ID = "user-id";
	private static final String SOCIAL_ID = "1234567890";

	@InjectMocks
	private SocialAccountLinker socialAccountLinker;

	@Mock
	private UserReader userReader;

	@Mock
	private UserValidator userValidator;

	@Mock
	private SocialAccountWriter socialAccountWriter;

	@Mock
	private SocialAccountRepository socialAccountRepository;

	private User currentUser;

	@BeforeEach
	void setUp() {
		currentUser = ObjectFixtures.getCertifiedUserWithId(USER_ID);
		given(userReader.findUserById(USER_ID)).willReturn(currentUser);
	}

	@Test
	@DisplayName("이메일이 있으면 새 소셜 계정을 저장한다")
	void givenEmail_whenLinkSocialAccount_thenSavesSocialAccount() {
		given(socialAccountRepository.findBySocialIdAndSocialType(SOCIAL_ID, SocialType.KAKAO))
			.willReturn(Optional.empty());

		socialAccountLinker.linkSocialAccount(USER_ID, kakaoAttributes("user@test.com"));

		ArgumentCaptor<SocialAccount> captor = ArgumentCaptor.forClass(SocialAccount.class);
		verify(socialAccountWriter).save(captor.capture());
		assertThat(captor.getValue().getEmail()).isEqualTo("user@test.com");
		assertThat(captor.getValue().getUser()).isSameAs(currentUser);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = {"", " "})
	@DisplayName("이메일이 없으면 새 소셜 계정을 저장하지 않는다")
	void givenNoEmail_whenLinkSocialAccount_thenThrowsSocialEmailRequired(String email) {
		given(socialAccountRepository.findBySocialIdAndSocialType(SOCIAL_ID, SocialType.KAKAO))
			.willReturn(Optional.empty());

		assertThatThrownBy(() -> socialAccountLinker.linkSocialAccount(USER_ID, kakaoAttributes(email)))
			.isInstanceOf(BaseRunTimeV2Exception.class)
			.hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.SOCIAL_EMAIL_REQUIRED);

		verify(socialAccountWriter, never()).save(any(SocialAccount.class));
	}

	@Test
	@DisplayName("가입 전 유저에 연결된 소셜 계정은 이메일이 없어도 재연결한다")
	void givenGuestSocialAccountWithoutEmail_whenLinkSocialAccount_thenRelinks() {
		User guest = ObjectFixtures.getUserWithId("guest-id");
		guest.setState(UserState.GUEST);
		SocialAccount socialAccount = SocialAccount.of(SocialType.KAKAO, SOCIAL_ID, "guest@test.com", guest);
		given(socialAccountRepository.findBySocialIdAndSocialType(SOCIAL_ID, SocialType.KAKAO))
			.willReturn(Optional.of(socialAccount));

		socialAccountLinker.linkSocialAccount(USER_ID, kakaoAttributes(null));

		assertThat(socialAccount.getUser()).isSameAs(currentUser);
	}

	private OAuthAttributes kakaoAttributes(String email) {
		return new OAuthAttributes(Map.of(), "id", "name", email, SocialType.KAKAO, SOCIAL_ID, true);
	}
}
