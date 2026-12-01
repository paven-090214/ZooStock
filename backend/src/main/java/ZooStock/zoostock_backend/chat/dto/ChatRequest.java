package ZooStock.zoostock_backend.chat.dto;

import java.util.Date;

public record ChatRequest(
        Long chatId,
        Long memberUid,
        String content
) {
}
