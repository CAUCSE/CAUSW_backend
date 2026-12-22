package net.causw.app.main.domain.community.vote.entity;

import java.util.ArrayList;
import java.util.List;

import net.causw.app.main.domain.community.post.entity.Post;
import net.causw.app.main.shared.entity.BaseEntity;

import com.querydsl.core.annotations.PropertyType;
import com.querydsl.core.annotations.QueryType;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Builder(access = AccessLevel.PROTECTED)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Table(name = "tb_vote")
public class Vote extends BaseEntity {
	private String title;
	private boolean allowAnonymous;
	private boolean allowMultiple;
	private boolean isEnd;

	@OneToMany(mappedBy = "vote", cascade = CascadeType.REMOVE, fetch = FetchType.LAZY)
	@Builder.Default
	private List<VoteOption> voteOptions = new ArrayList<>();

	// QPost ↔ QVote 정적 초기화 순환을 막기 위해 Q 클래스 생성에서만 제외한다. (JPA 매핑은 유지)
	@QueryType(PropertyType.NONE)
	@OneToOne(mappedBy = "vote", fetch = FetchType.EAGER)
	private Post post;

	public static Vote of(String title, boolean allowAnonymous, boolean allowMultiple, List<VoteOption> voteOptions,
		Post post) {
		return Vote.builder()
			.title(title)
			.allowAnonymous(allowAnonymous)
			.allowMultiple(allowMultiple)
			.voteOptions(voteOptions)
			.post(post)
			.build();
	}

	public void endVote() {
		this.isEnd = true;
	}

	public void restartVote() {
		this.isEnd = false;
	}
}
