package com.compadres.media.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.compadres.media.dto.ImageRenderResponse;
import com.compadres.media.repository.MediaRepository;
import com.compadres.shared.exception.AuthenticationException;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.security.UserAccessGuard;
import com.compadres.shared.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class MediaServiceSecurityTest {

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private MediaStorageService mediaStorageService;

    @Spy
    private UserAccessGuard userAccessGuard = new UserAccessGuard();

    @InjectMocks
    private MediaService mediaService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getImageFile permite descargar imagen PUBLIC del portafolio sin token y marca publicCacheable=true")
    void shouldAllowPublicPortfolioImageWithoutToken() {
        String filename = "image-1700000000-abcd1234_med.jpg";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", null))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, true, true, false)));
        when(mediaStorageService.downloadFile("1700000000/image-1700000000-abcd1234_med.jpg"))
                .thenReturn(new ImageRenderResponse(new byte[]{1, 2, 3}, MediaType.IMAGE_JPEG));

        ImageRenderResponse response = mediaService.getImageFile(filename);

        assertThat(response.publicCacheable()).isTrue();
        assertThat(response.data()).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("getImageFile permite descargar imagen CLIENT del enlace compartible sin token pero con publicCacheable=false")
    void shouldAllowClientShareableImageWithoutTokenWithPrivateCache() {
        String filename = "image-1700000000-abcd1234_med.jpg";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", null))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, false, true, false)));
        when(mediaStorageService.downloadFile("1700000000/image-1700000000-abcd1234_med.jpg"))
                .thenReturn(new ImageRenderResponse(new byte[]{4, 5}, MediaType.IMAGE_JPEG));

        ImageRenderResponse response = mediaService.getImageFile(filename);

        assertThat(response.publicCacheable()).isFalse();
        assertThat(response.data()).containsExactly(4, 5);
    }

    @Test
    @DisplayName("getImageFile rechaza con 401 una imagen PRIVATE o SIGNED si no hay token")
    void shouldRejectPrivateOrSignedImageWithoutToken() {
        String filename = "image-1700000000-abcd1234_orig.png";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", null))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, false, false, false)));

        assertThatThrownBy(() -> mediaService.getImageFile(filename))
                .isInstanceOf(AuthenticationException.class);

        verify(mediaStorageService, never()).downloadFile(any());
    }

    @Test
    @DisplayName("getImageFile rechaza con 403 a un CLIENTE que intenta descargar firma ajena o imagen PRIVATE")
    void shouldRejectClientForUnauthorizedImage() {
        UUID clientId = UUID.randomUUID();
        authenticateAs(principal(clientId, "CLIENT"));
        String filename = "image-1700000000-abcd1234_orig.png";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", clientId))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, false, false, false)));

        assertThatThrownBy(() -> mediaService.getImageFile(filename))
                .isInstanceOf(ForbiddenException.class);

        verify(mediaStorageService, never()).downloadFile(any());
    }

    @Test
    @DisplayName("getImageFile permite a un CLIENTE descargar su propia firma con publicCacheable=false")
    void shouldAllowClientForOwnSignatureWithPrivateCache() {
        UUID clientId = UUID.randomUUID();
        authenticateAs(principal(clientId, "CLIENT"));
        String filename = "image-1700000000-abcd1234_orig.png";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", clientId))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, false, false, true)));
        when(mediaStorageService.downloadFile("1700000000/image-1700000000-abcd1234_orig.png"))
                .thenReturn(new ImageRenderResponse(new byte[]{9, 8}, MediaType.IMAGE_PNG));

        ImageRenderResponse response = mediaService.getImageFile(filename);

        assertThat(response.publicCacheable()).isFalse();
        assertThat(response.data()).containsExactly(9, 8);
    }

    @Test
    @DisplayName("getImageFile permite a un EMPLOYEE descargar imagen PRIVATE con publicCacheable=false")
    void shouldAllowEmployeeForPrivateImageWithPrivateCache() {
        UUID employeeId = UUID.randomUUID();
        authenticateAs(principal(employeeId, "EMPLOYEE"));
        String filename = "image-1700000000-abcd1234_orig.png";
        when(mediaRepository.findAccessRuleByFilename("image-1700000000-abcd1234", employeeId))
                .thenReturn(Optional.of(new MediaRepository.ImageAccessRule(true, false, false, false)));
        when(mediaStorageService.downloadFile("1700000000/image-1700000000-abcd1234_orig.png"))
                .thenReturn(new ImageRenderResponse(new byte[]{7}, MediaType.IMAGE_PNG));

        ImageRenderResponse response = mediaService.getImageFile(filename);

        assertThat(response.publicCacheable()).isFalse();
    }

    @Test
    @DisplayName("getImageFile rechaza nombres sin variante válida o con path traversal sin tocar BD ni MinIO")
    void shouldRejectInvalidFilenameOrTraversal() {
        assertThatThrownBy(() -> mediaService.getImageFile(".._orig.jpg"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> mediaService.getImageFile("image-1700000000-abcd1234.jpg"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(mediaRepository, never()).findAccessRuleByFilename(any(), any());
        verify(mediaStorageService, never()).downloadFile(any());
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private UserPrincipal principal(UUID userId, String role) {
        return new UserPrincipal(
                userId,
                "user@compadres.com",
                "secret",
                true,
                role,
                UUID.randomUUID(),
                "Usuario",
                "5511223344",
                null,
                true,
                true);
    }
}
