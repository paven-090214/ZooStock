package ZooStock.zoostock_backend.community.dto;

public record CommentRequest(
        String content,
        Long parentCommentId
) {
}
