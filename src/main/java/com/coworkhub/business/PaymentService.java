package com.coworkhub.business;

import com.coworkhub.dto.payment.PaymentRequest;
import com.coworkhub.dto.payment.PaymentResponse;
import com.coworkhub.dto.payment.PaymentSummaryResponse;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

public interface PaymentService {

    @PreAuthorize("hasRole('MEMBER')")
    PaymentResponse pay(Long bookingId, PaymentRequest request);

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    List<PaymentResponse> findByMember(Long memberId);

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    PaymentSummaryResponse summarize(Long memberId);
}
