package ZooStock.zoostock_backend.chat.dto;

import java.util.Date;

public record ChatResponse(
        String memberName,
        String content,
        Date sentAt
) {
}
