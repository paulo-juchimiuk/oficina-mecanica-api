package br.com.oficinamecanica.ordemservico.api;

import br.com.oficinamecanica.suporte.IntegracaoBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSender;
import org.springframework.test.web.servlet.ResultActions;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Superficie do cliente, com o JWT do cliente")
class AcompanhamentoIT extends IntegracaoBase {

    private static final String DOCUMENTO = "10433218100";
    private static final String DOCUMENTO_DE_OUTRO_CLIENTE = "96001338914";
    private static final int QUANTIDADE_DE_PECAS = 2;
    private static final int SALDO_INICIAL = 10;

    private String token;
    private UUID veiculoId;
    private UUID servicoId;
    private UUID pecaId;

    @Value("${oficina.jwt.segredo}")
    private String segredoDaAplicacao;

    @BeforeEach
    void prepararCatalogoECadastros() throws Exception {
        token = tokenAdministrativo();
        UUID clienteId = UUID.randomUUID();
        veiculoId = UUID.randomUUID();
        servicoId = UUID.randomUUID();
        pecaId = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)",
                clienteId, "Ana Beatriz Souza", DOCUMENTO, "ana@example.com");
        jdbc.update("""
                INSERT INTO veiculo (id, placa, marca, modelo, ano, cliente_id)
                VALUES (?, 'ABC1D23', 'Volkswagen', 'Gol', 2020, ?)
                """, veiculoId, clienteId);
        jdbc.update("""
                INSERT INTO servico (id, nome, descricao, valor_mao_de_obra, moeda)
                VALUES (?, 'Troca de oleo', 'Troca completa', 120.00, 'BRL')
                """, servicoId);
        jdbc.update("""
                INSERT INTO peca (id, nome, unidade_medida, preco, moeda, saldo_em_estoque,
                                  quantidade_reservada, estoque_minimo)
                VALUES (?, 'Filtro de oleo', 'unidade', 50.00, 'BRL', ?, 0, 2)
                """, pecaId, SALDO_INICIAL);
    }

    @Test
    @DisplayName("deve consultar o progresso com o token do cliente, com o veiculo e o orcamento discriminado")
    void deveConsultarComOTokenDoCliente() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();

        consultar(codigo, tokenDoCliente(DOCUMENTO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"))
                .andExpect(jsonPath("$.veiculo").value("Volkswagen Gol ABC1D23"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.versao").value(1))
                .andExpect(jsonPath("$.orcamentoMaisRecente.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.validadeDias").value(10))
                .andExpect(jsonPath("$.orcamentoMaisRecente.total.valor").value(220.00))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens.length()").value(2))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens[0].tipo").value("SERVICO"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens[0].nome").value("Troca de oleo"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens[1].tipo").value("PECA"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens[1].nome").value("Filtro de oleo"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.itens[1].quantidade").value(QUANTIDADE_DE_PECAS))
                .andExpect(jsonPath("$.transicoesStatus.length()").value(3));
    }

    @Test
    @DisplayName("nao deve expor o rascunho ainda nao enviado, porque o Cliente so responde ao que recebeu")
    void naoDeveExporORascunhoNaoEnviado() throws Exception {
        String codigo = codigoDeOrdemComRascunho();

        consultar(codigo, tokenDoCliente(DOCUMENTO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_DIAGNOSTICO"))
                .andExpect(jsonPath("$.orcamentoMaisRecente").value(nullValue()));
    }

    @Test
    @DisplayName("deve responder 404 UNIFORME para codigo inexistente e para codigo malformado")
    void deveResponder404Uniforme() throws Exception {
        String inexistente = "ACMP-" + "0".repeat(32);

        String corpoDoInexistente = consultar(inexistente, tokenDoCliente(DOCUMENTO))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        String corpoDoMalformado = consultar("nao-e-um-codigo", tokenDoCliente(DOCUMENTO))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertThat(corpoDoMalformado).isEqualTo(corpoDoInexistente);
        assertThat(corpoDoInexistente).doesNotContain(inexistente);
    }

    @Test
    @DisplayName("deve aprovar com o token do cliente, levar a OS a Em execucao e reservar as pecas da versao aprovada")
    void deveAprovarEReservarAsPecas() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();

        aprovar(codigo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_EXECUCAO"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.situacao").value("APROVADO"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.dataResposta").exists());

        assertThat(contar("SELECT COUNT(*) FROM reserva_peca WHERE peca_id = '" + pecaId + "'"
                + " AND situacao = 'ATIVA'")).isEqualTo(1);
        assertThat(contar("SELECT quantidade_reservada FROM peca WHERE id = '" + pecaId + "'"))
                .isEqualTo(QUANTIDADE_DE_PECAS);
        assertThat(contar("SELECT saldo_em_estoque FROM peca WHERE id = '" + pecaId + "'"))
                .isEqualTo(SALDO_INICIAL);
    }

    @Test
    @DisplayName("deve levar a OS a Cancelada quando o Cliente reprova sem nenhuma versao aprovada")
    void deveCancelarNaReprovacaoSemVersaoAprovada() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();

        reprovar(codigo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"))
                .andExpect(jsonPath("$.orcamentoMaisRecente.situacao").value("REPROVADO"));

        assertThat(contar("SELECT COUNT(*) FROM reserva_peca")).isZero();
    }

    @Test
    @DisplayName("deve responder 409 ao aprovar ou reprovar uma OS que ja saiu de Aguardando aprovacao")
    void deveResponder409ForaDeAguardandoAprovacao() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();
        aprovar(codigo).andExpect(status().isOk());

        aprovar(codigo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICAO_INVALIDA"));
        reprovar(codigo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICAO_INVALIDA"));
    }

    @Test
    @DisplayName("deve responder 404 ao aprovar ou reprovar com codigo que nao existe")
    void deveResponder404ComCodigoInexistente() throws Exception {
        String inexistente = "ACMP-" + "f".repeat(32);

        aprovar(inexistente).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("ACOMPANHAMENTO_NAO_ENCONTRADO"));
        reprovar(inexistente).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("ACOMPANHAMENTO_NAO_ENCONTRADO"));
    }

    @Test
    @DisplayName("deve responder 409 ao aprovar uma OS que ainda nao recebeu orcamento")
    void deveResponder409SemOrcamentoEnviado() throws Exception {
        String codigo = codigoDeOrdemComRascunho();

        aprovar(codigo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICAO_INVALIDA"));
    }

    @Test
    @DisplayName("deve servir sem token a pagina de resposta ao orcamento, que pede o CPF antes de chamar as rotas do cliente")
    void deveServirAPaginaDeRespostaSemToken() throws Exception {
        String pagina = mockMvc.perform(get("/acompanhamento.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(pagina)
                .contains("Aprovar orçamento")
                .contains("Recusar orçamento")
                .contains(PREFIXO + "/acompanhamento/")
                .contains("/orcamento/aprovacao")
                .contains("/orcamento/reprovacao")
                .contains("CPF")
                .contains("/autenticacao")
                .contains("Authorization");
    }

    @Test
    @DisplayName("deve responder 401 sem token, porque o codigo de acompanhamento deixou de ser credencial")
    void deveResponder401SemToken() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();

        mockMvc.perform(get(PREFIXO + "/acompanhamento/" + codigo))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTORIZADO"));
        mockMvc.perform(post(PREFIXO + "/acompanhamento/" + codigo + "/orcamento/aprovacao"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 404 uniforme para a OS de outro cliente, e nao aprovar")
    void deveResponder404ParaOrdemDeOutroCliente() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();
        String deOutroCliente = tokenDoCliente(DOCUMENTO_DE_OUTRO_CLIENTE);
        String corpoDoInexistente = consultar("ACMP-" + "0".repeat(32), deOutroCliente)
                .andReturn().getResponse().getContentAsString();
        int emailsAntesDasTentativas = emailsEnviados().size();

        String corpoDaDeOutro = consultar(codigo, deOutroCliente)
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(post(PREFIXO + "/acompanhamento/" + codigo + "/orcamento/aprovacao")
                        .header("Authorization", "Bearer " + deOutroCliente))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(PREFIXO + "/acompanhamento/" + codigo + "/orcamento/reprovacao")
                        .header("Authorization", "Bearer " + deOutroCliente))
                .andExpect(status().isNotFound());

        assertThat(corpoDaDeOutro).isEqualTo(corpoDoInexistente);
        assertThat(emailsEnviados()).hasSize(emailsAntesDasTentativas);
        consultar(codigo, tokenDoCliente(DOCUMENTO)).andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"));
    }

    @Test
    @DisplayName("deve responder 403 ao token de funcionario nas rotas do cliente")
    void deveResponder403AoTokenDeFuncionario() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();

        consultar(codigo, token)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Test
    @DisplayName("deve responder 403 ao token do cliente nas rotas administrativas")
    void deveResponder403AoClienteNasRotasAdministrativas() throws Exception {
        mockMvc.perform(get(PREFIXO + "/clientes").header("Authorization", "Bearer " + tokenDoCliente(DOCUMENTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Test
    @DisplayName("deve responder 401 ao token do emissor do cliente assinado com outro segredo")
    void deveResponder401ATokenDeOutroSegredo() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();
        String forjado = tokenAssinado(EMISSOR_DA_AUTENTICACAO, DOCUMENTO, PERFIL_CLIENTE,
                "outro-segredo-qualquer-com-mais-de-trinta-e-dois-bytes");

        consultar(codigo, forjado).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 401 ao token de funcionario assinado com o segredo do cliente, declarando o emissor da aplicacao")
    void deveResponder401AoEmissorTrocado() throws Exception {
        String trocado = tokenAssinado("oficina-mecanica-api", DOCUMENTO, PERFIL_DE_FUNCIONARIO, segredoDoCliente);

        mockMvc.perform(get(PREFIXO + "/clientes").header("Authorization", "Bearer " + trocado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 401 ao token assinado com o segredo do cliente, mas com perfil de funcionario, nas rotas administrativas")
    void deveResponder401AoSegredoDoClienteComPerfilDeFuncionario() throws Exception {
        String forjado = tokenAssinado(EMISSOR_DA_AUTENTICACAO, DOCUMENTO, PERFIL_DE_FUNCIONARIO, segredoDoCliente);

        mockMvc.perform(get(PREFIXO + "/clientes").header("Authorization", "Bearer " + forjado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 401 ao token assinado com o segredo do cliente e sem perfil, nas rotas administrativas")
    void deveResponder401AoSegredoDoClienteSemPerfil() throws Exception {
        String semPerfil = tokenAssinado(EMISSOR_DA_AUTENTICACAO, DOCUMENTO, null, segredoDoCliente);

        mockMvc.perform(get(PREFIXO + "/clientes").header("Authorization", "Bearer " + semPerfil))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 401 ao token assinado com o segredo da aplicacao, mas com perfil de cliente, nas rotas do cliente")
    void deveResponder401AoSegredoDaAplicacaoComPerfilDeCliente() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();
        String forjado = tokenAssinado("oficina-mecanica-api", DOCUMENTO, PERFIL_CLIENTE, segredoDaAplicacao);

        consultar(codigo, forjado).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 401 ao token da aplicacao com dois perfis, o de cliente e o de funcionario, nas rotas do cliente")
    void deveResponder401AoTokenDaAplicacaoComDoisPerfis() throws Exception {
        String codigo = codigoDeOrdemAguardandoAprovacao();
        String doisPerfis = PERFIL_CLIENTE + " " + PERFIL_DE_FUNCIONARIO;
        String forjado = tokenAssinado("oficina-mecanica-api", DOCUMENTO, doisPerfis, segredoDaAplicacao);

        consultar(codigo, forjado).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve responder 404 a rota da funcao de autenticacao, que a pagina le como ambiente sem a funcao")
    void deveResponder404ARotaDaFuncaoDeAutenticacao() throws Exception {
        mockMvc.perform(post("/autenticacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documento\": \"" + DOCUMENTO + "\"}"))
                .andExpect(status().isNotFound());
    }

    private ResultActions consultar(String codigo, String tokenDeAcesso) throws Exception {
        return mockMvc.perform(get(PREFIXO + "/acompanhamento/" + codigo)
                .header("Authorization", "Bearer " + tokenDeAcesso));
    }

    private ResultActions aprovar(String codigo) throws Exception {
        return mockMvc.perform(post(PREFIXO + "/acompanhamento/" + codigo + "/orcamento/aprovacao")
                .header("Authorization", "Bearer " + tokenDoCliente(DOCUMENTO)));
    }

    private ResultActions reprovar(String codigo) throws Exception {
        return mockMvc.perform(post(PREFIXO + "/acompanhamento/" + codigo + "/orcamento/reprovacao")
                .header("Authorization", "Bearer " + tokenDoCliente(DOCUMENTO)));
    }

    private String codigoDeOrdemComRascunho() throws Exception {
        String corpo = mockMvc.perform(post(PREFIXO + "/ordens-servico")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentoCliente": "%s", "veiculoId": "%s"}
                                """.formatted(DOCUMENTO, veiculoId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(objectMapper.readTree(corpo).get("id").asText());
        String codigo = objectMapper.readTree(corpo).get("codigoAcompanhamento").asText();

        mockMvc.perform(post(PREFIXO + "/ordens-servico/" + id + "/diagnostico/inicio")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(post(PREFIXO + "/ordens-servico/" + id + "/itens")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itensServico": [{"servicoId": "%s"}],
                                 "itensPeca": [{"pecaId": "%s", "quantidade": %d}]}
                                """.formatted(servicoId, pecaId, QUANTIDADE_DE_PECAS)))
                .andExpect(status().isOk());
        return codigo;
    }

    private String codigoDeOrdemAguardandoAprovacao() throws Exception {
        String codigo = codigoDeOrdemComRascunho();
        UUID id = jdbc.queryForObject(
                "SELECT id FROM ordem_servico WHERE codigo_acompanhamento = ?", UUID.class, codigo);
        mockMvc.perform(post(PREFIXO + "/ordens-servico/" + id + "/diagnostico/conclusao")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        return codigo;
    }

    private int contar(String consulta) {
        return jdbc.queryForObject(consulta, Integer.class);
    }
}
