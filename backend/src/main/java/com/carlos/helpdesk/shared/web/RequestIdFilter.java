package com.carlos.helpdesk.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component // Spring encontra a classe e registra como um filtro de servlet, que roda antes do controller
@Order(Ordered.HIGHEST_PRECEDENCE) // Garante que o filtro rode antes de qualquer outro filtro, para que o requestId
// esteja disponível mesmo em resposta 401
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";
    private static final Pattern VALID_ID =
            Pattern.compile("^[A-Za-z0-9-]{1,64}$"); // Regex para validar requestId. Aceita o ID de fora, mas validado.

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String requestId = resolveRequestId(request.getHeader(HEADER));
        MDC.put(
                MDC_KEY,
                requestId); // Coloca o requestId no MDC, que é um mapa de contexto do SLF4J. Qualquer log feito na
        // thread atual terá o requestId disponível para ser incluído no log pattern
        response.setHeader(HEADER, requestId);
        long start = System.nanoTime();

        try {
            chain.doFilter(request, response);
        } finally {
            if (!request.getRequestURI()
                    .startsWith(
                            "/actuator")) { // Não loga métricas de /actuator, que são chamadas internas do Spring Boot
                long ms = (System.nanoTime() - start) / 1_000_000;
                log.info("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), response.getStatus(), ms);
            }
            MDC.remove(
                    MDC_KEY); // Remove o requestId do MDC após a requisição ser processada. Se o ID não fosse removido,
            // a requisição seguinte herdaria o ID errado. O finally garante a remoção mesmo se der
            // exceção.
        }
    }

    private static String resolveRequestId(String incoming) {
        if (incoming != null && VALID_ID.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString();
    }
}
