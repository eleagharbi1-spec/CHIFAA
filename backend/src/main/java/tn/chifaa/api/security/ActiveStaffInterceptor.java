package tn.chifaa.api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.chifaa.api.error.ApiException;

/**
 * Back-office : à chaque requête, le compte doit encore exister, être actif et avoir
 * le rôle inscrit dans le jeton. Une désactivation prend effet tout de suite.
 */
@Component
public class ActiveStaffInterceptor implements HandlerInterceptor {

    private final JdbcClient db;

    public ActiveStaffInterceptor(JdbcClient db) {
        this.db = db;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return true;
        }
        // Spring Security ajoute d'autres autorités (FACTOR_BEARER…) : seul ROLE_xxx nous intéresse.
        String tokenRole = auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a != null && a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .findFirst().orElse("");
        if (Role.USER.name().equals(tokenRole)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Accès réservé à l'équipe");
        }
        String dbRole = db.sql("SELECT role FROM staff WHERE staff_id = :id AND active")
                .param("id", auth.getName())
                .query(String.class).optional().orElse(null);
        if (dbRole == null || !Role.fromDb(dbRole).name().equals(tokenRole)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Compte désactivé ou modifié : reconnectez-vous");
        }
        return true;
    }
}
