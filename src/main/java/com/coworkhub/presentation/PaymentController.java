package com.coworkhub.presentation;

import com.coworkhub.business.PaymentService;
import com.coworkhub.dto.payment.PaymentRequest;
import com.coworkhub.dto.payment.PaymentResponse;
import com.coworkhub.dto.payment.PaymentSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "10. Pagos", description = "Pago de reservas terminadas y consulta de pagos por miembro")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/reservas/{id}/pago")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pagar una reserva (MEMBER, solo las suyas)",
            description = "Solo reservas COMPLETED (EX-01). Cada reserva se paga una sola vez (EX-02). "
                    + "El valor es el totalCost de la reserva y la fecha la asigna el sistema.")
    @ApiResponse(responseCode = "201", description = "Pago registrado")
    @ApiResponse(responseCode = "400", description = "Falta el medio de pago o no es válido")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "No es MEMBER o la reserva es de otro miembro")
    @ApiResponse(responseCode = "404", description = "La reserva no existe")
    @ApiResponse(responseCode = "409", description = "EX-01 reserva no COMPLETED / EX-02 ya pagada")
    public PaymentResponse pay(@Parameter(example = "14") @PathVariable Long id,
                               @Valid @RequestBody PaymentRequest request) {
        return service.pay(id, request);
    }

    @GetMapping("/miembros/{id}/pagos")
    @Operation(summary = "Pagos de un miembro (ADMIN, RECEPTIONIST, MEMBER solo los suyos)")
    @ApiResponse(responseCode = "200", description = "Listado de pagos")
    @ApiResponse(responseCode = "403", description = "Un MEMBER consulta los pagos de otro miembro")
    @ApiResponse(responseCode = "404", description = "El miembro no existe")
    public List<PaymentResponse> findByMember(@Parameter(example = "1") @PathVariable Long id) {
        return service.findByMember(id);
    }

    @GetMapping("/miembros/{id}/pagos/resumen")
    @Operation(summary = "Resumen de pagos de un miembro (ADMIN, RECEPTIONIST, MEMBER solo el suyo)",
            description = "Cantidad de pagos y total pagado. Sin pagos ambos valen 0.")
    @ApiResponse(responseCode = "200", description = "Resumen de pagos")
    @ApiResponse(responseCode = "403", description = "Un MEMBER consulta el resumen de otro miembro")
    @ApiResponse(responseCode = "404", description = "El miembro no existe")
    public PaymentSummaryResponse summary(@Parameter(example = "1") @PathVariable Long id) {
        return service.summarize(id);
    }
}
