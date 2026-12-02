package ZooStock.zoostock_backend.chat;

import ZooStock.zoostock_backend.chat.dto.ChatRequest;
import ZooStock.zoostock_backend.chat.dto.ChatResponse;
import ZooStock.zoostock_backend.common.ApiResponse;
import ZooStock.zoostock_backend.global.code.BaseSuccessCode;
import ZooStock.zoostock_backend.global.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<ChatResponse>> sendChat(
            @RequestAttribute(value = "memberUid") Long memberUid,
            @RequestBody ChatRequest request
            ) {
        ChatResponse result = chatService.sendChat(memberUid, request);
        messagingTemplate.convertAndSend("/topic/chat", result);
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @GetMapping("/chat")
    public ResponseEntity<ApiResponse<List<ChatResponse>>> getRecentChats() {
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        List<ChatResponse> result = chatService.getRecentChats();
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }
}
