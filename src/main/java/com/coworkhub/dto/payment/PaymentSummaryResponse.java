package com.coworkhub.dto.payment;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen de pagos de un miembro (sin pagos: cantidad y totalPagado son 0)")
public record PaymentSummaryResponse(
        @Schema(example = "2") Long miembroId,
        @Schema(example = "3") long cantidad,
        @Schema(example = "135000.00") BigDecimal totalPagado) {
}
