package ZooStock.zoostock_backend.community.exception;

import ZooStock.zoostock_backend.global.code.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BoardErrorCode implements BaseErrorCode {

    EMPTY_INPUT(HttpStatus.BAD_REQUEST, "BOARD400_1",
            "제목과 내용을 입력해주세요."),
    TITLE_TOO_LONG(HttpStatus.BAD_REQUEST, "BOARD400_2",
            "제목은 100자까지 입력할 수 있습니다."),
    CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "BOARD400_3",
            "내용은 5000자까지 입력할 수 있습니다."),
    INVALID_PAGE(HttpStatus.BAD_REQUEST, "BOARD400_4",
            "존재하지 않는 페이지 입니다."),
    EMPTY_COMMENT(HttpStatus.BAD_REQUEST, "BOARD400_5",
            "댓글 내용을 입력해주세요."),
    COMMENT_TOO_LONG(HttpStatus.BAD_REQUEST, "BOARD400_6",
            "댓글은 500자까지 입력할 수 있습니다."),
    INVALID_PARENT_COMMENT(HttpStatus.BAD_REQUEST, "BOARD400_7",
            "답글을 달 수 없는 댓글입니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "BOARD403_1",
            "작성자만 수정하거나 삭제할 수 있습니다."),
    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD404_1",
            "게시글을 찾을 수 없습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD404_2",
            "댓글을 찾을 수 없습니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "BOARD404_3",
            "회원의 정보를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
