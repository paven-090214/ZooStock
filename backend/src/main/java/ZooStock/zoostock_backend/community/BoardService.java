package ZooStock.zoostock_backend.community;

import ZooStock.zoostock_backend.community.dto.BoardDetailResponse;
import ZooStock.zoostock_backend.community.dto.BoardListResponse;
import ZooStock.zoostock_backend.community.dto.BoardRequest;
import ZooStock.zoostock_backend.community.dto.LikeResponse;
import ZooStock.zoostock_backend.community.exception.BoardErrorCode;
import ZooStock.zoostock_backend.community.exception.BoardException;
import ZooStock.zoostock_backend.member.MemberEntity;
import ZooStock.zoostock_backend.member.MemberRepository;
import ZooStock.zoostock_backend.member.RoleType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RequiredArgsConstructor
@Service
public class BoardService {

    private static final int PAGE_SIZE = 10;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_CONTENT_LENGTH = 5000;

    private final BoardRepository boardRepository;
    private final BoardLikeRepository boardLikeRepository;
    private final CommentRepository commentRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Page<BoardListResponse> getBoards(int page) {

        if (page <= 0)
            throw new BoardException(BoardErrorCode.INVALID_PAGE);

        Pageable pageable = PageRequest.of(
                page - 1,
                PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "boardId")
        );

        Page<BoardEntity> boardPage = boardRepository.findAll(pageable);

        List<Long> memberUidList = boardPage.getContent()
                .stream()
                .map(board -> board.getMemberUid())
                .distinct()
                .toList();

        Map<Long, String> memberNameMap = new HashMap<>();

        for (MemberEntity member : memberRepository.findAllById(memberUidList)) {
            memberNameMap.put(member.getMemberUid(), member.getMemberName());
        }

        return boardPage.map(
                board -> new BoardListResponse(
                        board.getBoardId(),
                        board.getTitle(),
                        memberNameMap.getOrDefault(board.getMemberUid(), "알 수 없음"),
                        board.getViewCount(),
                        boardLikeRepository.countByBoardId(board.getBoardId()),
                        commentRepository.countByBoardId(board.getBoardId()),
                        board.getBoardCreatedAt()
                )
        );
    }

    @Transactional
    public BoardDetailResponse getBoard(Long boardId) {

        if (boardRepository.increaseViewCount(boardId) == 0)
            throw new BoardException(BoardErrorCode.BOARD_NOT_FOUND);

        BoardEntity board = boardRepository.findById(boardId)
                .orElseThrow(() -> new BoardException(BoardErrorCode.BOARD_NOT_FOUND));

        return toDetailResponse(board);
    }

    @Transactional
    public BoardDetailResponse createBoard(Long memberUid, BoardRequest request) {

        validateBoard(request);

        if (!memberRepository.existsById(memberUid))
            throw new BoardException(BoardErrorCode.MEMBER_NOT_FOUND);

        BoardEntity board = new BoardEntity(
                memberUid,
                request.title().trim(),
                request.content(),
                new Date()
        );
        board.setViewCount(0L);

        boardRepository.save(board);

        return toDetailResponse(board);
    }

    @Transactional
    public BoardDetailResponse updateBoard(Long memberUid, Long boardId, BoardRequest request) {

        validateBoard(request);

        BoardEntity board = boardRepository.findById(boardId)
                .orElseThrow(() -> new BoardException(BoardErrorCode.BOARD_NOT_FOUND));

        if (!board.getMemberUid().equals(memberUid))
            throw new BoardException(BoardErrorCode.FORBIDDEN);

        board.setTitle(request.title().trim());
        board.setContent(request.content());

        return toDetailResponse(board);
    }

    @Transactional
    public void deleteBoard(Long memberUid, Long boardId) {

        BoardEntity board = boardRepository.findById(boardId)
                .orElseThrow(() -> new BoardException(BoardErrorCode.BOARD_NOT_FOUND));

        if (!board.getMemberUid().equals(memberUid) && !isAdmin(memberUid))
            throw new BoardException(BoardErrorCode.FORBIDDEN);

        // 좋아요, 댓글은 DB의 ON DELETE CASCADE로 함께 삭제된다.
        boardRepository.delete(board);
    }

    @Transactional(readOnly = true)
    public LikeResponse getLike(Long memberUid, Long boardId) {

        if (!boardRepository.existsById(boardId))
            throw new BoardException(BoardErrorCode.BOARD_NOT_FOUND);

        return new LikeResponse(
                boardLikeRepository.existsByBoardIdAndMemberUid(boardId, memberUid),
                boardLikeRepository.countByBoardId(boardId)
        );
    }

    @Transactional
    public LikeResponse toggleLike(Long memberUid, Long boardId) {

        if (!boardRepository.existsById(boardId))
            throw new BoardException(BoardErrorCode.BOARD_NOT_FOUND);

        Optional<BoardLikeEntity> like =
                boardLikeRepository.findByBoardIdAndMemberUid(boardId, memberUid);

        boolean liked;

        if (like.isPresent()) {
            boardLikeRepository.delete(like.get());
            liked = false;
        } else {
            boardLikeRepository.save(new BoardLikeEntity(memberUid, boardId));
            liked = true;
        }

        boardLikeRepository.flush();

        return new LikeResponse(
                liked,
                boardLikeRepository.countByBoardId(boardId)
        );
    }

    private void validateBoard(BoardRequest request) {

        if (request == null ||
                request.title() == null ||
                request.title().isBlank() ||
                request.content() == null ||
                request.content().isBlank()
        ) {
            throw new BoardException(BoardErrorCode.EMPTY_INPUT);
        }

        if (request.title().trim().length() > MAX_TITLE_LENGTH)
            throw new BoardException(BoardErrorCode.TITLE_TOO_LONG);

        if (request.content().length() > MAX_CONTENT_LENGTH)
            throw new BoardException(BoardErrorCode.CONTENT_TOO_LONG);
    }

    private boolean isAdmin(Long memberUid) {
        return memberRepository.findById(memberUid)
                .map(member -> member.getRole() == RoleType.ADMIN)
                .orElse(false);
    }

    private BoardDetailResponse toDetailResponse(BoardEntity board) {

        String memberName = memberRepository.findById(board.getMemberUid())
                .map(member -> member.getMemberName())
                .orElse("알 수 없음");

        return new BoardDetailResponse(
                board.getBoardId(),
                board.getMemberUid(),
                memberName,
                board.getTitle(),
                board.getContent(),
                board.getViewCount(),
                boardLikeRepository.countByBoardId(board.getBoardId()),
                board.getBoardCreatedAt()
        );
    }
}
