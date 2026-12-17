package br.com.oficinamecanica.ordemservico.application;

import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoRepository;

public class AprovarOrcamentoUseCase {

    private final OrdemServicoRepository ordensServico;
    private final ReservaDePecas reservaDePecas;
    private final ConsultarAcompanhamentoUseCase acompanhamento;
    private final NotificadorDoCliente notificador;
    private final RegistroDeTelemetria telemetria;

    public AprovarOrcamentoUseCase(OrdemServicoRepository ordensServico, ReservaDePecas reservaDePecas,
                                   ConsultarAcompanhamentoUseCase acompanhamento, NotificadorDoCliente notificador,
                                   RegistroDeTelemetria telemetria) {
        this.ordensServico = ordensServico;
        this.reservaDePecas = reservaDePecas;
        this.acompanhamento = acompanhamento;
        this.notificador = notificador;
        this.telemetria = telemetria;
    }

    public Acompanhamento executar(String codigo, String documentoDoCliente) {
        OrdemServico ordemServico = acompanhamento.ordemDoClienteComTrava(codigo, documentoDoCliente);
        int versaoAprovada = ordemServico.aprovarOrcamento().versao();
        OrdemServico gravada = ordensServico.salvar(ordemServico);
        notificador.notificarMudancaDeStatus(gravada);
        telemetria.registrarTransicao(gravada);
        reservaDePecas.reservar(ordemServico.id(), ordemServico.itensDePecaIntroduzidosPor(versaoAprovada));
        return acompanhamento.executar(codigo, documentoDoCliente);
    }
}
