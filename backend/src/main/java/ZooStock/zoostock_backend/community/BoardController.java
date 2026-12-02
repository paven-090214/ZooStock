package ZooStock.zoostock_backend.community;

import ZooStock.zoostock_backend.common.ApiResponse;
import ZooStock.zoostock_backend.community.code.BoardSuccessCode;
import ZooStock.zoostock_backend.community.dto.BoardDetailResponse;
import ZooStock.zoostock_backend.community.dto.BoardListResponse;
import ZooStock.zoostock_backend.community.dto.BoardRequest;
import ZooStock.zoostock_backend.community.dto.CommentRequest;
import ZooStock.zoostock_backend.community.dto.CommentResponse;
import ZooStock.zoostock_backend.community.dto.LikeResponse;
import ZooStock.zoostock_backend.global.code.BaseSuccessCode;
import ZooStock.zoostock_backend.global.code.GeneralSuccessCode;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
@RestController
public class BoardController {

    private final BoardService boardService;
    private final CommentService commentService;

    @GetMapping("/board")
    public ResponseEntity<ApiResponse<Page<BoardListResponse>>> getBoards(
            @RequestParam(value = "page", defaultValue = "1") int page
    ) {
        Page<BoardListResponse> result = boardService.getBoards(page);
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @GetMapping("/board/{boardId}")
    public ResponseEntity<ApiResponse<BoardDetailResponse>> getBoard(
            @PathVariable Long boardId
    ) {
        BoardDetailResponse result = boardService.getBoard(boardId);
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @PostMapping("/board")
    public ResponseEntity<ApiResponse<BoardDetailResponse>> createBoard(
            @RequestAttribute("memberUid") Long memberUid,
            @RequestBody BoardRequest request
    ) {
        BoardDetailResponse result = boardService.createBoard(memberUid, request);
        BaseSuccessCode code = BoardSuccessCode.CREATE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @PutMapping("/board/{boardId}")
    public ResponseEntity<ApiResponse<BoardDetailResponse>> updateBoard(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long boardId,
            @RequestBody BoardRequest request
    ) {
        BoardDetailResponse result = boardService.updateBoard(memberUid, boardId, request);
        BaseSuccessCode code = BoardSuccessCode.UPDATE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @DeleteMapping("/board/{boardId}")
    public ResponseEntity<ApiResponse<Void>> deleteBoard(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long boardId
    ) {
        boardService.deleteBoard(memberUid, boardId);
        BaseSuccessCode code = BoardSuccessCode.DELETE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, null));
    }

    @GetMapping("/board/{boardId}/like")
    public ResponseEntity<ApiResponse<LikeResponse>> getLike(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long boardId
    ) {
        LikeResponse result = boardService.getLike(memberUid, boardId);
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @PostMapping("/board/{boardId}/like")
    public ResponseEntity<ApiResponse<LikeResponse>> toggleLike(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long boardId
    ) {
        LikeResponse result = boardService.toggleLike(memberUid, boardId);
        BaseSuccessCode code = result.liked()
                ? BoardSuccessCode.LIKE_SUCCESS
                : BoardSuccessCode.UNLIKE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @GetMapping("/board/{boardId}/comments")
    public ResponseEntity<ApiResponse<List<CommentResponse>>> getComments(
            @PathVariable Long boardId
    ) {
        List<CommentResponse> result = commentService.getComments(boardId);
        BaseSuccessCode code = GeneralSuccessCode.REQUEST_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @PostMapping("/board/{boardId}/comments")
    public ResponseEntity<ApiResponse<CommentResponse>> createComment(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long boardId,
            @RequestBody CommentRequest request
    ) {
        CommentResponse result = commentService.createComment(memberUid, boardId, request);
        BaseSuccessCode code = BoardSuccessCode.COMMENT_CREATE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, result));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            @RequestAttribute("memberUid") Long memberUid,
            @PathVariable Long commentId
    ) {
        commentService.deleteComment(memberUid, commentId);
        BaseSuccessCode code = BoardSuccessCode.COMMENT_DELETE_SUCCESS;
        return ResponseEntity.status(code.getStatus())
                .body(ApiResponse.onSuccess(code, null));
    }
}
