package com.compadres.users.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.security.UserAccessGuard;
import com.compadres.users.dto.AddressRequest;
import com.compadres.users.dto.AddressResponse;
import com.compadres.users.dto.CreateUserRequest;
import com.compadres.users.dto.PatchUserRequest;
import com.compadres.users.dto.UpdateUserSignatureRequest;
import com.compadres.users.dto.UserClientResponse;
import com.compadres.users.dto.UserDetailsResponse;
import com.compadres.users.dto.UserIdResponse;
import com.compadres.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserAccessGuard userAccessGuard;

    @Transactional(readOnly = true)
    public UserDetailsResponse getUserDetailsById(String rawId) {
        UUID userId = parseUuid(rawId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        return userRepository.findUserDetailsById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawId));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<UserClientResponse> getAllClients() {
        return userRepository.findAllClients();
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public UserIdResponse createUser(CreateUserRequest request) {
        String email = normalizeNullable(request.email());
        String phone = normalizeNullable(request.phone());
        if (email == null && phone == null) {
            throw new DataValidationException("Se requiere al menos correo electrónico o teléfono para registrar al cliente.");
        }

        String personType = resolvePersonType(request.personType());
        if (personType == null) {
            personType = "FISICA";
        }

        try {
            UUID userId = userRepository.createPreRegisteredClient(
                    email,
                    phone,
                    request.legalRepresentative().trim(),
                    normalizeNullable(request.taxId()),
                    personType,
                    normalizeNullable(request.legalName()));
            return new UserIdResponse(userId.toString());
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException("El correo electrónico o teléfono ya está registrado para otro usuario.");
        }
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public UserIdResponse patchUser(String rawId, PatchUserRequest request) {
        UUID userId = parseUuid(rawId, "ID de usuario inválido");
        UserRepository.AccountState account = userRepository.findAccountState(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawId));
        userAccessGuard.requireCanManageUser(account.role());

        String email = normalizeNullable(request.email());
        if (account.enabled() && email != null) {
            log.info("El correo del usuario {} no puede sobrescribirse porque la cuenta ya está habilitada", userId);
            throw new DataValidationException("El correo electrónico no puede actualizarse porque el usuario ya está habilitado.");
        }

        String encodedPassword = null;
        if (request.password() != null && !request.password().isBlank()) {
            encodedPassword = passwordEncoder.encode(request.password());
        }

        String personType = resolvePersonType(request.personType());

        try {
            int updated = userRepository.patchUserAndDetails(
                    userId,
                    email,
                    encodedPassword,
                    normalizeNullable(request.phone()),
                    normalizeNullable(request.legalRepresentative()),
                    normalizeNullable(request.taxId()),
                    personType,
                    normalizeNullable(request.legalName()),
                    userAccessGuard.isAdmin());
            if (updated == 0) {
                throw new ForbiddenException(UserAccessGuard.MANAGE_STAFF_FORBIDDEN_MESSAGE);
            }
            return new UserIdResponse(userId.toString());
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException("El correo electrónico o teléfono ya está registrado por otro usuario.");
        }
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void deleteUser(String rawId) {
        UUID userId = parseUuid(rawId, "ID de usuario inválido");
        UserRepository.AccountState account = userRepository.findAccountState(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawId));
        userAccessGuard.requireCanManageUser(account.role());

        int updated = userRepository.softDeleteUser(userId, userAccessGuard.isAdmin());
        if (updated == 0) {
            throw new ForbiddenException(UserAccessGuard.MANAGE_STAFF_FORBIDDEN_MESSAGE);
        }
    }

    /**
     * Vincula una imagen de firma digital ({@code SIGNED}) al usuario indicado.
     * Puede invocarlo el personal ({@code EMPLOYEE}/{@code ADMIN}) o el propio titular.
     */
    @Transactional
    public void updateUserSignature(String rawUserId, UpdateUserSignatureRequest request) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(
                userId,
                "No cuenta con los permisos necesarios para actualizar la firma de otro usuario.");

        if (request.type() == null || !"SIGNED".equalsIgnoreCase(request.type().trim())) {
            throw new DataValidationException("El tipo de imagen para la firma debe ser SIGNED.");
        }

        if (!userRepository.existsActiveUserById(userId)) {
            throw new ResourceNotFoundException("Usuario no encontrado: " + rawUserId);
        }

        if (!userRepository.existsImageById(request.imageId())) {
            throw new ResourceNotFoundException("Imagen no encontrada: " + request.imageId());
        }

        userRepository.updateUserSignatureImage(userId, request.imageId());
    }

    // =========================================================================
    // DIRECCIONES DE USUARIO
    // =========================================================================
    @Transactional(readOnly = true)
    public List<AddressResponse> getUserAddresses(String rawUserId) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        ensureUserExists(userId, rawUserId);
        return userRepository.findAddressesByUserId(userId);
    }

    @Transactional(readOnly = true)
    public AddressResponse getUserAddressById(String rawUserId, String rawAddressId) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        UUID addressId = parseUuid(rawAddressId, "ID de dirección inválido");
        return userRepository.findAddressByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Dirección no encontrada para el usuario especificado."));
    }

    @Transactional
    public AddressResponse createUserAddress(String rawUserId, AddressRequest request) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        UUID userDetailId = userRepository.findUserDetailIdByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawUserId));
        String country = (request.country() != null && !request.country().isBlank())
                ? request.country().trim()
                : "México";
        return userRepository.createAddress(userDetailId, request, country);
    }

    @Transactional
    public AddressResponse updateUserAddress(String rawUserId, String rawAddressId, AddressRequest request) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        UUID addressId = parseUuid(rawAddressId, "ID de dirección inválido");
        UUID userDetailId = userRepository.findUserDetailIdByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawUserId));
        String country = (request.country() != null && !request.country().isBlank())
                ? request.country().trim()
                : "México";
        return userRepository.updateAddress(addressId, userDetailId, request, country)
                .orElseThrow(() -> new ResourceNotFoundException("Dirección no encontrada para el usuario especificado."));
    }

    @Transactional
    public void deleteUserAddress(String rawUserId, String rawAddressId) {
        UUID userId = parseUuid(rawUserId, "ID de usuario inválido");
        userAccessGuard.requireEmployeeOrOwner(userId);
        UUID addressId = parseUuid(rawAddressId, "ID de dirección inválido");
        UUID userDetailId = userRepository.findUserDetailIdByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + rawUserId));
        try {
            int deleted = userRepository.deleteAddress(addressId, userDetailId);
            if (deleted == 0) {
                throw new ResourceNotFoundException("Dirección no encontrada para el usuario especificado.");
            }
        } catch (DataIntegrityViolationException ex) {
            throw new DataValidationException(
                    "La dirección no se puede eliminar porque está asociada a una solicitud de proyecto.");
        }
    }

    private void ensureUserExists(UUID userId, String rawUserId) {
        if (userRepository.findUserDetailIdByUserId(userId).isEmpty()) {
            throw new ResourceNotFoundException("Usuario no encontrado: " + rawUserId);
        }
    }

    private UUID parseUuid(String rawId, String errorMessage) {
        try {
            return UUID.fromString(rawId);
        } catch (IllegalArgumentException ex) {
            throw new DataValidationException(errorMessage + ": " + rawId);
        }
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String resolvePersonType(String personType) {
        if (personType == null || personType.isBlank()) {
            return null;
        }
        String normalized = personType.trim().toUpperCase(Locale.ROOT);
        if (!"FISICA".equals(normalized) && !"MORAL".equals(normalized)) {
            throw new DataValidationException("El tipo de persona (personType) debe ser FISICA o MORAL.");
        }
        return normalized;
    }
}
