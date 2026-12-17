package br.com.oficinamecanica.shared.infrastructure;

import com.newrelic.api.agent.NewRelic;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

@DisplayName("Correlacao da requisicao pelo identificador do gateway")
class CorrelacaoDaRequisicaoFilterTest {

    private static final String IDENTIFICADOR_DO_GATEWAY = "Wg3pIhL5IAMEVfQ=";
    private static final String FORMATO_DE_UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private final CorrelacaoDaRequisicaoFilter filtro = new CorrelacaoDaRequisicaoFilter();

    @Test
    @DisplayName("deve por no contexto de log e na transacao do agente o identificador que o gateway envia")
    void deveUsarOIdentificadorDoGateway() throws Exception {
        try (MockedStatic<NewRelic> agente = mockStatic(NewRelic.class)) {
            assertThat(identificadorDuranteARequisicao(IDENTIFICADOR_DO_GATEWAY)).isEqualTo(IDENTIFICADOR_DO_GATEWAY);

            agente.verify(() -> NewRelic.addCustomParameter(
                    CorrelacaoDaRequisicaoFilter.CHAVE_DO_IDENTIFICADOR, IDENTIFICADOR_DO_GATEWAY));
        }
    }

    @Test
    @DisplayName("deve gerar um identificador quando a requisicao chega sem o do gateway, como no compose")
    void deveGerarIdentificadorQuandoAusente() throws Exception {
        assertThat(identificadorDuranteARequisicao(null)).matches(FORMATO_DE_UUID);
    }

    @Test
    @DisplayName("deve trocar por um identificador gerado o que chega fora do formato, para nao injetar texto no log")
    void deveRecusarIdentificadorForaDoFormato() throws Exception {
        assertThat(identificadorDuranteARequisicao("abc\n{\"nivel\":\"ERROR\"}")).matches(FORMATO_DE_UUID);
        assertThat(identificadorDuranteARequisicao("x".repeat(65))).matches(FORMATO_DE_UUID);
    }

    @Test
    @DisplayName("deve limpar o contexto de log ao fim da requisicao, para a thread seguinte nao herdar o identificador")
    void deveLimparOContextoAoFim() throws Exception {
        identificadorDuranteARequisicao(IDENTIFICADOR_DO_GATEWAY);

        assertThat(MDC.get(CorrelacaoDaRequisicaoFilter.CHAVE_DO_IDENTIFICADOR)).isNull();
    }

    @Test
    @DisplayName("nao deve filtrar as sondas de saude, que o Kubernetes chama a cada poucos segundos")
    void naoDeveFiltrarAsSondasDeSaude() {
        MockHttpServletRequest sonda = new MockHttpServletRequest("GET", "/actuator/health/readiness");

        assertThat(filtro.shouldNotFilter(sonda)).isTrue();
        assertThat(filtro.shouldNotFilter(new MockHttpServletRequest("GET", "/api/v1/clientes"))).isFalse();
    }

    private String identificadorDuranteARequisicao(String cabecalho) throws Exception {
        MockHttpServletRequest requisicao = new MockHttpServletRequest("GET", "/api/v1/clientes");
        if (cabecalho != null) {
            requisicao.addHeader(CorrelacaoDaRequisicaoFilter.CABECALHO_DO_IDENTIFICADOR, cabecalho);
        }
        AtomicReference<String> visto = new AtomicReference<>();
        FilterChain cadeia = (req, resp) -> visto.set(MDC.get(CorrelacaoDaRequisicaoFilter.CHAVE_DO_IDENTIFICADOR));

        filtro.doFilter(requisicao, new MockHttpServletResponse(), cadeia);

        return visto.get();
    }
}
