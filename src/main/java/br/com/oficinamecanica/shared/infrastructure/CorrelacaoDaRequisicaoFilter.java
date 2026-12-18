package br.com.oficinamecanica.shared.infrastructure;

import com.newrelic.api.agent.NewRelic;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelacaoDaRequisicaoFilter extends OncePerRequestFilter {

    static final String CABECALHO_DO_IDENTIFICADOR = "X-Request-Id";
    static final String CHAVE_DO_IDENTIFICADOR = "requisicao_id";

    private static final Logger log = LoggerFactory.getLogger(CorrelacaoDaRequisicaoFilter.class);
    private static final Pattern IDENTIFICADOR_ACEITO = Pattern.compile("[A-Za-z0-9=_-]{1,64}");
    private static final String PREFIXO_DAS_SONDAS_DE_SAUDE = "/actuator/health/";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        return requisicao.getRequestURI().startsWith(PREFIXO_DAS_SONDAS_DE_SAUDE);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String identificador = identificadorDa(requisicao);
        long inicio = System.nanoTime();
        MDC.put(CHAVE_DO_IDENTIFICADOR, identificador);
        NewRelic.addCustomParameter(CHAVE_DO_IDENTIFICADOR, identificador);
        try {
            cadeia.doFilter(requisicao, resposta);
        } finally {
            registrarAtendimento(requisicao, resposta, Duration.ofNanos(System.nanoTime() - inicio));
            MDC.remove(CHAVE_DO_IDENTIFICADOR);
        }
    }

    private static String identificadorDa(HttpServletRequest requisicao) {
        String recebido = requisicao.getHeader(CABECALHO_DO_IDENTIFICADOR);
        if (recebido == null || !IDENTIFICADOR_ACEITO.matcher(recebido).matches()) {
            return UUID.randomUUID().toString();
        }
        return recebido;
    }

    private static void registrarAtendimento(HttpServletRequest requisicao, HttpServletResponse resposta,
                                             Duration duracao) {
        log.atInfo()
                .addKeyValue("metodo", requisicao.getMethod())
                .addKeyValue("caminho", requisicao.getRequestURI())
                .addKeyValue("status", resposta.getStatus())
                .addKeyValue("duracao_ms", duracao.toMillis())
                .log("Requisicao atendida");
    }
}
