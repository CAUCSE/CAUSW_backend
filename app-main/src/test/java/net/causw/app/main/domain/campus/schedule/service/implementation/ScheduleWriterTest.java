package net.causw.app.main.domain.campus.schedule.service.implementation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import net.causw.app.main.domain.campus.schedule.entity.Schedule;
import net.causw.app.main.domain.campus.schedule.entity.enums.ScheduleType;
import net.causw.app.main.domain.campus.schedule.repository.ScheduleRepository;
import net.causw.app.main.domain.campus.schedule.service.dto.ScheduleDto;
import net.causw.app.main.domain.community.post.service.implementation.PostReader;
import net.causw.app.main.domain.user.account.entity.user.User;
import net.causw.app.main.util.ObjectFixtures;

@ExtendWith(MockitoExtension.class)
class ScheduleWriterTest {

	@InjectMocks
	private ScheduleWriter scheduleWriter;

	@Mock
	private ScheduleRepository scheduleRepository;

	@Mock
	private PostReader postReader;

	@Nested
	@DisplayName("일정 수정 테스트")
	class UpdateTest {

		@Test
		@DisplayName("일정을 수정하면 요청 값은 반영하고 기존 작성자는 유지한다")
		void givenDtoWithoutCreator_whenUpdate_thenKeepOriginalCreator() {
			// given
			User creator = ObjectFixtures.getCertifiedUserWithId("creator-1");
			Schedule schedule = Schedule.of(
				"중간고사 기간", ScheduleType.ACADEMIC,
				LocalDateTime.of(2026, 4, 15, 0, 0), LocalDateTime.of(2026, 4, 21, 23, 59),
				creator, null);
			ScheduleDto updateDto = ScheduleDto.builder()
				.title("수정된 일정")
				.type(ScheduleType.DEPARTMENT)
				.start(LocalDateTime.of(2026, 6, 15, 0, 0))
				.end(LocalDateTime.of(2026, 6, 21, 23, 59))
				.targetPostId("post-1")
				.build();
			given(scheduleRepository.save(schedule)).willReturn(schedule);

			// when
			Schedule result = scheduleWriter.update(schedule, updateDto);

			// then
			assertThat(result.getCreator()).isSameAs(creator);
			assertThat(result)
				.usingRecursiveComparison()
				.comparingOnlyFields("title", "type", "start", "end", "targetPostId")
				.isEqualTo(updateDto);
		}
	}
}
