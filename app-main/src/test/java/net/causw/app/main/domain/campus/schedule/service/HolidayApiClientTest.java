package net.causw.app.main.domain.campus.schedule.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import net.causw.app.main.domain.campus.schedule.service.HolidayApiClient.HolidayInfo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class HolidayApiClientTest {

	private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(500);
	private static final Duration READ_TIMEOUT = Duration.ofMillis(300);
	private static final long SERVER_DELAY_MILLIS = 3_000;

	private HttpServer server;
	private ExecutorService serverExecutor;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		serverExecutor = Executors.newCachedThreadPool();
		server.setExecutor(serverExecutor);
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
		serverExecutor.shutdownNow();
	}

	@Test
	@DisplayName("공휴일 API 응답이 read timeout보다 늦으면 설정 시간 내에 ResourceAccessException이 발생한다")
	void fetchHolidaysByYearThrowsOnReadTimeout() {
		// given
		server.createContext("/getRestDeInfo", exchange -> {
			try {
				Thread.sleep(SERVER_DELAY_MILLIS);
				writeJson(exchange, "{}");
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		server.start();
		HolidayApiClient holidayApiClient = createClient();

		// when & then
		long startedAt = System.nanoTime();
		assertThatThrownBy(() -> holidayApiClient.fetchHolidaysByYear(2026))
			.isInstanceOf(ResourceAccessException.class)
			.hasRootCauseInstanceOf(SocketTimeoutException.class);
		Duration elapsed = Duration.ofNanos(System.nanoTime() - startedAt);
		assertThat(elapsed).isLessThan(Duration.ofMillis(SERVER_DELAY_MILLIS));
	}

	@Test
	@DisplayName("정상 응답 시 isHoliday=Y 인 항목만 공휴일로 파싱한다")
	void fetchHolidaysByYearParsesOnlyHolidays() {
		// given
		String body = """
			{
			  "response": {
			    "header": {"resultCode": "00", "resultMsg": "NORMAL SERVICE."},
			    "body": {
			      "items": {
			        "item": [
			          {"dateKind": "01", "dateName": "신정", "isHoliday": "Y", "locdate": 20260101, "seq": 1},
			          {"dateKind": "01", "dateName": "제헌절", "isHoliday": "N", "locdate": 20260717, "seq": 1},
			          {"dateKind": "01", "dateName": "삼일절", "isHoliday": "Y", "locdate": 20260301, "seq": 1}
			        ]
			      },
			      "numOfRows": 100,
			      "pageNo": 1,
			      "totalCount": 3
			    }
			  }
			}
			""";
		server.createContext("/getRestDeInfo", exchange -> writeJson(exchange, body));
		server.start();
		HolidayApiClient holidayApiClient = createClient();

		// when
		List<HolidayInfo> holidays = holidayApiClient.fetchHolidaysByYear(2026);

		// then
		assertThat(holidays).containsExactly(
			new HolidayInfo(LocalDate.of(2026, 1, 1), "신정"),
			new HolidayInfo(LocalDate.of(2026, 3, 1), "삼일절"));
	}

	private HolidayApiClient createClient() {
		String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
		return new HolidayApiClient(RestClient.builder(), baseUrl, "test-service-key", CONNECT_TIMEOUT, READ_TIMEOUT);
	}

	private static void writeJson(HttpExchange exchange, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
		exchange.sendResponseHeaders(200, bytes.length);
		try (OutputStream outputStream = exchange.getResponseBody()) {
			outputStream.write(bytes);
		}
	}
}
