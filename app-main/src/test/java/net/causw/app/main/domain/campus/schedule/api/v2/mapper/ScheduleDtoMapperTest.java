package net.causw.app.main.domain.campus.schedule.api.v2.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import net.causw.app.main.domain.campus.schedule.api.v2.dto.request.ScheduleRequest;
import net.causw.app.main.domain.campus.schedule.entity.enums.ScheduleType;
import net.causw.app.main.domain.campus.schedule.service.dto.ScheduleDto;
import net.causw.app.main.domain.user.account.entity.user.User;
import net.causw.app.main.util.ObjectFixtures;

class ScheduleDtoMapperTest {

	private static final LocalDateTime START = LocalDateTime.of(2026, 4, 15, 0, 0);
	private static final LocalDateTime END = LocalDateTime.of(2026, 4, 21, 23, 59, 59);

	private final ScheduleDtoMapper mapper = Mappers.getMapper(ScheduleDtoMapper.class);

	@Test
	@DisplayName("일정 생성 요청을 변환하면 요청 값과 작성자를 담고 일정 ID는 비워둔다")
	void givenRequestAndUser_whenToScheduleDto_thenSetCreatorWithoutScheduleId() {
		// given
		ScheduleRequest request = new ScheduleRequest("중간고사 기간", ScheduleType.ACADEMIC, START, END, "post-1");
		User user = ObjectFixtures.getCertifiedUserWithId("user-1");

		// when
		ScheduleDto result = mapper.toScheduleDto(request, user);

		// then
		assertThat(result).isEqualTo(
			new ScheduleDto(null, "중간고사 기간", ScheduleType.ACADEMIC, START, END, user, "post-1"));
	}

	@Test
	@DisplayName("일정 수정 요청을 변환하면 요청 값만 담고 일정 ID와 작성자는 비워둔다")
	void givenRequest_whenToScheduleDto_thenLeaveScheduleIdAndCreatorEmpty() {
		// given
		ScheduleRequest request = new ScheduleRequest("중간고사 기간", ScheduleType.ACADEMIC, START, END, "post-1");

		// when
		ScheduleDto result = mapper.toScheduleDto(request);

		// then
		assertThat(result).isEqualTo(
			new ScheduleDto(null, "중간고사 기간", ScheduleType.ACADEMIC, START, END, null, "post-1"));
	}
}
