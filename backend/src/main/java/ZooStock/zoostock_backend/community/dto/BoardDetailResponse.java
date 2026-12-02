package ZooStock.zoostock_backend.community.dto;

import java.util.Date;

public record BoardDetailResponse(
        Long boardId,
        Long memberUid,
        String memberName,
        String title,
        String content,
        Long viewCount,
        Long likeCount,
        Date boardCreatedAt
) {
}
