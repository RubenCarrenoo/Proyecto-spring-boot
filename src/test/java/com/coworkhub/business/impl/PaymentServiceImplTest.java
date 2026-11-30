package com.coworkhub.business.impl;

import com.coworkhub.TestData;
import com.coworkhub.domain.Booking;
import com.coworkhub.domain.Member;
import com.coworkhub.domain.Payment;
import com.coworkhub.domain.enums.BookingStatus;
import com.coworkhub.domain.enums.MemberStatus;
import com.coworkhub.domain.enums.PaymentMethod;
import com.coworkhub.dto.payment.PaymentRequest;
import com.coworkhub.dto.payment.PaymentResponse;
import com.coworkhub.dto.payment.PaymentSummaryResponse;
import com.coworkhub.exception.BusinessRuleException;
import com.coworkhub.exception.ResourceNotFoundException;
import com.coworkhub.mapper.PaymentMapper;
import com.coworkhub.persistence.BookingRepository;
import com.coworkhub.persistence.MemberRepository;
import com.coworkhub.persistence.PaymentRepository;
import com.coworkhub.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 6, 3, 13, 0);

    @Mock PaymentRepository paymentRepository;
    @Mock BookingRepository bookingRepository;
    @Mock MemberRepository memberRepository;
    @Mock CurrentUserProvider currentUser;

    private PaymentServiceImpl service;
    private Booking booking;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new PaymentServiceImpl(paymentRepository, bookingRepository, memberRepository, currentUser,
                new PaymentMapper(), clock);

        Member member = TestData.member(2L, MemberStatus.ACTIVE);
        booking = TestData.booking(7L, member, NOW.minusDays(1), NOW.minusDays(1).plusHours(1), BookingStatus.COMPLETED);
        booking.setTotalCost(new BigDecimal("45000.00"));

        when(bookingRepository.findById(7L)).thenReturn(Optional.of(booking));
        when(currentUser.get()).thenReturn(TestData.memberUser(2L));
        when(paymentRepository.existsByBookingId(7L)).thenReturn(false);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });
    }

    @Test
    @DisplayName("Escenario 1: paga su reserva COMPLETED -> valor = totalCost y fecha del Clock")
    void paysOwnCompletedBooking() {
        PaymentResponse r = service.pay(7L, new PaymentRequest(PaymentMethod.CARD));

        assertThat(r.id()).isEqualTo(1L);
        assertThat(r.reservaId()).isEqualTo(7L);
        assertThat(r.medioPago()).isEqualTo(PaymentMethod.CARD);
        assertThat(r.valor()).isEqualByComparingTo("45000.00");
        assertThat(r.fecha()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("Valor 0 si las horas estaban incluidas en el plan")
    void zeroAmountIsAllowed() {
        booking.setTotalCost(BigDecimal.ZERO);
        assertThat(service.pay(7L, new PaymentRequest(PaymentMethod.CASH)).valor()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Escenario 2: reserva ya pagada -> EX-02")
    void alreadyPaid() {
        when(paymentRepository.existsByBookingId(7L)).thenReturn(true);
        assertThatThrownBy(() -> service.pay(7L, new PaymentRequest(PaymentMethod.CARD)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("EX-02");
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("EX-02 también si la BD rechaza el duplicado (pago concurrente)")
    void uniqueConstraintMapsToEx02() {
        doThrow(new DataIntegrityViolationException("Duplicate entry '7' for key 'payments.uk_payments_booking'"))
                .when(paymentRepository).saveAndFlush(any());
        assertThatThrownBy(() -> service.pay(7L, new PaymentRequest(PaymentMethod.CARD)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("EX-02");
    }

    @Test
    @DisplayName("Escenario 3: reserva CONFIRMED -> EX-01")
    void notCompleted() {
        booking.setStatus(BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> service.pay(7L, new PaymentRequest(PaymentMethod.CARD)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("EX-01");
    }

    @Test
    @DisplayName("Escenario 5: paga la reserva de otro miembro -> 403")
    void otherMembersBooking() {
        when(currentUser.get()).thenReturn(TestData.memberUser(1L));
        assertThatThrownBy(() -> service.pay(7L, new PaymentRequest(PaymentMethod.CARD)))
                .isInstanceOf(AccessDeniedException.class);
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Reserva inexistente -> 404")
    void bookingNotFound() {
        assertThatThrownBy(() -> service.pay(99L, new PaymentRequest(PaymentMethod.CARD)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Escenario 7: resumen con cantidad y total")
    void summary() {
        when(memberRepository.existsById(2L)).thenReturn(true);
        when(paymentRepository.countByMemberId(2L)).thenReturn(3L);
        when(paymentRepository.sumAmountByMemberId(2L)).thenReturn(new BigDecimal("135000"));

        PaymentSummaryResponse r = service.summarize(2L);

        assertThat(r.miembroId()).isEqualTo(2L);
        assertThat(r.cantidad()).isEqualTo(3L);
        assertThat(r.totalPagado()).isEqualTo(new BigDecimal("135000.00"));
    }

    @Test
    @DisplayName("Resumen sin pagos -> cantidad 0 y totalPagado 0")
    void summaryWithoutPayments() {
        when(memberRepository.existsById(2L)).thenReturn(true);
        when(paymentRepository.countByMemberId(2L)).thenReturn(0L);
        when(paymentRepository.sumAmountByMemberId(2L)).thenReturn(BigDecimal.ZERO);

        PaymentSummaryResponse r = service.summarize(2L);

        assertThat(r.cantidad()).isZero();
        assertThat(r.totalPagado()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Escenario 8: miembro inexistente -> 404")
    void memberNotFound() {
        when(memberRepository.existsById(999L)).thenReturn(false);
        assertThatThrownBy(() -> service.findByMember(999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.summarize(999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Un MEMBER no consulta los pagos de otro -> 403")
    void memberCannotSeeOthersPayments() {
        doThrow(new AccessDeniedException("x")).when(currentUser).checkCanAccessMember(3L);
        assertThatThrownBy(() -> service.findByMember(3L)).isInstanceOf(AccessDeniedException.class);
    }
}
