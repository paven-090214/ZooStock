package ZooStock.zoostock_backend.chat.exception;

import ZooStock.zoostock_backend.global.code.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ChatErrorCode implements BaseErrorCode {

    NOT_FOUND_MEMBER(HttpStatus.NOT_FOUND, "CHAT404_1",
            "회원을 찾을 수 없습니다."),
    CONTENT_EMPTY(HttpStatus.BAD_REQUEST, "CHAT400_1",
            "메세지가 비어있습니다."),
    CONTENT_OVERFLOW(HttpStatus.BAD_REQUEST, "CHAT400_2",
            "메세지의 최대 크기를 초과했습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

}
