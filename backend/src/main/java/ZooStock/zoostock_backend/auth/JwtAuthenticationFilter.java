package ZooStock.zoostock_backend.auth;

import ZooStock.zoostock_backend.global.code.BaseErrorCode;
import ZooStock.zoostock_backend.global.code.GeneralErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@RequiredArgsConstructor
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        String method = request.getMethod();

        // 회원가입·로그인은 JWT 없이 허용
        boolean publicAuth = "POST".equals(method)
                && (
                path.equals("/login")
                        || path.equals("/signup")
        );

        // 공개 조회만 허용
        boolean publicRead = "GET".equals(method)
                && (
                path.equals("/token")
                        || path.equals("/token/all")
                        || path.equals("/token/search")
                        || path.matches("/token/search/[0-9]+")
                        || path.equals("/board")
                        || path.matches("/board/[0-9]+")
                        || path.matches("/board/[0-9]+/comments")
                        || path.matches("/token/[0-9]+")
                        ||path.equals("/ranking")
                        || path.equals(("/chat"))
                        || path.equals("/ws")
        );

        // Swagger 화면과 API 문서
        boolean swagger = "GET".equals(method)
                && (
                path.equals("/swagger-ui.html")
                        || path.startsWith("/swagger-ui/")
                        || path.equals("/v3/api-docs")
                        || path.startsWith("/v3/api-docs/")
        );

        // true: JWT 검증 생략 / false: 기존 JWT 검증 실행
        return publicAuth || publicRead || swagger;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorization = request.getHeader("authorization");

        if (authorization == null ||
                !authorization.startsWith("Bearer ")
        ) {
            sendUnauthorized(response, GeneralErrorCode.TOKEN_MISSING);
            return;
        }

        String memberToken = authorization.substring(7);
        Long memberUid;
        String path = request.getServletPath();

        try {
            memberUid = jwtProvider.getMemberUid(memberToken);
            request.setAttribute("memberUid", memberUid);
        } catch (JwtException | IllegalArgumentException e) {
            sendUnauthorized(response, GeneralErrorCode.TOKEN_INVALID);
            return;
        }

        filterChain.doFilter(request, response);
    }

    // 필터는 @RestControllerAdvice 밖이라 ApiResponse 형식 JSON을 직접 쓴다.
    private void sendUnauthorized(HttpServletResponse response, BaseErrorCode code) throws IOException {
        response.setStatus(code.getStatus().value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                "{\"isSuccess\":false,\"code\":\"" + code.getCode()
                        + "\",\"message\":\"" + code.getMessage() + "\",\"result\":null}"
        );
    }

}