package ZooStock.zoostock_backend.community.dto;

import java.util.Date;

public record CommentResponse(
        Long commentId,
        Long boardId,
        Long memberUid,
        String memberName,
        String content,
        Long parentCommentId,
        Date createdAt
) {
}
