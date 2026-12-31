package net.causw.app.main.core.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockPart;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

class OctetStreamReadMsgConverterTest {

	private static final String BODY = "{\"title\":\"제목\"}";

	private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(
			JacksonAutoConfiguration.class,
			HttpMessageConvertersAutoConfiguration.class,
			WebMvcAutoConfiguration.class))
		.withUserConfiguration(ConverterScanConfig.class, TestController.class);

	@Test
	@DisplayName("Content-Type이 없는 multipart 파트를 JSON으로 읽는다")
	void givenPartWithoutContentType_whenRequest_thenReadsJson() {
		contextRunner.run(context -> MockMvcBuilders.webAppContextSetup(context).build()
			.perform(multipart("/part").part(new MockPart("request", BODY.getBytes(StandardCharsets.UTF_8))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("제목")));
	}

	@Test
	@DisplayName("application/octet-stream 본문을 JSON으로 읽는다")
	void givenOctetStreamBody_whenRequest_thenReadsJson() {
		contextRunner.run(context -> MockMvcBuilders.webAppContextSetup(context).build()
			.perform(post("/body").contentType(MediaType.APPLICATION_OCTET_STREAM)
				.content(BODY.getBytes(StandardCharsets.UTF_8)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("제목")));
	}

	@Test
	@DisplayName("application/json 요청과 응답은 기본 JSON 컨버터가 처리한다")
	void givenJsonMediaType_whenSelectConverter_thenUsesDefaultJsonConverter() {
		contextRunner.run(context -> {
			List<HttpMessageConverter<?>> converters = context.getBean(RequestMappingHandlerAdapter.class)
				.getMessageConverters();

			assertThat(converters)
				.filteredOn(converter -> converter.canRead(TestRequest.class, MediaType.APPLICATION_JSON))
				.first().isInstanceOf(JacksonJsonHttpMessageConverter.class);
			assertThat(converters)
				.filteredOn(converter -> converter.canWrite(TestRequest.class, MediaType.APPLICATION_JSON))
				.first().isInstanceOf(JacksonJsonHttpMessageConverter.class);
		});
	}

	// 운영 환경처럼 @Component 스캔으로 컨버터를 등록한다.
	@Configuration
	@ComponentScan(basePackageClasses = OctetStreamReadMsgConverter.class, resourcePattern = "OctetStreamReadMsgConverter.class")
	static class ConverterScanConfig {}

	@RestController
	static class TestController {

		@PostMapping("/part")
		TestRequest part(@RequestPart("request") TestRequest request) {
			return request;
		}

		@PostMapping("/body")
		TestRequest body(@RequestBody TestRequest request) {
			return request;
		}
	}

	record TestRequest(String title) {
	}
}
