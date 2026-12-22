package net.causw.app.main.domain.community.board.service.dto.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;

import net.causw.app.main.domain.community.board.entity.BoardConfig;
import net.causw.app.main.domain.community.board.entity.BoardReadScope;
import net.causw.app.main.domain.community.board.entity.BoardVisibility;
import net.causw.app.main.domain.community.board.entity.BoardWriteScope;
import net.causw.app.main.domain.community.board.service.dto.request.BoardConfigPart;
import net.causw.app.main.domain.user.account.enums.user.Department;

class BoardConfigPartMapperTest {

	private final BoardConfigPartMapper mapper = Mappers.getMapper(BoardConfigPartMapper.class);

	@ParameterizedTest(name = "isAnonymous={0}, isNotice={1}")
	@CsvSource({"true, false", "false, true"})
	@DisplayName("게시판 설정 엔티티를 DTO로 변환하면 익명·공지 여부를 포함한 설정 값을 그대로 유지한다")
	void givenBoardConfig_whenFromEntity_thenKeepConfigValues(boolean isAnonymous, boolean isNotice) {
		// given
		BoardConfig boardConfig = BoardConfig.of(
			"board-1", isAnonymous, BoardReadScope.BOTH, BoardWriteScope.ONLY_ADMIN, isNotice,
			BoardVisibility.HIDDEN, 10, "학생회", "image-1", Set.of(Department.SCHOOL_OF_SW));

		// when
		BoardConfigPart result = mapper.fromEntity(boardConfig);

		// then
		assertThat(result).isEqualTo(new BoardConfigPart(
			isAnonymous, BoardReadScope.BOTH, BoardWriteScope.ONLY_ADMIN, isNotice,
			BoardVisibility.HIDDEN, "학생회", "image-1", Set.of(Department.SCHOOL_OF_SW)));
	}
}
