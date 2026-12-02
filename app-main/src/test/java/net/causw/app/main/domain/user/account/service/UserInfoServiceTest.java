package net.causw.app.main.domain.user.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.SliceImpl;

import net.causw.app.main.domain.asset.file.entity.joinEntity.UserProfileImage;
import net.causw.app.main.domain.asset.file.service.implementation.UserProfileImageReader;
import net.causw.app.main.domain.user.account.entity.user.User;
import net.causw.app.main.domain.user.account.entity.userInfo.UserInfo;
import net.causw.app.main.domain.user.account.enums.user.Department;
import net.causw.app.main.domain.user.account.enums.userinfo.SortType;
import net.causw.app.main.domain.user.account.enums.userinfo.UserInfoSectionType;
import net.causw.app.main.domain.user.account.service.dto.UserInfoCursor;
import net.causw.app.main.domain.user.account.service.dto.request.UserInfoListCondition;
import net.causw.app.main.domain.user.account.service.dto.request.UserInfoUpdateCommand;
import net.causw.app.main.domain.user.account.service.dto.result.UserInfoDetailResult;
import net.causw.app.main.domain.user.account.service.dto.result.UserInfoDirectoryResult;
import net.causw.app.main.domain.user.account.service.dto.result.UserInfoSummaryResult;
import net.causw.app.main.domain.user.account.service.implementation.UserInfoCreator;
import net.causw.app.main.domain.user.account.service.implementation.UserInfoReader;
import net.causw.app.main.domain.user.account.service.implementation.UserInfoWriter;
import net.causw.app.main.domain.user.account.service.mapper.UserInfoMapper;
import net.causw.app.main.domain.user.account.service.util.UserInfoCursorManager;
import net.causw.app.main.shared.exception.BaseRunTimeV2Exception;
import net.causw.app.main.shared.exception.errorcode.UserInfoErrorCode;
import net.causw.app.main.util.ObjectFixtures;
import net.causw.global.constant.StaticValue;

@ExtendWith(MockitoExtension.class)
class UserInfoServiceTest {

	@Mock
	private UserInfoCreator userInfoCreator;

	@Mock
	private UserInfoReader userInfoReader;

	@Mock
	private UserInfoMapper userInfoMapper;

	@Mock
	private UserInfoWriter userInfoWriter;

	@Mock
	private UserProfileImageReader userProfileImageReader;

	@Mock
	private UserInfoCursorManager userInfoCursorManager;

	@InjectMocks
	private UserInfoService userInfoService;

	@Nested
	@DisplayName("동문 수첩 프로필 상세 조회")
	class GetDetailUserInfo {

		@Test
		@DisplayName("동문 수첩 프로필 상세 조회")
		void givenValidUserInfoId_whenGetDetailUserInfo_thenReturnsDetailDto() {
			// given
			String userInfoId = "ui-1";
			User user = ObjectFixtures.getMockUser();
			Department department = Department.SCHOOL_OF_SW;
			UserInfo userInfo = ObjectFixtures.getMockUserInfo();
			UserInfoDetailResult resultDto = ObjectFixtures.getMockUserInfoDetailResult();
			UserProfileImage profileImage = null;

			when(userInfoReader.findById(userInfoId)).thenReturn(Optional.of(userInfo));
			when(userInfo.getUser()).thenReturn(user);
			when(user.getId()).thenReturn("user-1");
			when(user.getDepartment()).thenReturn(department);
			when(userProfileImageReader.findByUserIdOrNull("user-1")).thenReturn(profileImage);
			when(userInfoMapper.toDetailResult(userInfo, profileImage, department)).thenReturn(resultDto);

			// when
			UserInfoDetailResult result = userInfoService.getDetailUserInfo(userInfoId);

			// then
			assertThat(result).isSameAs(resultDto);

			verify(userInfoReader).findById(userInfoId);
			verify(userProfileImageReader).findByUserIdOrNull("user-1");
			verify(userInfoMapper).toDetailResult(userInfo, profileImage, department);
		}

		@Test
		@DisplayName("커서를 전달하면 다음 동문 목록을 조회하고 내 프로필은 반환하지 않는다")
		void givenCursor_whenGetUserInfoByCursor_thenReturnsNextDirectory() {
			// given
			String userId = "user-1";
			String filterHash = "test-filter-hash";
			String cursor = "test-cursor";
			int pageSize = StaticValue.USER_LIST_PAGE_SIZE;

			UserInfoListCondition condition = ObjectFixtures.getMockUserInfoListCondition();

			UserInfoCursor decodedCursor = new UserInfoCursor(
				UserInfoSectionType.ALL_MEMBERS,
				SortType.UPDATED_AT_DESC,
				LocalDateTime.of(2026, 10, 1, 12, 0),
				2023,
				"테스트 동문",
				"previous-user-info-id",
				filterHash);

			User member = ObjectFixtures.getMockUser();
			UserInfo memberInfo = ObjectFixtures.getMockUserInfo();
			UserInfoSummaryResult memberSummary = ObjectFixtures.getMockUserInfoSummaryResult();

			when(userInfoCursorManager.createFilterHash(
				condition, SortType.UPDATED_AT_DESC, userId))
				.thenReturn(filterHash);

			when(userInfoCursorManager.decode(cursor))
				.thenReturn(decodedCursor);

			when(userInfoReader.readCursor(
				condition, decodedCursor, userId, pageSize))
				.thenReturn(new SliceImpl<>(List.of(memberInfo)));

			when(memberInfo.getUser()).thenReturn(member);
			when(member.getId()).thenReturn("user-2");

			when(userProfileImageReader.findMapByUserIds(List.of("user-2")))
				.thenReturn(Map.of());

			when(userInfoMapper.toSummaryResult(memberInfo, null))
				.thenReturn(memberSummary);

			// when
			UserInfoDirectoryResult result = userInfoService.getUserInfoByCursor(condition, userId, cursor);

			// then
			assertThat(result.myProfile()).isNull();

			assertThat(result.sections()).hasSize(2);

			assertThat(result.sections().get(1).type())
				.isEqualTo(UserInfoSectionType.ALL_MEMBERS);

			assertThat(result.sections().get(1).items())
				.containsExactly(memberSummary);

			assertThat(result.nextCursor()).isNull();

			verify(userInfoCursorManager).decode(cursor);

			verify(userInfoCursorManager).validateFilterHash(
				decodedCursor, condition, SortType.UPDATED_AT_DESC, userId);

			verify(userInfoReader).readCursor(
				condition, decodedCursor, userId, pageSize);

			verify(userInfoReader, never()).findByUserId(any());
		}

		@Test
		@DisplayName("동문 수첩 프로필이 존재하지 않을 경우 에러 반환")
		void givenInvalidUserInfoId_whenGetDetailUserInfo_thenThrowsNotFound() {
			// given
			String userInfoId = "ui-not-exist";
			when(userInfoReader.findById(userInfoId)).thenReturn(Optional.empty());

			// when & then
			assertThatThrownBy(() -> userInfoService.getDetailUserInfo(userInfoId))
				.isInstanceOf(BaseRunTimeV2Exception.class)
				.extracting(e -> ((BaseRunTimeV2Exception)e).getErrorCode())
				.isEqualTo(UserInfoErrorCode.USERINFO_NOT_FOUND);

			verify(userInfoReader).findById(userInfoId);
			verify(userInfoMapper, never()).toDetailResult(any(), any(), any());
		}
	}

	@Nested
	@DisplayName("내 동문 수첩 프로필 상세 조회")
	class GetMyDetailUserInfo {

		@Test
		@DisplayName("내 동문 수첩 프로필이 존재하면 새로 생성하지 않고 상세 조회")
		void givenExistingUserInfo_whenGetMyDetailUserInfo_thenReturnsMyDetailDto() {
			// given
			String userId = "user-1";
			User user = ObjectFixtures.getMockUser();
			Department department = Department.SCHOOL_OF_SW;
			when(user.getId()).thenReturn(userId);
			when(user.getDepartment()).thenReturn(department);

			UserInfo userInfo = ObjectFixtures.getMockUserInfo();
			UserInfoDetailResult resultDto = ObjectFixtures.getMockUserInfoDetailResult();
			UserProfileImage profileImage = null;

			when(userInfoReader.findByUserId(userId)).thenReturn(Optional.of(userInfo));
			when(userProfileImageReader.findByUserIdOrNull(userId)).thenReturn(profileImage);
			when(userInfoMapper.toMyDetailResult(userInfo, profileImage, department)).thenReturn(resultDto);

			// when
			UserInfoDetailResult result = userInfoService.getMyDetailUserInfo(user);

			// then
			assertThat(result).isSameAs(resultDto);

			verify(userInfoReader).findByUserId(userId);
			verify(userInfoCreator, never()).createAndSave(any(User.class));
			verify(userProfileImageReader).findByUserIdOrNull(userId);
			verify(userInfoMapper).toMyDetailResult(userInfo, profileImage, department);
		}

		@Test
		@DisplayName("내 동문 수첩 프로필이 존재하지 않으면 새로 생성")
		void givenNoUserInfo_whenGetMyDetailUserInfo_thenCreatesAndReturnsMyDetailDto() {
			// given
			String userId = "user-1";
			User user = ObjectFixtures.getMockUser();
			Department department = Department.SCHOOL_OF_SW;
			when(user.getId()).thenReturn(userId);
			when(user.getDepartment()).thenReturn(department);

			UserInfo created = ObjectFixtures.getMockUserInfo();
			UserInfoDetailResult resultDto = ObjectFixtures.getMockUserInfoDetailResult();
			UserProfileImage profileImage = null;

			when(userInfoReader.findByUserId(userId)).thenReturn(Optional.empty());
			when(userInfoCreator.createAndSave(user)).thenReturn(created);
			when(userProfileImageReader.findByUserIdOrNull(userId)).thenReturn(profileImage);
			when(userInfoMapper.toMyDetailResult(created, profileImage, department)).thenReturn(resultDto);

			// when
			UserInfoDetailResult result = userInfoService.getMyDetailUserInfo(user);

			// then
			assertThat(result).isSameAs(resultDto);

			verify(userInfoReader).findByUserId(userId);
			verify(userInfoCreator).createAndSave(user);
			verify(userProfileImageReader).findByUserIdOrNull(userId);
			verify(userInfoMapper).toMyDetailResult(created, profileImage, department);
		}
	}

	@Nested
	@DisplayName("내 동문 수첩 프로필 수정")
	class UpdateUserInfo {

		@Test
		@DisplayName("이미 내 동문 수첩 프로필이 존재하면 새로 생성하지 않고 업데이트")
		void givenExistingUserInfo_whenUpdateUserInfo_thenReturnsDetailDto() {
			// given
			String userId = "user-1";
			User user = ObjectFixtures.getMockUser();
			Department department = Department.SCHOOL_OF_SW;
			when(user.getId()).thenReturn(userId);
			when(user.getDepartment()).thenReturn(department);

			UserInfoUpdateCommand request = ObjectFixtures.getUserInfoUpdateCommand();

			UserInfo existing = ObjectFixtures.getMockUserInfo();
			UserInfo updated = ObjectFixtures.getMockUserInfo();
			UserInfoDetailResult resultDto = ObjectFixtures.getMockUserInfoDetailResult();
			UserProfileImage profileImage = null;

			when(userInfoReader.findByUserId(userId)).thenReturn(Optional.of(existing));
			when(userInfoWriter.save(existing)).thenReturn(updated);
			when(userProfileImageReader.findByUserIdOrNull(userId)).thenReturn(profileImage);
			when(userInfoMapper.toDetailResult(updated, profileImage, department)).thenReturn(resultDto);

			doNothing().when(existing).update(any(), anyBoolean());
			doNothing().when(existing).updateSocialLinks(any());
			doNothing().when(existing).updateTechStack(any());
			doNothing().when(existing).updateInterestTech(any());
			doNothing().when(existing).updateInterestDomain(any());

			// when
			UserInfoDetailResult result = userInfoService.updateUserInfo(request, user);

			// then
			assertThat(result).isSameAs(resultDto);

			verify(userInfoReader).findByUserId(userId);
			verify(userInfoCreator, never()).createAndSave(any(User.class));
			verify(existing).update(null, false);
			verify(existing).updateSocialLinks(null);
			verify(existing).updateTechStack(null);
			verify(existing).updateInterestTech(null);
			verify(existing).updateInterestDomain(null);
			verify(userInfoWriter).save(existing);
			verify(userProfileImageReader).findByUserIdOrNull(userId);
			verify(userInfoMapper).toDetailResult(updated, profileImage, department);
		}

		@Test
		@DisplayName("내 동문 수첩 프로필이 존재하지 않으면 새로 생성 후 업데이트")
		void givenNoUserInfo_whenUpdateUserInfo_thenCreatesAndReturnsDetailDto() {
			// given
			String userId = "user-1";
			User user = ObjectFixtures.getMockUser();
			Department department = Department.SCHOOL_OF_SW;
			when(user.getId()).thenReturn(userId);
			when(user.getDepartment()).thenReturn(department);

			UserInfoUpdateCommand request = ObjectFixtures.getUserInfoUpdateCommand();

			UserInfo created = ObjectFixtures.getMockUserInfo();
			UserInfo updated = ObjectFixtures.getMockUserInfo();
			UserInfoDetailResult resultDto = ObjectFixtures.getMockUserInfoDetailResult();
			UserProfileImage profileImage = null;

			when(userInfoReader.findByUserId(userId)).thenReturn(Optional.empty());
			when(userInfoCreator.createAndSave(user)).thenReturn(created);
			when(userInfoWriter.save(created)).thenReturn(updated);
			when(userProfileImageReader.findByUserIdOrNull(userId)).thenReturn(profileImage);
			when(userInfoMapper.toDetailResult(updated, profileImage, department)).thenReturn(resultDto);

			doNothing().when(created).update(any(), anyBoolean());
			doNothing().when(created).updateSocialLinks(any());
			doNothing().when(created).updateTechStack(any());
			doNothing().when(created).updateInterestTech(any());
			doNothing().when(created).updateInterestDomain(any());

			// when
			UserInfoDetailResult result = userInfoService.updateUserInfo(request, user);

			// then
			assertThat(result).isSameAs(resultDto);

			verify(userInfoReader).findByUserId(userId);
			verify(userInfoCreator).createAndSave(user);
			verify(created).update(null, false);
			verify(created).updateSocialLinks(null);
			verify(created).updateTechStack(null);
			verify(created).updateInterestTech(null);
			verify(created).updateInterestDomain(null);
			verify(userInfoWriter).save(created);
			verify(userProfileImageReader).findByUserIdOrNull(userId);
			verify(userInfoMapper).toDetailResult(updated, profileImage, department);
		}
	}

	@Nested
	@DisplayName("커서 기반 동문 수첩 목록 조회")
	class GetUserInfoByCursor {

		@Test
		@DisplayName("최초 조회 시 내 프로필과 동문 목록을 반환한다")
		void givenInitialCursor_whenGetUserInfoByCursor_thenReturnsDirectory() {
			// given
			String userId = "user-1";
			String filterHash = "test-filter-hash";
			int pageSize = StaticValue.USER_LIST_PAGE_SIZE;

			UserInfoListCondition condition = ObjectFixtures.getMockUserInfoListCondition();

			UserInfo myInfo = ObjectFixtures.getMockUserInfo();
			UserInfoSummaryResult myProfile = ObjectFixtures.getMockUserInfoSummaryResult();

			User member = ObjectFixtures.getMockUser();
			UserInfo memberInfo = ObjectFixtures.getMockUserInfo();
			UserInfoSummaryResult memberSummary = ObjectFixtures.getMockUserInfoSummaryResult();

			UserInfoCursor coffeeChatCursor = UserInfoCursor.sectionStartCursor(
				UserInfoSectionType.COFFEE_CHAT_AVAILABLE,
				SortType.UPDATED_AT_DESC,
				filterHash);

			UserInfoCursor allMembersCursor = UserInfoCursor.sectionStartCursor(
				UserInfoSectionType.ALL_MEMBERS,
				SortType.UPDATED_AT_DESC,
				filterHash);

			when(userInfoReader.findByUserId(userId))
				.thenReturn(Optional.of(myInfo));

			when(userProfileImageReader.findByUserIdOrNull(userId))
				.thenReturn(null);

			when(userInfoMapper.toSummaryResult(myInfo, null))
				.thenReturn(myProfile);

			when(userInfoCursorManager.createFilterHash(
				condition, SortType.UPDATED_AT_DESC, userId))
				.thenReturn(filterHash);

			when(userInfoReader.readCursor(
				condition, coffeeChatCursor, userId, pageSize))
				.thenReturn(new SliceImpl<>(List.of()));

			when(userInfoReader.readCursor(
				condition, allMembersCursor, userId, pageSize))
				.thenReturn(new SliceImpl<>(List.of(memberInfo)));

			when(memberInfo.getUser()).thenReturn(member);
			when(member.getId()).thenReturn("user-2");

			when(userProfileImageReader.findMapByUserIds(List.of()))
				.thenReturn(Map.of());

			when(userProfileImageReader.findMapByUserIds(List.of("user-2")))
				.thenReturn(Map.of());

			when(userInfoMapper.toSummaryResult(memberInfo, null))
				.thenReturn(memberSummary);

			// when
			UserInfoDirectoryResult result = userInfoService.getUserInfoByCursor(condition, userId, null);

			// then
			assertThat(result.myProfile()).isSameAs(myProfile);

			assertThat(result.sections()).hasSize(2);

			assertThat(result.sections().get(0).type())
				.isEqualTo(UserInfoSectionType.COFFEE_CHAT_AVAILABLE);

			assertThat(result.sections().get(0).items()).isEmpty();

			assertThat(result.sections().get(1).type())
				.isEqualTo(UserInfoSectionType.ALL_MEMBERS);

			assertThat(result.sections().get(1).items())
				.containsExactly(memberSummary);

			assertThat(result.nextCursor()).isNull();

			verify(userInfoReader).readCursor(
				condition, coffeeChatCursor, userId, pageSize);

			verify(userInfoReader).readCursor(
				condition, allMembersCursor, userId, pageSize);
		}
	}
}
