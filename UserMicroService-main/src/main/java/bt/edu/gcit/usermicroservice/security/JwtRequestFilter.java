package bt.edu.gcit.usermicroservice.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import bt.edu.gcit.usermicroservice.service.JWTUtil;
import org.springframework.stereotype.Component;

@Component
public class JwtRequestFilter extends OncePerRequestFilter {

    @Autowired
    private JWTUtil jwtUtil;

    @Autowired
    private UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        final String authorizationHeader = request.getHeader("Authorization");
        String username = null;
        String jwt = null;

        // 1. Extract JWT from Authorization Header
        if (authorizationHeader != null && authorizationHeader.trim().startsWith("Bearer ")) {
            jwt = authorizationHeader.substring(7).trim();
            System.out.println("[JWT Filter] Token extracted from Authorization Header.");
        }

        // 2. Fallback: Extract from Cookie if Gateway stripped the header
        if (jwt == null && request.getCookies() != null) {
            for (var cookie : request.getCookies()) {
                if ("JWT-TOKEN".equals(cookie.getName()) || "jwt".equals(cookie.getName())) {
                    jwt = cookie.getValue();
                    System.out.println("[JWT Filter] Token extracted from Session Cookie: " + cookie.getName());
                    break;
                }
            }
        }

        // 3. Extract username from valid token strings
        if (jwt != null && !jwt.isEmpty()) {
            try {
                username = jwtUtil.extractUsername(jwt);
                System.out.println("[JWT Filter] Target username found in token payload: " + username);
            } catch (Exception e) {
                System.err.println("[JWT Filter] Failed to extract username claim: " + e.getMessage());
            }
        }

        // 4. Set security context manually
        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            UserDetails userDetails = this.userDetailsService.loadUserByUsername(username);

            if (jwtUtil.validateToken(jwt, userDetails)) {
                // We pass userDetails.getAuthorities() directly to match your "Admin" role
                // configuration
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());

                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);

                System.out.println("[JWT Filter] SUCCESS! Authenticated user: " + username
                        + " with granted authorities: " + userDetails.getAuthorities());
            } else {
                System.err.println("[JWT Filter] FAILURE: Token validation failed constraints for user: " + username);
            }
        }

        chain.doFilter(request, response);
    }
}