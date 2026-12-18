package br.com.oficinamecanica.shared.infrastructure;

import br.com.oficinamecanica.suporte.IntegracaoBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@DisplayName("Log estruturado em JSON, correlacionado pelo identificador do gateway")
@ExtendWith(OutputCaptureExtension.class)
class CorrelacaoDaRequisicaoIT extends IntegracaoBase {

    private static final String IDENTIFICADOR_DO_GATEWAY = "Ab12Cd34Ef56Gh=";

    @Test
    @DisplayName("deve escrever uma linha JSON por requisicao, com o identificador do gateway, o caminho e o status")
    void deveEscreverALinhaDaRequisicaoEmJson(CapturedOutput saida) throws Exception {
        String token = tokenAdministrativo();

        mockMvc.perform(get(PREFIXO + "/clientes")
                .header("Authorization", "Bearer " + token)
                .header(CorrelacaoDaRequisicaoFilter.CABECALHO_DO_IDENTIFICADOR, IDENTIFICADOR_DO_GATEWAY));

        JsonNode linha = linhaDaRequisicao(saida, IDENTIFICADOR_DO_GATEWAY);
        assertThat(linha.get("message").asText()).isEqualTo("Requisicao atendida");
        assertThat(linha.get("metodo").asText()).isEqualTo("GET");
        assertThat(linha.get("caminho").asText()).isEqualTo(PREFIXO + "/clientes");
        assertThat(linha.get("status").asInt()).isEqualTo(200);
        assertThat(linha.has("duracao_ms")).isTrue();
    }

    @Test
    @DisplayName("deve registrar tambem a requisicao recusada, com o identificador e o status que a API respondeu")
    void deveRegistrarARequisicaoRecusada(CapturedOutput saida) throws Exception {
        String token = tokenAdministrativo();

        mockMvc.perform(get(PREFIXO + "/clientes/nao-e-um-uuid")
                .header("Authorization", "Bearer " + token)
                .header(CorrelacaoDaRequisicaoFilter.CABECALHO_DO_IDENTIFICADOR, IDENTIFICADOR_DO_GATEWAY));

        assertThat(linhaDaRequisicao(saida, IDENTIFICADOR_DO_GATEWAY).get("status").asInt()).isEqualTo(400);
    }

    private JsonNode linhaDaRequisicao(CapturedOutput saida, String identificador) {
        return saida.getOut().lines()
                .filter(linha -> linha.startsWith("{"))
                .map(objectMapper::readTree)
                .filter(linha -> linha.has(CorrelacaoDaRequisicaoFilter.CHAVE_DO_IDENTIFICADOR))
                .filter(linha -> identificador.equals(linha.get(CorrelacaoDaRequisicaoFilter.CHAVE_DO_IDENTIFICADOR).asText()))
                .filter(linha -> linha.has("caminho"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("nenhuma linha JSON da requisicao com o identificador " + identificador));
    }
}
