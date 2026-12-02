package net.causw.app.main.domain.campus.schedule.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import java.net.SocketTimeoutException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.ResourceAccessException;

import net.causw.app.main.domain.campus.schedule.entity.Schedule;
import net.causw.app.main.domain.campus.schedule.entity.enums.ScheduleType;
import net.causw.app.main.domain.campus.schedule.service.HolidayApiClient.HolidayInfo;
import net.causw.app.main.domain.campus.schedule.service.implementation.ScheduleReader;
import net.causw.app.main.domain.campus.schedule.service.implementation.ScheduleWriter;

@ExtendWith(MockitoExtension.class)
class HolidayScheduleSyncServiceTest {

	@Mock
	private HolidayApiClient holidayApiClient;

	@Mock
	private ScheduleReader scheduleReader;

	@Mock
	private ScheduleWriter scheduleWriter;

	@Mock
	private PlatformTransactionManager transactionManager;

	@InjectMocks
	private HolidayScheduleSyncService holidayScheduleSyncService;

	@Test
	@DisplayName("중복 공휴일은 저장하지 않고 신규 공휴일만 저장한다")
	void syncHolidaysSaveOnlyNewHolidays() {
		// given
		HolidayInfo newYear = new HolidayInfo(LocalDate.of(2026, 1, 1), "신정");
		HolidayInfo duplicateInApi = new HolidayInfo(LocalDate.of(2026, 1, 1), "신정");
		HolidayInfo alreadySaved = new HolidayInfo(LocalDate.of(2026, 3, 1), "삼일절");
		HolidayInfo nextYearHoliday = new HolidayInfo(LocalDate.of(2027, 1, 1), "신정");

		given(holidayApiClient.fetchHolidaysByYear(anyInt()))
			.willReturn(List.of(newYear, duplicateInApi, alreadySaved))
			.willReturn(List.of(nextYearHoliday));

		given(scheduleReader.existsByTypeAndTitleAndStartAndEnd(
			ScheduleType.HOLIDAY,
			newYear.name(),
			newYear.date().atStartOfDay(),
			newYear.date().atTime(23, 59, 59))).willReturn(false);

		given(scheduleReader.existsByTypeAndTitleAndStartAndEnd(
			ScheduleType.HOLIDAY,
			alreadySaved.name(),
			alreadySaved.date().atStartOfDay(),
			alreadySaved.date().atTime(23, 59, 59))).willReturn(true);

		given(scheduleReader.existsByTypeAndTitleAndStartAndEnd(
			ScheduleType.HOLIDAY,
			nextYearHoliday.name(),
			nextYearHoliday.date().atStartOfDay(),
			nextYearHoliday.date().atTime(23, 59, 59))).willReturn(false);

		given(scheduleWriter.save(any(Schedule.class))).willAnswer(invocation -> invocation.getArgument(0));

		// when
		holidayScheduleSyncService.syncHolidays("test-trigger");

		// then
		ArgumentCaptor<Schedule> scheduleCaptor = ArgumentCaptor.forClass(Schedule.class);
		then(scheduleWriter).should(times(2)).save(scheduleCaptor.capture());
		then(transactionManager).should().commit(any());

		// 외부 API 조회가 트랜잭션 시작 전에 끝나야 한다
		InOrder inOrder = inOrder(holidayApiClient, transactionManager);
		inOrder.verify(holidayApiClient, times(2)).fetchHolidaysByYear(anyInt());
		inOrder.verify(transactionManager).getTransaction(any());

		List<Schedule> savedSchedules = scheduleCaptor.getAllValues();
		assertThat(savedSchedules)
			.extracting(Schedule::getType)
			.containsOnly(ScheduleType.HOLIDAY);
		assertThat(savedSchedules)
			.extracting(Schedule::getTitle)
			.containsExactlyInAnyOrder("신정", "신정");
		assertThat(savedSchedules)
			.extracting(Schedule::getStart)
			.containsExactlyInAnyOrder(
				LocalDateTime.of(2026, 1, 1, 0, 0),
				LocalDateTime.of(2027, 1, 1, 0, 0));
	}

	@Test
	@DisplayName("공휴일 API 타임아웃 시 예외를 전파하지 않고 저장하지 않는다")
	void syncHolidaysDoesNotPropagateTimeout() {
		// given
		given(holidayApiClient.fetchHolidaysByYear(anyInt()))
			.willThrow(new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out")));

		// when & then
		assertThatCode(() -> holidayScheduleSyncService.syncHolidays("test-trigger"))
			.doesNotThrowAnyException();
		then(scheduleWriter).should(never()).save(any(Schedule.class));
		then(transactionManager).shouldHaveNoInteractions();
	}

	@Test
	@DisplayName("공휴일 저장 중 DB 예외가 발생해도 예외를 전파하지 않고 트랜잭션을 롤백한다")
	void syncHolidaysDoesNotPropagateSaveFailure() {
		// given
		HolidayInfo newYear = new HolidayInfo(LocalDate.of(2026, 1, 1), "신정");
		given(holidayApiClient.fetchHolidaysByYear(anyInt()))
			.willReturn(List.of(newYear))
			.willReturn(List.of());
		given(scheduleReader.existsByTypeAndTitleAndStartAndEnd(
			any(ScheduleType.class), any(String.class), any(LocalDateTime.class), any(LocalDateTime.class)))
			.willReturn(false);
		given(scheduleWriter.save(any(Schedule.class)))
			.willThrow(new DataAccessResourceFailureException("DB connection failed"));

		// when & then
		assertThatCode(() -> holidayScheduleSyncService.syncHolidays("test-trigger"))
			.doesNotThrowAnyException();
		then(transactionManager).should().rollback(any());
		then(transactionManager).should(never()).commit(any());
	}
}
