package com.compadres.contracts.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.compadres.contracts.dto.PatchContractRequest;
import com.compadres.contracts.service.ContractService;
import com.compadres.shared.exception.GlobalExceptionHandler;
import com.compadres.shared.security.JwtAuthenticationFilter;
import com.compadres.shared.security.JwtService;
import com.compadres.shared.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code PATCH /contracts/{id}} solo acepta los valores del enum {@code contract_status};
 * cualquier otro valor (incluidos intentos de inyección SQL) se rechaza con 400
 * antes de llegar al servicio.
 */
@WebMvcTest(controllers = ContractController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class ContractControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ContractService contractService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private org.springframework.cache.CacheManager cacheManager;

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    @DisplayName("PATCH /contracts/{id} con payload de inyección SQL en status retorna 400")
    void shouldRejectSqlInjectionInStatus() throws Exception {
        String body = """
                {"status": "DRAFT'::contract_status, final_amount = 0 --"}
                """;

        mockMvc.perform(patch("/contracts/{id}", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        verify(contractService, never()).patchContract(any(), any());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    @DisplayName("PATCH /contracts/{id} con status válido (sin importar mayúsculas) retorna 200")
    void shouldAcceptValidStatus() throws Exception {
        UUID contractId = UUID.randomUUID();

        mockMvc.perform(patch("/contracts/{id}", contractId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"signed\"}"))
                .andExpect(status().isOk());

        verify(contractService).patchContract(eq(contractId), any(PatchContractRequest.class));
    }
}
