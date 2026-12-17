package br.com.oficinamecanica.ordemservico.infrastructure;

import br.com.oficinamecanica.ordemservico.application.RegistroDeTelemetria;
import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.TransicaoStatus;
import com.newrelic.api.agent.NewRelic;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Map;

@Component
class RegistroDeTelemetriaNewRelic implements RegistroDeTelemetria {

    static final String EVENTO_DE_TRANSICAO = "TransicaoDeStatus";

    private static final double MILISSEGUNDOS_POR_SEGUNDO = 1000.0;

    @Override
    public void registrarTransicao(OrdemServico ordemServico) {
        Map<String, Object> atributos = atributosDaTransicao(ordemServico);
        depoisDoCommit(() -> NewRelic.getAgent().getInsights().recordCustomEvent(EVENTO_DE_TRANSICAO, atributos));
    }

    private static Map<String, Object> atributosDaTransicao(OrdemServico ordemServico) {
        TransicaoStatus transicao = ordemServico.ultimaTransicao();
        return Map.of(
                "status", transicao.deStatus().name(),
                "para", transicao.paraStatus().name(),
                "duracao_segundos", ordemServico.permanenciaNoStatusAnterior().toMillis() / MILISSEGUNDOS_POR_SEGUNDO,
                "ordem_servico_id", ordemServico.id().toString());
    }

    private static void depoisDoCommit(Runnable registro) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            registro.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                registro.run();
            }
        });
    }
}
