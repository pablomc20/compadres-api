package com.compadres.contracts.controller;

import java.util.UUID;

import com.compadres.contracts.dto.ContractRequest;
import com.compadres.contracts.dto.ContractResponse;
import com.compadres.contracts.dto.PatchContractRequest;
import com.compadres.contracts.service.ContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    @PostMapping
    public ResponseEntity<ContractResponse> createContract(@Valid @RequestBody ContractRequest request) {
        ContractResponse response = contractService.createContract(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{contractId}")
    public ResponseEntity<ContractResponse> getContractById(@PathVariable UUID contractId) {
        return ResponseEntity.ok(contractService.getContractById(contractId));
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<ContractResponse> getContractByProjectId(@PathVariable UUID projectId) {
        return ResponseEntity.ok(contractService.getContractByProjectId(projectId));
    }

    @PatchMapping("/{contractId}")
    public ResponseEntity<ContractResponse> patchContract(
            @PathVariable UUID contractId,
            @Valid @RequestBody PatchContractRequest request) {
        return ResponseEntity.ok(contractService.patchContract(contractId, request));
    }

    @DeleteMapping("/{contractId}")
    public ResponseEntity<Void> deleteContract(@PathVariable UUID contractId) {
        contractService.deleteContract(contractId);
        return ResponseEntity.noContent().build();
    }
}
