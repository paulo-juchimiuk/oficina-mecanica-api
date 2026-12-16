package br.com.oficinamecanica.autenticacao.infrastructure;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Configuration
class JwtConfig {

    static final String EMISSOR_DA_APLICACAO = "oficina-mecanica-api";
    static final String EMISSOR_DA_AUTENTICACAO = "oficina-mecanica-autenticacao";
    static final String AUTORIDADE_DO_CLIENTE = "PERFIL_CLIENTE";

    private static final String ALGORITMO_DA_CHAVE = "HmacSHA256";
    private static final int BYTES_MINIMOS_DO_SEGREDO = 32;
    private static final String CLAIM_PERFIL = "perfil";
    private static final String PREFIXO_DA_AUTORIDADE = "PERFIL_";

    private final SecretKeySpec chaveDaAplicacao;
    private final SecretKeySpec chaveDoCliente;

    JwtConfig(@Value("${oficina.jwt.segredo}") String segredo,
              @Value("${oficina.jwt.segredo-do-cliente}") String segredoDoCliente) {
        this.chaveDaAplicacao = chave("oficina.jwt.segredo", segredo);
        this.chaveDoCliente = chave("oficina.jwt.segredo-do-cliente", segredoDoCliente);
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chaveDaAplicacao));
    }

    @Bean
    AuthenticationManagerResolver<HttpServletRequest> autenticacaoPorEmissor() {
        Map<String, AuthenticationManager> porEmissor = Map.of(
                EMISSOR_DA_APLICACAO, autenticacaoDoEmissor(chaveDaAplicacao, EMISSOR_DA_APLICACAO),
                EMISSOR_DA_AUTENTICACAO, autenticacaoDoEmissor(chaveDoCliente, EMISSOR_DA_AUTENTICACAO));
        return new JwtIssuerAuthenticationManagerResolver(porEmissor::get);
    }

    private static AuthenticationManager autenticacaoDoEmissor(SecretKeySpec chave, String emissor) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(emissor));
        JwtAuthenticationProvider provedor = new JwtAuthenticationProvider(decodificador);
        provedor.setJwtAuthenticationConverter(perfilComoAutoridade());
        return provedor::authenticate;
    }

    private static JwtAuthenticationConverter perfilComoAutoridade() {
        JwtGrantedAuthoritiesConverter perfis = new JwtGrantedAuthoritiesConverter();
        perfis.setAuthoritiesClaimName(CLAIM_PERFIL);
        perfis.setAuthorityPrefix(PREFIXO_DA_AUTORIDADE);
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(perfis);
        return conversor;
    }

    private static SecretKeySpec chave(String propriedade, String segredo) {
        byte[] bytes = segredo.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < BYTES_MINIMOS_DO_SEGREDO) {
            throw new IllegalStateException(
                    propriedade + " tem " + bytes.length + " bytes; HS256 exige no minimo " + BYTES_MINIMOS_DO_SEGREDO);
        }
        return new SecretKeySpec(bytes, ALGORITMO_DA_CHAVE);
    }
}
