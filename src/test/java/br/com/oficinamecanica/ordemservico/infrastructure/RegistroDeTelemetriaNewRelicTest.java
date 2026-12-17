package br.com.oficinamecanica.ordemservico.infrastructure;

import br.com.oficinamecanica.ordemservico.domain.CodigoAcompanhamento;
import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.StatusOrdemServico;
import br.com.oficinamecanica.ordemservico.domain.TransicaoStatus;
import com.newrelic.api.agent.Agent;
import com.newrelic.api.agent.Insights;
import com.newrelic.api.agent.NewRelic;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Registro da transicao de status no agente de observabilidade")
class RegistroDeTelemetriaNewRelicTest {

    private static final LocalDateTime ENTRADA_NO_DIAGNOSTICO = LocalDateTime.parse("2026-12-17T09:00:00");
    private static final LocalDateTime SAIDA_DO_DIAGNOSTICO = LocalDateTime.parse("2026-12-17T09:20:30");

    private final RegistroDeTelemetriaNewRelic registro = new RegistroDeTelemetriaNewRelic();
    private final Insights insights = mock(Insights.class);
    private MockedStatic<NewRelic> agente;

    @BeforeEach
    void simularOAgente() {
        Agent agenteSimulado = mock(Agent.class);
        when(agenteSimulado.getInsights()).thenReturn(insights);
        agente = mockStatic(NewRelic.class);
        agente.when(NewRelic::getAgent).thenReturn(agenteSimulado);
    }

    @AfterEach
    void liberarOAgenteEATransacao() {
        agente.close();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("deve registrar o evento com o status deixado, o destino, a permanencia e a OS")
    void deveRegistrarOEventoDaTransicao() {
        OrdemServico ordem = ordemQueSaiuDoDiagnostico();

        registro.registrarTransicao(ordem);

        verify(insights).recordCustomEvent(RegistroDeTelemetriaNewRelic.EVENTO_DE_TRANSICAO, Map.of(
                "status", "EM_DIAGNOSTICO",
                "para", "AGUARDANDO_APROVACAO",
                "duracao_segundos", 1230.0,
                "ordem_servico_id", ordem.id().toString()));
    }

    @Test
    @DisplayName("deve esperar o commit da transacao do caso de uso para registrar o evento")
    void deveEsperarOCommit() {
        TransactionSynchronizationManager.initSynchronization();

        registro.registrarTransicao(ordemQueSaiuDoDiagnostico());

        verify(insights, never()).recordCustomEvent(any(), anyMap());
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(insights).recordCustomEvent(any(), anyMap());
    }

    @Test
    @DisplayName("nao deve registrar o evento quando a transacao e desfeita, porque a transicao nao aconteceu")
    void naoDeveRegistrarQuandoATransacaoEDesfeita() {
        TransactionSynchronizationManager.initSynchronization();

        registro.registrarTransicao(ordemQueSaiuDoDiagnostico());
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sincronizacao -> sincronizacao.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(insights, never()).recordCustomEvent(any(), anyMap());
    }

    private OrdemServico ordemQueSaiuDoDiagnostico() {
        LocalDateTime abertura = ENTRADA_NO_DIAGNOSTICO.minusMinutes(10);
        return new OrdemServico(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                StatusOrdemServico.AGUARDANDO_APROVACAO, CodigoAcompanhamento.gerar(), "Barulho ao frear", abertura,
                List.of(
                        new TransicaoStatus(null, StatusOrdemServico.RECEBIDA, abertura),
                        new TransicaoStatus(StatusOrdemServico.RECEBIDA, StatusOrdemServico.EM_DIAGNOSTICO,
                                ENTRADA_NO_DIAGNOSTICO),
                        new TransicaoStatus(StatusOrdemServico.EM_DIAGNOSTICO, StatusOrdemServico.AGUARDANDO_APROVACAO,
                                SAIDA_DO_DIAGNOSTICO)),
                List.of(), List.of(), List.of());
    }
}
