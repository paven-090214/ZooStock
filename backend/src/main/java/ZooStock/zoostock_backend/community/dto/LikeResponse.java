package ZooStock.zoostock_backend.community.dto;

public record LikeResponse(
        boolean liked,
        Long likeCount
) {
}
