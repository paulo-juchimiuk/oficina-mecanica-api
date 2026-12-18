package br.com.oficinamecanica.ordemservico.infrastructure;

import br.com.oficinamecanica.ordemservico.application.AprovarOrcamentoUseCase;
import br.com.oficinamecanica.ordemservico.application.ConcluirDiagnosticoUseCase;
import br.com.oficinamecanica.ordemservico.application.ConcluirExecucaoUseCase;
import br.com.oficinamecanica.ordemservico.application.ConsultarAcompanhamentoUseCase;
import br.com.oficinamecanica.ordemservico.application.ConsultarTempoMedioExecucaoUseCase;
import br.com.oficinamecanica.ordemservico.application.CriarOrdemServicoUseCase;
import br.com.oficinamecanica.ordemservico.application.DetalharOrdemServicoUseCase;
import br.com.oficinamecanica.ordemservico.application.IncluirItensUseCase;
import br.com.oficinamecanica.ordemservico.application.IniciarDiagnosticoUseCase;
import br.com.oficinamecanica.ordemservico.application.ListarOrdensServicoUseCase;
import br.com.oficinamecanica.ordemservico.application.NotificacaoAoCliente;
import br.com.oficinamecanica.ordemservico.application.NotificadorDoCliente;
import br.com.oficinamecanica.ordemservico.application.PrecificadorDeItens;
import br.com.oficinamecanica.ordemservico.application.RegistrarEntregaUseCase;
import br.com.oficinamecanica.ordemservico.application.RegistrarReparoAdicionalUseCase;
import br.com.oficinamecanica.ordemservico.application.RegistroDeTelemetria;
import br.com.oficinamecanica.ordemservico.application.ReprovarOrcamentoUseCase;
import br.com.oficinamecanica.ordemservico.application.ReservaDePecas;
import br.com.oficinamecanica.ordemservico.domain.Clientes;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoRepository;
import br.com.oficinamecanica.ordemservico.domain.Pecas;
import br.com.oficinamecanica.ordemservico.domain.Servicos;
import br.com.oficinamecanica.ordemservico.domain.Veiculos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class CasosDeUsoDaOrdemServicoConfig {

    @Bean
    PrecificadorDeItens precificadorDeItens(Servicos servicos, Pecas pecas) {
        return new PrecificadorDeItens(servicos, pecas);
    }

    @Bean
    NotificadorDoCliente notificadorDoCliente(Clientes clientes, NotificacaoAoCliente notificacao) {
        return new NotificadorDoCliente(clientes, notificacao);
    }

    @Bean
    AprovarOrcamentoUseCase aprovarOrcamentoUseCase(OrdemServicoRepository ordensServico, ReservaDePecas reservaDePecas, ConsultarAcompanhamentoUseCase acompanhamento, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new AprovarOrcamentoUseCase(ordensServico, reservaDePecas, acompanhamento, notificador, telemetria);
    }

    @Bean
    ConcluirDiagnosticoUseCase concluirDiagnosticoUseCase(OrdemServicoRepository ordensServico, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new ConcluirDiagnosticoUseCase(ordensServico, notificador, telemetria);
    }

    @Bean
    ConcluirExecucaoUseCase concluirExecucaoUseCase(OrdemServicoRepository ordensServico, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new ConcluirExecucaoUseCase(ordensServico, notificador, telemetria);
    }

    @Bean
    ConsultarAcompanhamentoUseCase consultarAcompanhamentoUseCase(OrdemServicoRepository ordensServico, Veiculos veiculos, Servicos servicos, Pecas pecas, Clientes clientes) {
        return new ConsultarAcompanhamentoUseCase(ordensServico, veiculos, servicos, pecas, clientes);
    }

    @Bean
    ConsultarTempoMedioExecucaoUseCase consultarTempoMedioExecucaoUseCase(OrdemServicoRepository ordensServico) {
        return new ConsultarTempoMedioExecucaoUseCase(ordensServico);
    }

    @Bean
    CriarOrdemServicoUseCase criarOrdemServicoUseCase(OrdemServicoRepository ordensServico, Clientes clientes, Veiculos veiculos, PrecificadorDeItens precificador, NotificadorDoCliente notificador) {
        return new CriarOrdemServicoUseCase(ordensServico, clientes, veiculos, precificador, notificador);
    }

    @Bean
    DetalharOrdemServicoUseCase detalharOrdemServicoUseCase(OrdemServicoRepository ordensServico) {
        return new DetalharOrdemServicoUseCase(ordensServico);
    }

    @Bean
    IncluirItensUseCase incluirItensUseCase(OrdemServicoRepository ordensServico, PrecificadorDeItens precificador) {
        return new IncluirItensUseCase(ordensServico, precificador);
    }

    @Bean
    IniciarDiagnosticoUseCase iniciarDiagnosticoUseCase(OrdemServicoRepository ordensServico, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new IniciarDiagnosticoUseCase(ordensServico, notificador, telemetria);
    }

    @Bean
    ListarOrdensServicoUseCase listarOrdensServicoUseCase(OrdemServicoRepository ordensServico) {
        return new ListarOrdensServicoUseCase(ordensServico);
    }

    @Bean
    RegistrarEntregaUseCase registrarEntregaUseCase(OrdemServicoRepository ordensServico, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new RegistrarEntregaUseCase(ordensServico, notificador, telemetria);
    }

    @Bean
    RegistrarReparoAdicionalUseCase registrarReparoAdicionalUseCase(OrdemServicoRepository ordensServico, PrecificadorDeItens precificador, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new RegistrarReparoAdicionalUseCase(ordensServico, precificador, notificador, telemetria);
    }

    @Bean
    ReprovarOrcamentoUseCase reprovarOrcamentoUseCase(OrdemServicoRepository ordensServico, ConsultarAcompanhamentoUseCase acompanhamento, NotificadorDoCliente notificador, RegistroDeTelemetria telemetria) {
        return new ReprovarOrcamentoUseCase(ordensServico, acompanhamento, notificador, telemetria);
    }
}
