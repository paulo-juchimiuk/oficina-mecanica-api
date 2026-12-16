package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.shared.api.ApiPathPrefixConfig;
import br.com.oficinamecanica.shared.api.ErroResponse;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
@OpenAPIDefinition(
        info = @Info(title = "API da Oficina Mecanica", version = "1.0.0"),
        servers = @Server(url = "/"),
        security = @SecurityRequirement(name = SecurityConfig.ESQUEMA_JWT))
@SecurityScheme(name = SecurityConfig.ESQUEMA_JWT, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@SecurityScheme(name = SecurityConfig.ESQUEMA_JWT_DO_CLIENTE, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class SecurityConfig {

    static final String ESQUEMA_JWT = "jwtAdministrativo";
    static final String ESQUEMA_JWT_DO_CLIENTE = "jwtCliente";

    private static final String ROTA_DE_LOGIN = ApiPathPrefixConfig.PREFIXO + "/auth/login";
    private static final String ROTAS_DE_ACOMPANHAMENTO = ApiPathPrefixConfig.PREFIXO + "/acompanhamento/**";
    private static final String PAGINA_DE_RESPOSTA_AO_ORCAMENTO = "/acompanhamento.html";
    private static final String ROTA_DA_FUNCAO_DE_AUTENTICACAO = "/autenticacao";
    private static final String[] ROTAS_DA_DOCUMENTACAO = {"/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"};
    private static final String[] SONDAS_DE_SAUDE = {"/actuator/health/liveness", "/actuator/health/readiness"};

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, AuthenticationEntryPoint entryPoint, AccessDeniedHandler acessoNegado,
                                AuthenticationManagerResolver<HttpServletRequest> autenticacaoPorEmissor) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(ROTA_DE_LOGIN).permitAll()
                        .requestMatchers(ROTAS_DE_ACOMPANHAMENTO).hasAuthority(JwtConfig.AUTORIDADE_DO_CLIENTE)
                        .requestMatchers(PAGINA_DE_RESPOSTA_AO_ORCAMENTO).permitAll()
                        .requestMatchers(ROTA_DA_FUNCAO_DE_AUTENTICACAO).permitAll()
                        .requestMatchers(ROTAS_DA_DOCUMENTACAO).permitAll()
                        .requestMatchers(SONDAS_DE_SAUDE).permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().access(AuthorizationManagers.allOf(
                                AuthenticatedAuthorizationManager.authenticated(),
                                AuthorizationManagers.not(AuthorityAuthorizationManager.hasAuthority(JwtConfig.AUTORIDADE_DO_CLIENTE)))))
                .oauth2ResourceServer(recurso -> recurso
                        .authenticationManagerResolver(autenticacaoPorEmissor)
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(acessoNegado))
                .exceptionHandling(erros -> erros.authenticationEntryPoint(entryPoint).accessDeniedHandler(acessoNegado))
                .build();
    }

    @Bean
    AuthenticationEntryPoint entryPointComCorpoDeErro(ObjectMapper objectMapper) {
        return (requisicao, resposta, excecao) -> {
            resposta.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resposta.setContentType(MediaType.APPLICATION_JSON_VALUE);
            resposta.setCharacterEncoding("UTF-8");
            ErroResponse corpo = new ErroResponse("NAO_AUTORIZADO", "JWT ausente, invalido ou expirado");
            objectMapper.writeValue(resposta.getOutputStream(), corpo);
        };
    }

    @Bean
    AccessDeniedHandler acessoNegadoComCorpoDeErro(ObjectMapper objectMapper) {
        return (requisicao, resposta, excecao) -> {
            resposta.setStatus(HttpServletResponse.SC_FORBIDDEN);
            resposta.setContentType(MediaType.APPLICATION_JSON_VALUE);
            resposta.setCharacterEncoding("UTF-8");
            ErroResponse corpo = new ErroResponse("ACESSO_NEGADO", "O perfil do token nao da acesso a esta rota");
            objectMapper.writeValue(resposta.getOutputStream(), corpo);
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
