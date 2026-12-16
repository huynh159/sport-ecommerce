package com.smart.sport.security;

import com.smart.sport.entity.UserStatus;
import com.smart.sport.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Token loi khong chan request ngay: route cong khai van chay,
 * route can dang nhap se tra 401 voi thong bao luu trong ERROR_ATTRIBUTE.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ERROR_ATTRIBUTE = "authError";

    private final JwtService jwt;
    private final UserRepository users;

    public JwtAuthFilter(JwtService jwt, UserRepository users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String error = authenticate(header.substring(7));
            if (error != null) {
                request.setAttribute(ERROR_ATTRIBUTE, error);
            }
        }
        chain.doFilter(request, response);
    }

    private String authenticate(String token) {
        try {
            Integer userId = jwt.verify(token).userId();
            UserRepository.Access access = users.findAccessById(userId).orElse(null);
            if (access == null) {
                return "Người dùng không tồn tại";
            }
            if (access.getStatus() == UserStatus.LOCKED) {
                return "Tài khoản của bạn đã bị khóa bởi Admin";
            }
            AuthUser user = new AuthUser(userId, access.getRole().name());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
            return null;
        } catch (RuntimeException e) {
            return "Token không hợp lệ hoặc đã hết hạn";
        }
    }
}
