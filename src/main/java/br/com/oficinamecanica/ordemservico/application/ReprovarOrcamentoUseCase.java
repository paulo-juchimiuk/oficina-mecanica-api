package br.com.oficinamecanica.ordemservico.application;

import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoRepository;

public class ReprovarOrcamentoUseCase {

    private final OrdemServicoRepository ordensServico;
    private final ConsultarAcompanhamentoUseCase acompanhamento;
    private final NotificadorDoCliente notificador;
    private final RegistroDeTelemetria telemetria;

    public ReprovarOrcamentoUseCase(OrdemServicoRepository ordensServico,
                                    ConsultarAcompanhamentoUseCase acompanhamento,
                                    NotificadorDoCliente notificador,
                                    RegistroDeTelemetria telemetria) {
        this.ordensServico = ordensServico;
        this.acompanhamento = acompanhamento;
        this.notificador = notificador;
        this.telemetria = telemetria;
    }

    public Acompanhamento executar(String codigo, String documentoDoCliente) {
        OrdemServico ordemServico = acompanhamento.ordemDoClienteComTrava(codigo, documentoDoCliente);
        ordemServico.reprovarOrcamento();
        OrdemServico gravada = ordensServico.salvar(ordemServico);
        notificador.notificarMudancaDeStatus(gravada);
        telemetria.registrarTransicao(gravada);
        return acompanhamento.executar(codigo, documentoDoCliente);
    }
}
