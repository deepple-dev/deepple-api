package kr.co.deepple.feed.domain;

import java.util.Set;
import lombok.NonNull;

public record FeedViewer(long authorId, @NonNull Set<Long> blockRelatedMemberIds) {

  public static FeedViewer of(FeedAuthor me, Set<Long> blockRelatedMemberIds) {
    return new FeedViewer(me.getId(), Set.copyOf(blockRelatedMemberIds));
  }

  public boolean canSeeAuthor(FeedAuthorStatus author) {
    if (author.isOfficial()) {
      return true;
    }
    if (!author.isActive()) {
      return false;
    }
    return !isBlockedWith(author);
  }

  public boolean isBlockedWith(FeedAuthorStatus author) {
    if (author.isOfficial()) {
      return false;
    }
    return blockRelatedMemberIds.contains(author.getMemberId());
  }
}
