package com.coworkhub.presentation;

import com.coworkhub.TestData;
import com.coworkhub.business.PaymentService;
import com.coworkhub.config.SecurityConfig;
import com.coworkhub.domain.enums.PaymentMethod;
import com.coworkhub.dto.payment.PaymentResponse;
import com.coworkhub.dto.payment.PaymentSummaryResponse;
import com.coworkhub.exception.GlobalExceptionHandler;
import com.coworkhub.security.JwtService;
import com.coworkhub.security.RestAccessDeniedHandler;
import com.coworkhub.security.RestAuthenticationEntryPoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PaymentController.class)
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class})
class PaymentControllerSecurityTest {

    @Autowired MockMvc mvc;

    @MockitoBean PaymentService paymentService;
    @MockitoBean JwtService jwtService;
    @MockitoBean UserDetailsService userDetailsService;
    @MockitoBean PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Escenario 6: POST pago sin token -> 401")
    void payWithoutToken() throws Exception {
        mvc.perform(post("/api/reservas/7/pago").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medioPago\":\"CARD\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        verify(paymentService, never()).pay(any(), any());
    }

    @Test
    @DisplayName("Escenario 1: MEMBER paga -> 201 con el cuerpo esperado")
    void memberPays() throws Exception {
        when(paymentService.pay(eq(7L), any())).thenReturn(new PaymentResponse(1L, 7L, PaymentMethod.CARD,
                new BigDecimal("45000.00"), LocalDateTime.of(2030, 6, 3, 13, 0)));
        mvc.perform(post("/api/reservas/7/pago").with(user(TestData.memberUser(2L)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"medioPago\":\"CARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.reservaId").value(7))
                .andExpect(jsonPath("$.medioPago").value("CARD"))
                .andExpect(jsonPath("$.valor").value(45000.00))
                .andExpect(jsonPath("$.fecha").value("2030-06-03T13:00:00"));
    }

    @Test
    @DisplayName("Escenario 4: sin medio de pago -> 400")
    void payWithoutMethod() throws Exception {
        mvc.perform(post("/api/reservas/7/pago").with(user(TestData.memberUser(2L)))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
        verify(paymentService, never()).pay(any(), any());
    }

    @Test
    @DisplayName("Medio de pago inválido -> 400")
    void payWithInvalidMethod() throws Exception {
        mvc.perform(post("/api/reservas/7/pago").with(user(TestData.memberUser(2L)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"medioPago\":\"BITCOIN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Escenario 7: MEMBER consulta su resumen -> 200 (no lo bloquea la regla de /api/miembros/**)")
    void memberCanSeeOwnSummary() throws Exception {
        when(paymentService.summarize(2L)).thenReturn(new PaymentSummaryResponse(2L, 2, new BigDecimal("75000.00")));
        mvc.perform(get("/api/miembros/2/pagos/resumen").with(user(TestData.memberUser(2L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miembroId").value(2))
                .andExpect(jsonPath("$.cantidad").value(2))
                .andExpect(jsonPath("$.totalPagado").value(75000.00));
    }

    @Test
    @DisplayName("MEMBER puede listar sus pagos -> 200")
    void memberCanListOwnPayments() throws Exception {
        mvc.perform(get("/api/miembros/2/pagos").with(user(TestData.memberUser(2L))))
                .andExpect(status().isOk());
    }
}
