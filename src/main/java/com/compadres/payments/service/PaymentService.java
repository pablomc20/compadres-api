package com.compadres.payments.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.compadres.payments.dto.CreatePaymentRequest;
import com.compadres.payments.dto.CreatePaymentResponse;
import com.compadres.payments.dto.MarkPaymentPaidRequest;
import com.compadres.payments.dto.PaymentResponse;
import com.compadres.payments.repository.PaymentRepository;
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
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final UserAccessGuard userAccessGuard;

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public CreatePaymentResponse createPayment(CreatePaymentRequest request) {
        UUID projectId = request.idProject();
        if (projectId == null && request.idContract() != null) {
            projectId = paymentRepository.findProjectIdByContractId(request.idContract())
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró ningún proyecto asociado al contrato: " + request.idContract()));
        }

        if (projectId == null) {
            throw new DataValidationException("Debe proporcionar 'idProject' o 'idContract' para registrar el pago");
        }

        if (paymentRepository.existsByTypeAndProject(request.type(), projectId)) {
            throw new DataValidationException("Ya existe un pago registrado con tipo '" + request.type() + "' para este proyecto");
        }

        boolean isPaid = Boolean.TRUE.equals(request.isPaid());
        LocalDate pDate = request.paymentDate() != null ? request.paymentDate() : LocalDate.now();

        UUID paymentId = paymentRepository.save(projectId, request.type(), request.amount(), pDate, isPaid);
        log.info("Pago registrado con ID: {} para el proyecto: {}", paymentId, projectId);
        return new CreatePaymentResponse(paymentId.toString());
    }

    public PaymentResponse getPaymentById(UUID paymentId) {
        PaymentResponse payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el pago con ID: " + paymentId));
        requireProjectAccess(payment.projectId());
        return payment;
    }

    public List<PaymentResponse> getPaymentsByProjectId(UUID projectId) {
        requireProjectAccess(projectId);
        return paymentRepository.findByProjectId(projectId);
    }

    public List<PaymentResponse> getPaymentsByContractId(UUID contractId) {
        UUID projectId = paymentRepository.findProjectIdByContractId(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró ningún contrato con ID: " + contractId));
        requireProjectAccess(projectId);
        return paymentRepository.findByContractId(contractId);
    }

    private void requireProjectAccess(UUID projectId) {
        userAccessGuard.requireEmployeeOrParticipant(
                paymentRepository.findProjectParticipantIds(projectId),
                "No cuenta con los permisos necesarios para consultar la información financiera de este proyecto.");
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PaymentResponse markPaymentAsPaid(UUID paymentId, MarkPaymentPaidRequest request) {
        if (!paymentRepository.findById(paymentId).isPresent()) {
            throw new ResourceNotFoundException("No se encontró el pago con ID: " + paymentId);
        }

        boolean paid = request != null && request.isPaid() != null ? request.isPaid() : true;
        LocalDate date = request != null && request.paymentDate() != null ? request.paymentDate() : LocalDate.now();

        paymentRepository.markAsPaid(paymentId, paid, date);
        log.info("Pago marcado como pagado: {}", paymentId);
        return getPaymentById(paymentId);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYEE')")
    public void deletePayment(UUID paymentId) {
        if (!paymentRepository.findById(paymentId).isPresent()) {
            throw new ResourceNotFoundException("No se encontró el pago con ID: " + paymentId);
        }

        paymentRepository.deleteById(paymentId);
        log.info("Pago eliminado con ID: {}", paymentId);
    }
}
