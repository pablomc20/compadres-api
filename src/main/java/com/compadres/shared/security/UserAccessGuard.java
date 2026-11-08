package com.compadres.shared.security;

import java.util.Collection;
import java.util.UUID;

import com.compadres.shared.exception.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Reglas de acceso a los datos de un usuario.
 * <p>
 * La gestión de clientes (alta, edición, baja y listado) es exclusiva del personal
 * ({@code EMPLOYEE}); el resto de operaciones solo puede verlas el propio titular.
 */
@Component
public class UserAccessGuard {

    public boolean isEmployee() {
        UserPrincipal principal = currentPrincipal();
        return principal != null && principal.isEmployee();
    }

    public boolean isOwner(UUID userId) {
        UserPrincipal principal = currentPrincipal();
        return principal != null && userId.equals(principal.userId());
    }

    /**
     * Exige que quien llama sea el personal o el propio titular de la cuenta.
     */
    public void requireEmployeeOrOwner(UUID userId) {
        requireEmployeeOrOwner(userId, "No cuenta con los permisos necesarios para consultar la información de otro usuario.");
    }

    /**
     * Exige que quien llama sea el personal o el propio titular de la cuenta,
     * con un mensaje de error acorde al recurso protegido.
     */
    public void requireEmployeeOrOwner(UUID userId, String errorMessage) {
        if (isEmployee() || isOwner(userId)) {
            return;
        }
        throw new ForbiddenException(errorMessage);
    }

    /**
     * Exige que quien llama sea personal o uno de los participantes del proyecto.
     * Se usa para proteger recursos derivados del proyecto, como contratos y pagos.
     */
    public void requireEmployeeOrParticipant(Collection<UUID> participantIds, String errorMessage) {
        UserPrincipal principal = currentPrincipal();
        if (principal != null && (principal.isEmployee() || participantIds.contains(principal.userId()))) {
            return;
        }
        throw new ForbiddenException(errorMessage);
    }

    private UserPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getPrincipal() instanceof UserPrincipal principal ? principal : null;
    }
}
