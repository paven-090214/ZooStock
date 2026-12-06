package ZooStock.zoostock_backend.global.code;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum GeneralErrorCode implements BaseErrorCode{

    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON500_1",
            "서버 내부에서 오류가 발생했습니다."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON400_1",
            "잘못된 요청입니다."),
    TOKEN_MISSING(HttpStatus.UNAUTHORIZED, "COMMON401_1",
            "JWT가 없습니다."),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "COMMON401_2",
            "JWT인증에 실패했습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON404_1",
            "요청한 주소를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "COMMON405_1",
            "지원하지 않는 요청 방식입니다."),
    CONFLICT(HttpStatus.CONFLICT, "COMMON409_1",
            "이미 처리된 요청입니다. 다시 시도해주세요."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "COMMON415_1",
            "지원하지 않는 요청 형식입니다.");


    private final HttpStatus status;
    private final String code;
    private final String message;
}
