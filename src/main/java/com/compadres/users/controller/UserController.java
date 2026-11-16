package com.compadres.users.controller;

import java.util.List;

import com.compadres.users.dto.AddressRequest;
import com.compadres.users.dto.AddressResponse;
import com.compadres.users.dto.CreateUserRequest;
import com.compadres.users.dto.PatchUserRequest;
import com.compadres.users.dto.UpdateUserSignatureRequest;
import com.compadres.users.dto.UserClientResponse;
import com.compadres.users.dto.UserDetailsResponse;
import com.compadres.users.dto.UserIdResponse;
import com.compadres.users.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/clients")
    public ResponseEntity<List<UserClientResponse>> getAllClients() {
        return ResponseEntity.ok(userService.getAllClients());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDetailsResponse> getUserDetailsById(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserDetailsById(id));
    }

    @PostMapping
    public ResponseEntity<UserIdResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUser(request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<UserIdResponse> patchUser(
            @PathVariable String id,
            @Valid @RequestBody PatchUserRequest request) {
        return ResponseEntity.ok(userService.patchUser(id, request));
    }

    @PatchMapping("/{userId}/signature")
    public ResponseEntity<Void> updateUserSignature(
            @PathVariable String userId,
            @Valid @RequestBody UpdateUserSignatureRequest request) {
        userService.updateUserSignature(userId, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    // =========================================================================
    // DIRECCIONES DEL USUARIO (/users/{id}/addresses)
    // =========================================================================
    @GetMapping("/{id}/addresses")
    public ResponseEntity<List<AddressResponse>> getUserAddresses(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserAddresses(id));
    }

    @GetMapping("/{id}/addresses/{addressId}")
    public ResponseEntity<AddressResponse> getUserAddressById(
            @PathVariable String id,
            @PathVariable String addressId) {
        return ResponseEntity.ok(userService.getUserAddressById(id, addressId));
    }

    @PostMapping("/{id}/addresses")
    public ResponseEntity<AddressResponse> createUserAddress(
            @PathVariable String id,
            @Valid @RequestBody AddressRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUserAddress(id, request));
    }

    @PutMapping("/{id}/addresses/{addressId}")
    public ResponseEntity<AddressResponse> updateUserAddress(
            @PathVariable String id,
            @PathVariable String addressId,
            @Valid @RequestBody AddressRequest request) {
        return ResponseEntity.ok(userService.updateUserAddress(id, addressId, request));
    }

    @DeleteMapping("/{id}/addresses/{addressId}")
    public ResponseEntity<Void> deleteUserAddress(
            @PathVariable String id,
            @PathVariable String addressId) {
        userService.deleteUserAddress(id, addressId);
        return ResponseEntity.noContent().build();
    }
}
