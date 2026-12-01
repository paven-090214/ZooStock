package ZooStock.zoostock_backend.chat;

import ZooStock.zoostock_backend.chat.dto.ChatRequest;
import ZooStock.zoostock_backend.chat.dto.ChatResponse;
import ZooStock.zoostock_backend.chat.exception.ChatErrorCode;
import ZooStock.zoostock_backend.chat.exception.ChatException;
import ZooStock.zoostock_backend.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatRepository chatRepository;
    private final MemberRepository memberRepository;

    public ChatResponse sendChat(Long memberUid, ChatRequest request) {

        if (request.content() == null || request.content().isBlank())
            throw new ChatException(ChatErrorCode.CONTENT_EMPTY);

        if (request.content().length() > 255)
            throw new ChatException(ChatErrorCode.CONTENT_OVERFLOW);

        String memberName = memberRepository.findById(memberUid)
                .map(
                        member -> member.getMemberName()
                )
                .orElseThrow(
                () -> new ChatException(ChatErrorCode.NOT_FOUND_MEMBER)
        );

        Date now = new Date();

        ChatEntity entity = new ChatEntity(
                null,
                memberUid,
                request.content(),
                now
        );

        chatRepository.save(entity);

        return new ChatResponse(
                memberName,
                request.content(),
                now
        );
    }

    public List<ChatResponse> getRecentChats() {

        List<ChatEntity> list = chatRepository.findTop50ByOrderBySentAtDesc();

        return list.stream().map(
                chat -> {
                    String name = memberRepository
                            .findById(chat.getMemberUid())
                            .map(member -> member.getMemberName())
                            .orElseThrow(
                                    () -> new ChatException(ChatErrorCode.NOT_FOUND_MEMBER)
                            );
                    return chat.toChatResponse(
                            name,
                            chat.getContent(),
                            chat.getSentAt()
                    );
                }
        )
                .toList();
    }

}
