package ZooStock.zoostock_backend.chat;

import ZooStock.zoostock_backend.chat.dto.ChatResponse;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "chat")
@AllArgsConstructor
@NoArgsConstructor
public class ChatEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_id")
    private Long chatId;

    @Column(name = "member_uid")
    private Long memberUid;

    @Column(name = "content")
    private String content;

    @Column(name = "sent_at")
    private Date sentAt;

    public ChatResponse toChatResponse(
            String memberName,
            String content,
            Date date
    ) {
        return new ChatResponse(
                memberName,
                content,
                date
        );
    }

}

