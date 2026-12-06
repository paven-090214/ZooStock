package ZooStock.zoostock_backend.community.code;

import ZooStock.zoostock_backend.global.code.BaseSuccessCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BoardSuccessCode implements BaseSuccessCode {

    CREATE_SUCCESS(HttpStatus.CREATED, "BOARD201_1",
            "게시글을 작성했습니다."),
    UPDATE_SUCCESS(HttpStatus.OK, "BOARD200_2",
            "게시글을 수정했습니다."),
    DELETE_SUCCESS(HttpStatus.OK, "BOARD200_3",
            "게시글을 삭제했습니다."),
    LIKE_SUCCESS(HttpStatus.OK, "BOARD200_4",
            "좋아요를 눌렀습니다."),
    UNLIKE_SUCCESS(HttpStatus.OK, "BOARD200_5",
            "좋아요를 취소했습니다."),
    COMMENT_CREATE_SUCCESS(HttpStatus.CREATED, "BOARD201_2",
            "댓글을 작성했습니다."),
    COMMENT_DELETE_SUCCESS(HttpStatus.OK, "BOARD200_7",
            "댓글을 삭제했습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
