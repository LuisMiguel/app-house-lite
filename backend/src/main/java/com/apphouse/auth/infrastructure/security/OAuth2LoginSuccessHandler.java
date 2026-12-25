package com.apphouse.auth.infrastructure.security;

import com.apphouse.auth.domain.model.ClientRequestInfo;
import com.apphouse.auth.domain.model.GoogleIdentity;
import com.apphouse.auth.domain.model.AuthAccessDeniedException;
import com.apphouse.auth.domain.port.in.GoogleAuthenticationUseCase;
import com.apphouse.users.domain.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Completa el login OAuth2/OIDC tras obtener la identidad de Google: valida y provisiona con el
 * caso de uso de dominio; si el usuario queda aprobado guarda la sesión con su email como
 * principal y redirige; si se rechaza limpia el contexto, invalida la sesión y delega el 403
 * uniforme en el {@code @RestControllerAdvice}.
 */
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final String ROLE_USER = "ROLE_USER";

    private final GoogleAuthenticationUseCase googleAuthenticationUseCase;
    private final GoogleIdentityMapper identityMapper;
    private final SecurityContextRepository securityContextRepository;
    private final HandlerExceptionResolver handlerExceptionResolver;
    private final String successRedirectUri;

    public OAuth2LoginSuccessHandler(
            GoogleAuthenticationUseCase googleAuthenticationUseCase,
            GoogleIdentityMapper identityMapper,
            SecurityContextRepository securityContextRepository,
            HandlerExceptionResolver handlerExceptionResolver,
            String successRedirectUri) {
        this.googleAuthenticationUseCase = googleAuthenticationUseCase;
        this.identityMapper = identityMapper;
        this.securityContextRepository = securityContextRepository;
        this.handlerExceptionResolver = handlerExceptionResolver;
        this.successRedirectUri = successRedirectUri;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException {
        GoogleIdentity identity = toIdentity(authentication);
        ClientRequestInfo requestInfo = new ClientRequestInfo(
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        try {
            User user = googleAuthenticationUseCase.login(identity, requestInfo);
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    user.email(), null, List.of(new SimpleGrantedAuthority(ROLE_USER))));
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);
            response.sendRedirect(successRedirectUri);
        } catch (AuthAccessDeniedException ex) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            handlerExceptionResolver.resolveException(
                    request, response, null, new AccessDeniedException("Access denied"));
        }
    }

    private GoogleIdentity toIdentity(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidcUser) {
            return identityMapper.map(oidcUser.getClaims());
        }
        if (authentication != null && authentication.getPrincipal() instanceof OAuth2User oauth2User) {
            return identityMapper.map(oauth2User.getAttributes());
        }
        return identityMapper.map(Map.of());
    }
}
