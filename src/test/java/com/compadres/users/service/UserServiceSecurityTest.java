package com.compadres.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

import com.compadres.projects.model.ImageType;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.security.UserAccessGuard;
import com.compadres.shared.security.UserPrincipal;
import com.compadres.users.dto.CreateUserRequest;
import com.compadres.users.dto.PatchUserRequest;
import com.compadres.users.dto.UpdateUserSignatureRequest;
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

    @Test
    @DisplayName("Un CLIENTE no puede actualizar la firma de otro usuario")
    void clientCannotUpdateAnotherUserSignature() {
        authenticateAs(clientPrincipal());
        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(UUID.randomUUID())
                .type("SIGNED")
                .build();

        assertThatThrownBy(() -> userService.updateUserSignature(UUID.randomUUID().toString(), request))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("firma");
    }

    @Test
    @DisplayName("Un CLIENTE sí puede vincular su propia firma con tipo SIGNED")
    void clientCanUpdateOwnSignature() {
        UUID ownId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        authenticateAs(clientPrincipal(ownId));
        when(userRepository.existsActiveUserById(ownId)).thenReturn(true);
        when(userRepository.existsImageById(imageId)).thenReturn(true);

        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(imageId)
                .type("SIGNED")
                .build();

        userService.updateUserSignature(ownId.toString(), request);

        verify(userRepository).updateUserSignatureImage(ownId, imageId);
    }

    @Test
    @DisplayName("Un EMPLOYEE o ADMIN puede vincular la firma de cualquier usuario")
    void employeeOrAdminCanUpdateAnyUserSignature() {
        UUID targetUserId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        authenticateAs(adminPrincipal());
        when(userRepository.existsActiveUserById(targetUserId)).thenReturn(true);
        when(userRepository.existsImageById(imageId)).thenReturn(true);

        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(imageId)
                .type("SIGNED")
                .build();

        userService.updateUserSignature(targetUserId.toString(), request);

        verify(userRepository).updateUserSignatureImage(targetUserId, imageId);
    }

    @Test
    @DisplayName("updateUserSignature rechaza tipos distintos a SIGNED")
    void updateUserSignatureRejectsNonSignedType() {
        UUID ownId = UUID.randomUUID();
        authenticateAs(clientPrincipal(ownId));

        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(UUID.randomUUID())
                .type("INITIAL")
                .build();

        assertThatThrownBy(() -> userService.updateUserSignature(ownId.toString(), request))
                .isInstanceOf(DataValidationException.class)
                .hasMessageContaining("SIGNED");
    }

    @Test
    @DisplayName("updateUserSignature lanza ResourceNotFoundException si el usuario no existe")
    void updateUserSignatureRejectsMissingUser() {
        UUID targetUserId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.existsActiveUserById(targetUserId)).thenReturn(false);

        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(UUID.randomUUID())
                .type("SIGNED")
                .build();

        assertThatThrownBy(() -> userService.updateUserSignature(targetUserId.toString(), request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("updateUserSignature lanza ResourceNotFoundException si la imagen no existe")
    void updateUserSignatureRejectsMissingImage() {
        UUID targetUserId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.existsActiveUserById(targetUserId)).thenReturn(true);
        when(userRepository.existsImageById(imageId)).thenReturn(false);

        UpdateUserSignatureRequest request = UpdateUserSignatureRequest.builder()
                .imageId(imageId)
                .type("SIGNED")
                .build();

        assertThatThrownBy(() -> userService.updateUserSignature(targetUserId.toString(), request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("ImageType soporta el valor SIGNED")
    void imageTypeIncludesSigned() {
        assertThat(ImageType.fromValue("SIGNED")).isEqualTo(ImageType.SIGNED);
        assertThat(ImageType.fromValue("signed")).isEqualTo(ImageType.SIGNED);
    }

    private void assertProtected(String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = UserService.class.getMethod(methodName, parameterTypes);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertThat(preAuthorize)
                .as("UserService.%s debe estar protegido con @PreAuthorize", methodName)
                .isNotNull();
        assertThat(preAuthorize.value()).isEqualTo("hasRole('EMPLOYEE')");
    }

    // -------------------------------------------------------------------------
    // Gestión de cuentas del personal: EMPLOYEE solo gestiona CLIENT; ADMIN gestiona a todos
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Un EMPLOYEE puede modificar la cuenta de un CLIENTE")
    void employeeCanPatchClient() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(false, "CLIENT")));
        when(passwordEncoder.encode("NuevaClave123")).thenReturn("hash");
        when(userRepository.patchUserAndDetails(eq(targetId), any(), eq("hash"), any(), any(), any(), any(), any(), eq(false)))
                .thenReturn(1);

        userService.patchUser(targetId.toString(), PatchUserRequest.builder().password("NuevaClave123").build());

        verify(userRepository).patchUserAndDetails(eq(targetId), any(), eq("hash"), any(), any(), any(), any(), any(), eq(false));
    }

    @Test
    @DisplayName("Un EMPLOYEE no puede modificar la contraseña de un ADMIN")
    void employeeCannotPatchAdmin() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "ADMIN")));

        assertThatThrownBy(() -> userService.patchUser(targetId.toString(),
                PatchUserRequest.builder().password("Hackeada123").build()))
                .isInstanceOf(ForbiddenException.class);

        verify(userRepository, never()).patchUserAndDetails(any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @DisplayName("Un EMPLOYEE no puede modificar la cuenta de otro EMPLOYEE")
    void employeeCannotPatchEmployee() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "EMPLOYEE")));

        assertThatThrownBy(() -> userService.patchUser(targetId.toString(),
                PatchUserRequest.builder().phone("5512345678").build()))
                .isInstanceOf(ForbiddenException.class);

        verify(userRepository, never()).patchUserAndDetails(any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @DisplayName("Un ADMIN sí puede modificar la cuenta de un EMPLOYEE")
    void adminCanPatchEmployee() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(adminPrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "EMPLOYEE")));
        when(userRepository.patchUserAndDetails(eq(targetId), any(), any(), eq("5512345678"), any(), any(), any(), any(), eq(true)))
                .thenReturn(1);

        userService.patchUser(targetId.toString(), PatchUserRequest.builder().phone("5512345678").build());

        verify(userRepository).patchUserAndDetails(eq(targetId), any(), any(), eq("5512345678"), any(), any(), any(), any(), eq(true));
    }

    @Test
    @DisplayName("Si la guardia SQL no actualiza filas (carrera de rol), patchUser responde 403")
    void patchUserForbiddenWhenSqlGuardBlocks() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(false, "CLIENT")));
        when(userRepository.patchUserAndDetails(eq(targetId), any(), any(), any(), any(), any(), any(), any(), eq(false)))
                .thenReturn(0);

        assertThatThrownBy(() -> userService.patchUser(targetId.toString(),
                PatchUserRequest.builder().phone("5512345678").build()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("Un EMPLOYEE puede dar de baja a un CLIENTE")
    void employeeCanDeleteClient() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "CLIENT")));
        when(userRepository.softDeleteUser(targetId, false)).thenReturn(1);

        userService.deleteUser(targetId.toString());

        verify(userRepository).softDeleteUser(targetId, false);
    }

    @Test
    @DisplayName("Un EMPLOYEE no puede dar de baja a un ADMIN")
    void employeeCannotDeleteAdmin() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "ADMIN")));

        assertThatThrownBy(() -> userService.deleteUser(targetId.toString()))
                .isInstanceOf(ForbiddenException.class);

        verify(userRepository, never()).softDeleteUser(any(), anyBoolean());
    }

    @Test
    @DisplayName("Un ADMIN sí puede dar de baja a un EMPLOYEE")
    void adminCanDeleteEmployee() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(adminPrincipal());
        when(userRepository.findAccountState(targetId))
                .thenReturn(Optional.of(new UserRepository.AccountState(true, "EMPLOYEE")));
        when(userRepository.softDeleteUser(targetId, true)).thenReturn(1);

        userService.deleteUser(targetId.toString());

        verify(userRepository).softDeleteUser(targetId, true);
    }

    @Test
    @DisplayName("Dar de baja una cuenta inexistente responde 404")
    void deleteUnknownUserReturnsNotFound() {
        UUID targetId = UUID.randomUUID();
        authenticateAs(employeePrincipal());
        when(userRepository.findAccountState(targetId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deleteUser(targetId.toString()))
                .isInstanceOf(ResourceNotFoundException.class);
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

    private UserPrincipal adminPrincipal() {
        return new UserPrincipal(
                UUID.randomUUID(),
                "superadmin@compadres.com",
                "secret",
                true,
                "ADMIN",
                UUID.randomUUID(),
                "Super Admin",
                "5599887700",
                null,
                true,
                true);
    }
}
