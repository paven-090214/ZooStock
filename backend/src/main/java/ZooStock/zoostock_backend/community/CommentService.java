package ZooStock.zoostock_backend.community;

import ZooStock.zoostock_backend.community.dto.CommentRequest;
import ZooStock.zoostock_backend.community.dto.CommentResponse;
import ZooStock.zoostock_backend.community.exception.BoardErrorCode;
import ZooStock.zoostock_backend.community.exception.BoardException;
import ZooStock.zoostock_backend.member.MemberEntity;
import ZooStock.zoostock_backend.member.MemberRepository;
import ZooStock.zoostock_backend.member.RoleType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service
public class CommentService {

    private static final int MAX_CONTENT_LENGTH = 500;

    private final CommentRepository commentRepository;
    private final BoardRepository boardRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long boardId) {

        if (!boardRepository.existsById(boardId))
            throw new BoardException(BoardErrorCode.BOARD_NOT_FOUND);

        List<CommentEntity> commentList =
                commentRepository.findByBoardIdOrderByCreatedAtAscCommentIdAsc(boardId);

        List<Long> memberUidList = commentList.stream()
                .map(comment -> comment.getMemberUid())
                .distinct()
                .toList();

        Map<Long, String> memberNameMap = new HashMap<>();

        for (MemberEntity member : memberRepository.findAllById(memberUidList)) {
            memberNameMap.put(member.getMemberUid(), member.getMemberName());
        }

        return commentList.stream()
                .map(
                        comment -> toResponse(
                                comment,
                                memberNameMap.getOrDefault(comment.getMemberUid(), "알 수 없음")
                        )
                )
                .toList();
    }

    @Transactional
    public CommentResponse createComment(Long memberUid, Long boardId, CommentRequest request) {

        if (request == null || request.content() == null || request.content().isBlank())
            throw new BoardException(BoardErrorCode.EMPTY_COMMENT);

        if (request.content().length() > MAX_CONTENT_LENGTH)
            throw new BoardException(BoardErrorCode.COMMENT_TOO_LONG);

        if (!boardRepository.existsById(boardId))
            throw new BoardException(BoardErrorCode.BOARD_NOT_FOUND);

        String memberName = memberRepository.findById(memberUid)
                .map(member -> member.getMemberName())
                .orElseThrow(() -> new BoardException(BoardErrorCode.MEMBER_NOT_FOUND));

        // 답글은 같은 게시글의 댓글에만 달 수 있다. (답글의 답글은 막아서 1단계만 허용)
        if (request.parentCommentId() != null) {
            CommentEntity parent = commentRepository.findById(request.parentCommentId())
                    .orElseThrow(() -> new BoardException(BoardErrorCode.COMMENT_NOT_FOUND));

            if (!parent.getBoardId().equals(boardId) || parent.getParentCommentId() != null)
                throw new BoardException(BoardErrorCode.INVALID_PARENT_COMMENT);
        }

        CommentEntity comment = new CommentEntity(
                null,
                request.content(),
                memberUid,
                boardId,
                new Date(),
                request.parentCommentId()
        );

        commentRepository.save(comment);

        return toResponse(comment, memberName);
    }

    @Transactional
    public void deleteComment(Long memberUid, Long commentId) {

        CommentEntity comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BoardException(BoardErrorCode.COMMENT_NOT_FOUND));

        boolean admin = memberRepository.findById(memberUid)
                .map(member -> member.getRole() == RoleType.ADMIN)
                .orElse(false);

        if (!comment.getMemberUid().equals(memberUid) && !admin)
            throw new BoardException(BoardErrorCode.FORBIDDEN);

        // 답글은 DB의 ON DELETE CASCADE로 함께 삭제된다.
        commentRepository.delete(comment);
    }

    private CommentResponse toResponse(CommentEntity comment, String memberName) {
        return new CommentResponse(
                comment.getCommentId(),
                comment.getBoardId(),
                comment.getMemberUid(),
                memberName,
                comment.getContent(),
                comment.getParentCommentId(),
                comment.getCreatedAt()
        );
    }
}
