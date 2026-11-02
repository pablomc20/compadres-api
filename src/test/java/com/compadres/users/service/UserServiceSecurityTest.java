package com.compadres.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.security.UserAccessGuard;
import com.compadres.shared.security.UserPrincipal;
import com.compadres.users.dto.CreateUserRequest;
import com.compadres.users.dto.PatchUserRequest;
import com.compadres.users.dto.UserDetailsResponse;
import com.compadres.users.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Spy
    private UserAccessGuard userAccessGuard = new UserAccessGuard();

    @InjectMocks
    private UserService userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Un CLIENTE no puede consultar los datos de otro usuario")
    void clientCannotReadAnotherUser() {
        authenticateAs(clientPrincipal());

        assertThatThrownBy(() -> userService.getUserDetailsById(UUID.randomUUID().toString()))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("No cuenta con los permisos necesarios");
    }

    @Test
    @DisplayName("Un CLIENTE sí puede consultar sus propios datos")
    void clientCanReadOwnData() {
        UUID ownId = UUID.randomUUID();
        authenticateAs(clientPrincipal(ownId));
        when(userRepository.findUserDetailsById(ownId)).thenReturn(Optional.of(UserDetailsResponse.builder()
                .email("cliente@compadres.com")
                .build()));

        var response = userService.getUserDetailsById(ownId.toString());

        assertThat(response.email()).isEqualTo("cliente@compadres.com");
    }

    @Test
    @DisplayName("El EMPLOYEE puede consultar los datos de cualquier usuario")
    void employeeCanReadAnyUser() {
        UUID otherId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findUserDetailsById(otherId)).thenReturn(Optional.of(UserDetailsResponse.builder()
                .email("otro@compadres.com")
                .build()));

        var response = userService.getUserDetailsById(otherId.toString());

        assertThat(response.email()).isEqualTo("otro@compadres.com");
    }

    @Test
    @DisplayName("Un CLIENTE no puede consultar las direcciones de otro usuario")
    void clientCannotReadAnotherUserAddresses() {
        authenticateAs(clientPrincipal());

        assertThatThrownBy(() -> userService.getUserAddresses(UUID.randomUUID().toString()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("La gestión de clientes exige el rol EMPLOYEE (anotación @PreAuthorize)")
    void managementOperationsRequireEmployeeRole() throws Exception {
        assertProtected("getAllClients");
        assertProtected("createUser", CreateUserRequest.class);
        assertProtected("patchUser", String.class, PatchUserRequest.class);
        assertProtected("deleteUser", String.class);
    }

    private void assertProtected(String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = UserService.class.getMethod(methodName, parameterTypes);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertThat(preAuthorize)
                .as("UserService.%s debe estar protegido con @PreAuthorize", methodName)
                .isNotNull();
        assertThat(preAuthorize.value()).isEqualTo("hasRole('EMPLOYEE')");
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private UserPrincipal clientPrincipal() {
        return clientPrincipal(UUID.randomUUID());
    }

    private UserPrincipal clientPrincipal(UUID userId) {
        return new UserPrincipal(
                userId,
                "cliente@compadres.com",
                "secret",
                true,
                "CLIENT",
                UUID.randomUUID(),
                "Cliente Externo",
                "5511111111",
                null,
                false,
                false);
    }

    private UserPrincipal employeePrincipal() {
        return new UserPrincipal(
                UUID.randomUUID(),
                "admin@compadres.com",
                "secret",
                true,
                "EMPLOYEE",
                UUID.randomUUID(),
                "Admin Staff",
                "5599887766",
                null,
                true,
                true);
    }
}
