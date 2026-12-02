package ZooStock.zoostock_backend.community;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "comment")
@AllArgsConstructor
@NoArgsConstructor
public class CommentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "comment_id")
    private Long commentId;

    @Column(name = "content")
    private String content;

    @Column(name = "member_uid")
    private Long memberUid;

    @Column(name = "board_id")
    private Long boardId;

    @Column(name = "created_at")
    private Date createdAt;

    @Column(name = "parent_comment_id")
    private Long parentCommentId;
}
