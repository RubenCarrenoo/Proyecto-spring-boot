package com.coworkhub.persistence;

import com.coworkhub.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByBookingId(Long bookingId);

    @Query("""
            select p from Payment p
            join fetch p.booking b
            where b.member.id = :memberId
            order by p.createdAt desc, p.id desc""")
    List<Payment> findByMemberId(@Param("memberId") Long memberId);

    @Query("select count(p) from Payment p where p.booking.member.id = :memberId")
    long countByMemberId(@Param("memberId") Long memberId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.booking.member.id = :memberId")
    BigDecimal sumAmountByMemberId(@Param("memberId") Long memberId);
}
