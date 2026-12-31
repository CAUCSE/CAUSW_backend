package net.causw.app.main.core.security;

import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

/**
 * Content-Type이 없어 application/octet-stream으로 처리되는 multipart 파트를 JSON으로 읽습니다.
 * Spring Boot가 HttpMessageConverter 빈을 자동으로 등록하므로 별도 설정은 필요하지 않습니다.
 */
@Component
public class OctetStreamReadMsgConverter extends AbstractJacksonHttpMessageConverter<ObjectMapper> {
	@Autowired
	public OctetStreamReadMsgConverter(ObjectMapper objectMapper) {
		super(objectMapper, MediaType.APPLICATION_OCTET_STREAM);
	}

	@Override
	public boolean canWrite(@NonNull Class<?> clazz, MediaType mediaType) {
		return false;
	}

	@Override
	protected boolean canWrite(MediaType mediaType) {
		return false;
	}
}
