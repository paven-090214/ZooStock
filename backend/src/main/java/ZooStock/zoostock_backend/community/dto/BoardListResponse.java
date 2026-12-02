package ZooStock.zoostock_backend.community.dto;

import java.util.Date;

public record BoardListResponse(
        Long boardId,
        String title,
        String memberName,
        Long viewCount,
        Long likeCount,
        Long commentCount,
        Date boardCreatedAt
) {
}
