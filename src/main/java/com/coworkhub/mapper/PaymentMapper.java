package com.coworkhub.mapper;

import com.coworkhub.domain.Payment;
import com.coworkhub.dto.payment.PaymentResponse;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(p.getId(), p.getBooking().getId(), p.getMethod(), p.getAmount(), p.getCreatedAt());
    }
}
