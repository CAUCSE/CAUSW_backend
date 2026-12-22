package net.causw.app.main.domain.campus.schedule.api.v2.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import net.causw.app.main.domain.campus.schedule.api.v2.dto.request.ScheduleRequest;
import net.causw.app.main.domain.campus.schedule.api.v2.dto.response.ScheduleListResponse;
import net.causw.app.main.domain.campus.schedule.api.v2.dto.response.ScheduleResponse;
import net.causw.app.main.domain.campus.schedule.entity.enums.ScheduleType;
import net.causw.app.main.domain.campus.schedule.enums.ScheduleCategory;
import net.causw.app.main.domain.campus.schedule.service.dto.ScheduleCalendarDto;
import net.causw.app.main.domain.campus.schedule.service.dto.ScheduleDto;
import net.causw.app.main.domain.user.account.entity.user.User;

@Mapper(componentModel = "spring")
public interface ScheduleDtoMapper {

	ScheduleDtoMapper INSTANCE = Mappers.getMapper(ScheduleDtoMapper.class);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "creator", source = "user")
	ScheduleDto toScheduleDto(ScheduleRequest request, User user);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "creator", ignore = true)
	ScheduleDto toScheduleDto(ScheduleRequest request);

	ScheduleResponse toScheduleResponse(ScheduleDto dto);

	default ScheduleCategory toScheduleCategory(ScheduleType type) {
		return ScheduleCategory.from(type);
	}

	ScheduleResponse toScheduleResponse(ScheduleCalendarDto dto);

	default ScheduleListResponse toScheduleListResponse(List<ScheduleCalendarDto> dtoList) {
		List<ScheduleResponse> data = dtoList.stream()
			.map(this::toScheduleResponse)
			.toList();

		return ScheduleListResponse.builder()
			.count(dtoList.size())
			.data(data)
			.build();
	}
}