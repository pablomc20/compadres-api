package com.compadres.contracts.service;

import java.util.UUID;

import com.compadres.contracts.dto.ContractRequest;
import com.compadres.contracts.dto.ContractResponse;
import com.compadres.contracts.dto.PatchContractRequest;
import com.compadres.contracts.repository.ContractRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.security.UserAccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContractService {

    private final ContractRepository contractRepository;
    private final UserAccessGuard userAccessGuard;

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ContractResponse createContract(ContractRequest request) {
        if (contractRepository.existsByProjectId(request.projectId())) {
            throw new DataValidationException("Ya existe un contrato registrado para el proyecto con ID: " + request.projectId());
        }

        UUID contractId = contractRepository.save(
                request.projectId(),
                request.finalAmount(),
                request.numberPayments(),
                request.description(),
                request.status(),
                request.fileUrl()
        );

        log.info("Contrato creado exitosamente con ID: {} para el proyecto: {}", contractId, request.projectId());
        return getContractById(contractId);
    }

    public ContractResponse getContractById(UUID contractId) {
        ContractResponse contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el contrato con ID: " + contractId));
        requireProjectAccess(contract.projectId());
        return contract;
    }

    public ContractResponse getContractByProjectId(UUID projectId) {
        ContractResponse contract = contractRepository.findByProjectId(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró ningún contrato para el proyecto con ID: " + projectId));
        requireProjectAccess(projectId);
        return contract;
    }

    private void requireProjectAccess(UUID projectId) {
        userAccessGuard.requireEmployeeOrParticipant(
                contractRepository.findProjectParticipantIds(projectId),
                "No cuenta con los permisos necesarios para consultar la información financiera de este proyecto.");
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ContractResponse patchContract(UUID contractId, PatchContractRequest request) {
        if (!contractRepository.findById(contractId).isPresent()) {
            throw new ResourceNotFoundException("No se encontró el contrato con ID: " + contractId);
        }

        contractRepository.update(contractId, request);
        log.info("Contrato actualizado con ID: {}", contractId);
        return getContractById(contractId);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void deleteContract(UUID contractId) {
        if (!contractRepository.findById(contractId).isPresent()) {
            throw new ResourceNotFoundException("No se encontró el contrato con ID: " + contractId);
        }

        contractRepository.deleteById(contractId);
        log.info("Contrato eliminado con ID: {}", contractId);
    }
}
