package net.causw.app.main.domain.campus.schedule.service;

import java.time.LocalDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import net.causw.app.main.domain.campus.schedule.entity.Schedule;
import net.causw.app.main.domain.campus.schedule.entity.enums.ScheduleType;
import net.causw.app.main.domain.campus.schedule.service.HolidayApiClient.HolidayInfo;
import net.causw.app.main.domain.campus.schedule.service.implementation.ScheduleReader;
import net.causw.app.main.domain.campus.schedule.service.implementation.ScheduleWriter;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class HolidayScheduleSyncService {

	private static final ZoneId KOREA_ZONE_ID = ZoneId.of("Asia/Seoul");

	private final HolidayApiClient holidayApiClient;
	private final ScheduleReader scheduleReader;
	private final ScheduleWriter scheduleWriter;
	private final TransactionTemplate transactionTemplate;

	public HolidayScheduleSyncService(
		HolidayApiClient holidayApiClient,
		ScheduleReader scheduleReader,
		ScheduleWriter scheduleWriter,
		PlatformTransactionManager transactionManager) {
		this.holidayApiClient = holidayApiClient;
		this.scheduleReader = scheduleReader;
		this.scheduleWriter = scheduleWriter;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	@EventListener(ApplicationReadyEvent.class)
	@Order(1)
	public void syncOnApplicationReady() {
		syncHolidays("application-ready");
	}

	@Scheduled(cron = "0 0 0 1 * *", zone = "Asia/Seoul")
	public void syncMonthly() {
		syncHolidays("monthly-cron");
	}

	/**
	 * 외부 공휴일 API 조회는 트랜잭션 밖에서 수행하고, 저장만 트랜잭션으로 묶습니다.
	 * 외부 API 응답을 기다리는 동안 DB 커넥션을 점유하지 않기 위함입니다.
	 */
	public void syncHolidays(String trigger) {
		int currentYear = Year.now(KOREA_ZONE_ID).getValue();
		List<HolidayInfo> holidays;
		try {
			holidays = collectHolidays(currentYear);
		} catch (Exception e) {
			log.error("공휴일 조회에 실패했습니다. trigger={}", trigger, e);
			return;
		}

		// 저장 실패가 ApplicationReadyEvent 리스너 밖으로 전파되면 애플리케이션 기동이 중단되므로 로그만 남깁니다.
		try {
			transactionTemplate.executeWithoutResult(status -> saveHolidays(trigger, currentYear, holidays));
		} catch (Exception e) {
			log.error("공휴일 저장에 실패했습니다. trigger={}", trigger, e);
		}
	}

	private void saveHolidays(String trigger, int currentYear, List<HolidayInfo> holidays) {
		Set<String> duplicateFilter = new HashSet<>();
		int savedCount = 0;
		int skippedCount = 0;
		for (HolidayInfo holiday : holidays) {
			if (!duplicateFilter.add(uniqueKey(holiday))) {
				skippedCount++;
				continue;
			}

			LocalDateTime start = holiday.date().atStartOfDay();
			LocalDateTime end = holiday.date().atTime(23, 59, 59);
			boolean exists = scheduleReader.existsByTypeAndTitleAndStartAndEnd(
				ScheduleType.HOLIDAY,
				holiday.name(),
				start,
				end);

			if (exists) {
				skippedCount++;
				continue;
			}

			scheduleWriter.save(Schedule.of(
				holiday.name(),
				ScheduleType.HOLIDAY,
				start,
				end,
				null,
				null));
			savedCount++;
		}

		log.info("공휴일 동기화를 완료했습니다. trigger={}, 대상년도={}-{}, 조회={}, 저장={}, 스킵={}",
			trigger,
			currentYear,
			currentYear + 1,
			holidays.size(),
			savedCount,
			skippedCount);
	}

	private List<HolidayInfo> collectHolidays(int currentYear) {
		List<HolidayInfo> currentYearHolidays = holidayApiClient.fetchHolidaysByYear(currentYear);
		List<HolidayInfo> nextYearHolidays = holidayApiClient.fetchHolidaysByYear(currentYear + 1);
		return java.util.stream.Stream.concat(currentYearHolidays.stream(), nextYearHolidays.stream())
			.toList();
	}

	private String uniqueKey(HolidayInfo holiday) {
		return holiday.date() + ":" + holiday.name();
	}
}
