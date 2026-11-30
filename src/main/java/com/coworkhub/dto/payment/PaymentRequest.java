package com.coworkhub.dto.payment;

import com.coworkhub.domain.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud de pago de una reserva")
public record PaymentRequest(
        @Schema(description = "Medio de pago", example = "CARD", allowableValues = {"CASH", "CARD", "TRANSFER"})
        @NotNull(message = "es obligatorio") PaymentMethod medioPago) {
}
