package com.coworkhub.business.impl;

import com.coworkhub.business.PaymentService;
import com.coworkhub.domain.Booking;
import com.coworkhub.domain.Payment;
import com.coworkhub.domain.enums.BookingStatus;
import com.coworkhub.dto.payment.PaymentRequest;
import com.coworkhub.dto.payment.PaymentResponse;
import com.coworkhub.dto.payment.PaymentSummaryResponse;
import com.coworkhub.exception.BusinessRuleException;
import com.coworkhub.exception.ErrorCodes;
import com.coworkhub.exception.ResourceNotFoundException;
import com.coworkhub.mapper.PaymentMapper;
import com.coworkhub.persistence.BookingRepository;
import com.coworkhub.persistence.MemberRepository;
import com.coworkhub.persistence.PaymentRepository;
import com.coworkhub.security.AuthenticatedUser;
import com.coworkhub.security.CurrentUserProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final MemberRepository memberRepository;
    private final CurrentUserProvider currentUser;
    private final PaymentMapper mapper;
    private final Clock clock;

    public PaymentServiceImpl(PaymentRepository paymentRepository, BookingRepository bookingRepository,
                              MemberRepository memberRepository, CurrentUserProvider currentUser,
                              PaymentMapper mapper, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.memberRepository = memberRepository;
        this.currentUser = currentUser;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PaymentResponse pay(Long bookingId, PaymentRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva", bookingId));

        AuthenticatedUser user = currentUser.get();
        if (user.getMemberId() == null || !booking.getMember().getId().equals(user.getMemberId())) {
            throw new AccessDeniedException("Solo puede pagar sus propias reservas");
        }
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessRuleException(ErrorCodes.EX_01,
                    "Solo se puede pagar una reserva en estado COMPLETED (estado actual: " + booking.getStatus() + ")");
        }
        if (paymentRepository.existsByBookingId(bookingId)) {
            throw alreadyPaid(bookingId);
        }

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setMethod(request.medioPago());
        payment.setAmount(booking.getTotalCost());
        payment.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        try {
            paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException ex) {
            throw alreadyPaid(bookingId);
        }
        return mapper.toResponse(payment);
    }

    @Override
    public List<PaymentResponse> findByMember(Long memberId) {
        checkMember(memberId);
        return paymentRepository.findByMemberId(memberId).stream().map(mapper::toResponse).toList();
    }

    @Override
    public PaymentSummaryResponse summarize(Long memberId) {
        checkMember(memberId);
        long count = paymentRepository.countByMemberId(memberId);
        BigDecimal total = paymentRepository.sumAmountByMemberId(memberId);
        BigDecimal scaled = (total == null ? BigDecimal.ZERO : total).setScale(2, RoundingMode.HALF_UP);
        return new PaymentSummaryResponse(memberId, count, scaled);
    }

    private void checkMember(Long memberId) {
        currentUser.checkCanAccessMember(memberId);
        if (!memberRepository.existsById(memberId)) {
            throw new ResourceNotFoundException("Miembro", memberId);
        }
    }

    private static BusinessRuleException alreadyPaid(Long bookingId) {
        return new BusinessRuleException(ErrorCodes.EX_02, "La reserva " + bookingId + " ya fue pagada");
    }
}
