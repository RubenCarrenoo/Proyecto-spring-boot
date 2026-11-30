package com.coworkhub.dto.payment;

import com.coworkhub.domain.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Pago registrado de una reserva")
public record PaymentResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "7") Long reservaId,
        @Schema(example = "CARD") PaymentMethod medioPago,
        @Schema(description = "totalCost de la reserva", example = "45000.00") BigDecimal valor,
        @Schema(type = "string", example = "2030-06-03T13:00:00") LocalDateTime fecha) {
}
