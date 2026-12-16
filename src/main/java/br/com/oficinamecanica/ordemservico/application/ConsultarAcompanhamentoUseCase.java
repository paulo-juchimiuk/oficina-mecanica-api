package br.com.oficinamecanica.ordemservico.application;

import br.com.oficinamecanica.ordemservico.domain.AcompanhamentoNaoEncontradoException;
import br.com.oficinamecanica.ordemservico.domain.Clientes;
import br.com.oficinamecanica.ordemservico.domain.CodigoAcompanhamento;
import br.com.oficinamecanica.ordemservico.domain.DescricaoDoVeiculo;
import br.com.oficinamecanica.ordemservico.domain.ItemOrcamento;
import br.com.oficinamecanica.ordemservico.domain.ItemPeca;
import br.com.oficinamecanica.ordemservico.domain.ItemServico;
import br.com.oficinamecanica.ordemservico.domain.Orcamento;
import br.com.oficinamecanica.ordemservico.domain.OrdemServico;
import br.com.oficinamecanica.ordemservico.domain.OrdemServicoRepository;
import br.com.oficinamecanica.ordemservico.domain.Pecas;
import br.com.oficinamecanica.ordemservico.domain.Servicos;
import br.com.oficinamecanica.ordemservico.domain.Veiculos;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

public class ConsultarAcompanhamentoUseCase {

    private final OrdemServicoRepository ordensServico;
    private final Veiculos veiculos;
    private final Servicos servicos;
    private final Pecas pecas;
    private final Clientes clientes;

    public ConsultarAcompanhamentoUseCase(OrdemServicoRepository ordensServico, Veiculos veiculos,
                                          Servicos servicos, Pecas pecas, Clientes clientes) {
        this.ordensServico = ordensServico;
        this.veiculos = veiculos;
        this.servicos = servicos;
        this.pecas = pecas;
        this.clientes = clientes;
    }

    public Acompanhamento executar(String codigo, String documentoDoCliente) {
        OrdemServico ordemServico = ordemDoCliente(codigo, documentoDoCliente, ordensServico::buscarPorCodigoAcompanhamento);
        Optional<Orcamento> versao = ordemServico.versaoMaisRecenteEnviada();
        return new Acompanhamento(
                ordemServico.status(),
                descricaoDoVeiculo(ordemServico.veiculoId()),
                versao,
                versao.map(orcamento -> itensDaVersao(ordemServico, orcamento.versao())).orElseGet(List::of),
                ordemServico.transicoes());
    }

    OrdemServico ordemDoClienteComTrava(String codigo, String documentoDoCliente) {
        return ordemDoCliente(codigo, documentoDoCliente, ordensServico::buscarComTravaPorCodigo);
    }

    private OrdemServico ordemDoCliente(String codigo, String documentoDoCliente,
                                        Function<CodigoAcompanhamento, Optional<OrdemServico>> busca) {
        return CodigoAcompanhamento.de(codigo)
                .flatMap(busca)
                .filter(ordemServico -> pertenceAoCliente(ordemServico, documentoDoCliente))
                .orElseThrow(AcompanhamentoNaoEncontradoException::new);
    }

    private boolean pertenceAoCliente(OrdemServico ordemServico, String documentoDoCliente) {
        return clientes.documentoDe(ordemServico.clienteId()).filter(documentoDoCliente::equals).isPresent();
    }

    private DescricaoDoVeiculo descricaoDoVeiculo(UUID veiculoId) {
        return veiculos.descricaoDe(veiculoId).orElseThrow(AcompanhamentoNaoEncontradoException::new);
    }

    private List<ItemOrcamento> itensDaVersao(OrdemServico ordemServico, int versao) {
        List<ItemServico> itensServico = ordemServico.itensDeServicoDaVersao(versao);
        List<ItemPeca> itensPeca = ordemServico.itensDePecaDaVersao(versao);
        Map<UUID, String> nomesDeServicos = servicos.nomesDe(
                itensServico.stream().map(ItemServico::servicoId).toList());
        Map<UUID, String> nomesDePecas = pecas.nomesDe(
                itensPeca.stream().map(ItemPeca::pecaId).toList());

        List<ItemOrcamento> itens = new ArrayList<>();
        itensServico.forEach(item -> itens.add(ItemOrcamento.deServico(
                nomesDeServicos.get(item.servicoId()), item.valorMaoDeObraSnapshot())));
        itensPeca.forEach(item -> itens.add(ItemOrcamento.dePeca(
                nomesDePecas.get(item.pecaId()), item.quantidade(), item.precoSnapshot())));
        return List.copyOf(itens);
    }
}
