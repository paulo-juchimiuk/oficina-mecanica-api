package br.com.oficinamecanica.ordemservico.application;

import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoNaoEncontradaException;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoRepository;
import java.util.UUID;

public class IniciarDiagnosticoUseCase {

    private final OrdemServicoRepository ordensServico;
    private final NotificadorDoCliente notificador;
    private final RegistroDeTelemetria telemetria;

    public IniciarDiagnosticoUseCase(OrdemServicoRepository ordensServico, NotificadorDoCliente notificador,
                                     RegistroDeTelemetria telemetria) {
        this.ordensServico = ordensServico;
        this.notificador = notificador;
        this.telemetria = telemetria;
    }

    public OrdemServico executar(UUID id) {
        OrdemServico ordemServico = ordensServico.buscarComTrava(id)
                .orElseThrow(() -> new OrdemServicoNaoEncontradaException(id));
        ordemServico.iniciarDiagnostico();
        OrdemServico gravada = ordensServico.salvar(ordemServico);
        notificador.notificarMudancaDeStatus(gravada);
        telemetria.registrarTransicao(gravada);
        return gravada;
    }
}
