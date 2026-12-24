# oficina-mecanica-api

API de gestão para oficina mecânica de médio porte: ordem de serviço, orçamento com aprovação do cliente, controle de estoque e acompanhamento do atendimento. Back-end em **Clean Architecture**, com o domínio modelado por DDD.

Tech Challenge da pós-graduação em Arquitetura de Software (FIAP). A **Fase 1** entregou o domínio, a API e o ambiente local. A **Fase 2** evolui esta mesma aplicação: a arquitetura passa a ser Clean Architecture com a regra de dependência provada no build (ADR-025), e o atendimento ganha o pedido inicial do cliente na abertura, a fila de atendimento com exclusão lógica das encerradas, a notificação externa de aprovação do orçamento e o aviso por e-mail a cada mudança de status (ADR-026). E a aplicação passa a rodar em Kubernetes na AWS, num cluster EKS que o Terraform provisiona junto com o banco (ADR-028), publicada por manifestos e por uma pipeline de CI/CD que também provisiona e destrói o ambiente, com escala automática pela CPU (ADR-029). A **Fase 3** divide a solução em quatro repositórios (ADR-030): o cluster e o balanceador interno num repositório de Terraform, o banco, que passa a ser gerenciado, um Amazon RDS for PostgreSQL, em outro (ADR-031), a autenticação e o API Gateway num terceiro (ADR-036), e esta aplicação, publicada por pull request em homologação e em produção (ADR-032, ADR-037).

## Objetivos

A oficina atende, diagnostica, executa e entrega usando anotação manual e planilha, e é dessa forma de trabalho que nascem os cinco problemas que este sistema existe para resolver: erro na priorização dos atendimentos, falha no controle de peças e insumos, dificuldade de acompanhar o status dos serviços, perda do histórico de clientes e veículos, e ineficiência no fluxo de orçamentos e autorizações.

A primeira versão substituiu a planilha pelo registro que o próprio fluxo de trabalho produz: cada mudança de status é gravada com data e hora pela ação que a causou, o orçamento nasce dos itens lançados e vai ao cliente para aprovação, a peça é separada para a OS na aprovação do orçamento e só sai do saldo quando o Mecânico a retira, e o cliente acompanha a própria Ordem de Serviço sem depender de telefonema.

A segunda versão fez a arquitetura e o ambiente sustentarem essa operação:
- **a arquitetura** passou a ser Clean Architecture, com a regra de dependência provada no build (ADR-025);
- **o atendimento** ganhou o pedido inicial na abertura, a fila de atendimento, a resposta ao orçamento por notificação externa e o aviso por e-mail a cada mudança de status (ADR-026);
- **o ambiente** passou a nascer de código, no Kubernetes, publicado por pipeline e com escala automática pela CPU (ADR-027, ADR-029).

**O objetivo desta fase é elevar a aplicação a um nível de operação corporativa**, com práticas de nuvem, infraestrutura como código, segurança e observabilidade. A oficina se expandiu para várias unidades, a base de clientes cresce, e a direção quer cinco coisas:

| O que a direção quer | A resposta |
|---|---|
| Controlar acessos e autenticações com segurança | O cliente se identifica pelo CPF numa função serverless, que emite um JWT de emissor próprio. O API Gateway confere esse token na borda, e a aplicação o confere de novo, junto com o dono da OS (ADR-033, ADR-034, ADR-036) |
| Monitorar o ambiente e detectar gargalos em tempo real | O New Relic recebe a latência das APIs, a CPU e a memória do cluster, a saúde, os logs em JSON com o identificador de cada requisição e as falhas, e alerta por e-mail a falha no processamento das ordens de serviço (RFC-004, ADR-038) |
| Adotar soluções serverless para autenticação e notificações | A autenticação é uma função na AWS Lambda. O aviso ao cliente continua na aplicação, atômico com a transição que o gera: levá-lo para uma função quebraria essa garantia ou exigiria uma fila (ADR-035) |
| Segregar a aplicação em repositórios organizados com CI/CD completo | Quatro repositórios, cada um com a própria pipeline, branches protegidas e publicação por pull request em homologação e em produção (ADR-030, ADR-032, ADR-037) |
| Melhorar e documentar a modelagem do banco de dados | O banco passa a ser gerenciado, um Amazon RDS for PostgreSQL 18 (ADR-031). O [documento do banco](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco/blob/main/docs/banco.md) traz a justificativa, os ajustes no modelo, o diagrama ER e os relacionamentos |

O recorte segue sendo de MVP: back-end, com gestão de ordens de serviço, clientes e peças, e a única tela é a página pública de resposta ao orçamento.

## Documentação

| O quê | Onde |
|---|---|
| Os quatro repositórios, cada um com as instruções de execução e o próprio desenho no README | este, [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes), [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco) e [`oficina-mecanica-autenticacao`](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao) |
| O Diagrama de Componentes e os diagramas de sequência da autenticação e da abertura de OS | [Desenho da arquitetura](#desenho-da-arquitetura), neste README |
| O desenho de cada repositório | a API REST em [Desenho da arquitetura](#desenho-da-arquitetura); o cluster, o banco e a autenticação na seção "O desenho" do README de cada um: [cluster](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#o-desenho), [banco](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco#o-desenho), [autenticação](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao#o-desenho) |
| O banco de dados: a justificativa da escolha, os ajustes no modelo relacional, o diagrama ER e os relacionamentos | [`docs/banco.md`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco/blob/main/docs/banco.md), no repositório do banco |
| Os RFCs, as propostas das decisões técnicas da fase | [`docs/rfcs/`](docs/rfcs/), do RFC-001 ao RFC-004 |
| Os ADRs, as 38 decisões de arquitetura | [`docs/decisoes.md`](docs/decisoes.md) |
| O contrato da API, o Swagger e a collection do Postman | [Collection das APIs](#collection-das-apis-swagger-contrato-openapi-e-postman), neste README |
| A estratégia de testes | [`docs/estrategia-testes.md`](docs/estrategia-testes.md) |
| A documentação DDD: Event Storming dos dois fluxos, Domain Storytelling (AS-IS e TO-BE), Context Map com os subdomínios, modelo de domínio, Linguagem Ubíqua e o C4 nos níveis de Contexto e de Contêiner | [quadro no Miro](https://miro.com/app/board/uXjVHuneCTk=/?share_link_id=665030044859) |

## Vídeo de demonstração

O vídeo da Fase 2 mostra o ambiente em execução na AWS: o provisionamento da infraestrutura, a pipeline de CI/CD, o deploy no cluster, o consumo das APIs e a escalabilidade automática.

**Link do vídeo da Fase 2:** https://youtu.be/syAbocY3Xqw

## O que o sistema faz

- **Ordem de Serviço** com máquina de estados (Recebida, Em diagnóstico, Aguardando aprovação, Em execução, Finalizada, Entregue, mais Cancelada, o sétimo status decidido no ADR-008), com mudança automática de status conforme as ações no sistema.
- **Orçamento** gerado automaticamente a partir dos itens de serviço e de peça, enviado ao cliente por e-mail, e respondido pela **notificação externa de aprovação ou de recusa**: duas rotas que o cliente chama portando o código de acompanhamento da OS e o JWT que ele obtém pelo CPF, sem conta nem senha (ADR-033). O e-mail do orçamento leva o link de uma página de resposta, que pede o CPF e mostra os botões de aprovar e de recusar que chamam essas rotas.
- **CRUDs** de clientes, veículos, serviços e peças, este último com controle de estoque (reserva, baixa, entrada e consulta de peças abaixo do estoque mínimo).
- **Atualização de status por e-mail:** o e-mail do orçamento leva o cliente à página de resposta, e o clique em aprovar ou em recusar muda o status da OS pela notificação externa. **A leitura adotada do requisito é esta**, e ela está fundamentada no ADR-026. Como complemento, toda transição de status envia ao cliente um e-mail com o status novo e o endereço de acompanhamento, que é a mesma página. O envio é atômico com a transição: se o e-mail não sai, a transição não acontece, porque falha visível é preferível a notificação perdida em silêncio. A transição que gera orçamento é notificada pelo e-mail do orçamento, que já carrega o status novo e o mesmo endereço, então cada transição produz exatamente um e-mail.
- **Tempo médio de execução** dos serviços, calculado a partir dos timestamps das transições de status.
- **Autenticação JWT** nas APIs administrativas, **autenticação do cliente pelo CPF**, por uma função serverless e o API Gateway (ADR-033, ADR-034, ADR-035), e validação de dados sensíveis (documento e placa) como regra de domínio.

### Status da OS: o nome no enunciado da fase e o identificador da API

O enunciado da fase nomeia os status em português corrente, e a API responde identificadores. A tabela liga um ao outro, para que a palavra do enunciado leve ao campo certo; a escolha de manter os identificadores está no ADR-026.

| Nome no enunciado da fase | Identificador na API |
|---|---|
| Recebida | `RECEBIDA` |
| Diagnóstico | `EM_DIAGNOSTICO` |
| Aguardando Aprovação | `AGUARDANDO_APROVACAO` |
| Execução | `EM_EXECUCAO` |
| Finalizada | `FINALIZADA` |
| Entregue | `ENTREGUE` |
| Cancelada (sétimo status, ADR-008) | `CANCELADA` |

A **listagem sem filtro** devolve a fila de atendimento nesta ordem de prioridade: `EM_EXECUCAO`, `AGUARDANDO_APROVACAO`, `EM_DIAGNOSTICO`, `RECEBIDA`, e dentro do mesmo status da mais antiga para a mais nova. As OSs `FINALIZADA`, `ENTREGUE` e `CANCELADA` ficam fora dela. **A exclusão é lógica:** o registro continua respondendo pela consulta por identificador e reaparece quando o filtro `?status=` o pede.

## Tecnologias

| Tecnologia | Versão | Para quê |
|---|---|---|
| Java | 25, fixada em [`.sdkmanrc`](.sdkmanrc) (25.0.4) | a linguagem (ADR-001) |
| Spring Boot | 4.1.0 | REST, validação, JPA, segurança com JWT e e-mail |
| Maven | 3.9.16 na imagem ([`Dockerfile`](Dockerfile)), 3.9.9 testado na execução local | o build |
| PostgreSQL | 18: `postgres:18-alpine` no compose, Amazon RDS na nuvem | o banco (ADR-002, ADR-031) |
| Flyway | o da versão do Spring Boot | o schema, criado no boot |
| springdoc-openapi | 3.1.0 | o Swagger, gerado do código |
| JUnit, Testcontainers e ArchUnit | Testcontainers 2.0.5, ArchUnit 1.4.1 | os testes, contra o banco real, e a regra de dependência da arquitetura |
| JaCoCo | 0.8.15 | a cobertura e o gate de 80% nos domínios |
| Mailpit | `axllent/mailpit:v1.21` | a caixa de e-mail do ambiente |
| Docker e Docker Compose | testado com 29.8.2 e v5.5.1 | a imagem da aplicação e a execução local |
| Kubernetes | 1.35, no Amazon EKS | a publicação, com HPA |
| Agente Java do New Relic | 9.6.0, fixado no [`pom.xml`](pom.xml) | a observabilidade na nuvem: transações, erros, logs e o evento de negócio (ADR-038) |
| GitHub Actions e GitHub Container Registry | runner `ubuntu-24.04` | a pipeline e o registro da imagem |

## Desenho da arquitetura

Os desenhos seguem as notações da disciplina de Documentação de Arquiteturas de Soluções: o C4 Model para contêineres e componentes, continuando o C4 de Contexto e de Contêiner da documentação DDD, e o diagrama de sequência da UML para os fluxos. O ambiente desenhado é criado e destruído a cada uso (ADR-030).

### Diagrama de Componentes

![Diagrama de Componentes: as pessoas chamam o API Gateway, que valida o token do cliente no autorizador, leva a autenticação à função e encaminha à API REST no EKS; a função e a API leem o banco RDS, a API envia e-mail, e o New Relic recebe a aplicação e o cluster e lê o CloudWatch](docs/arquitetura/diagrama-de-componentes.svg)

A solução inteira na AWS: a nuvem, a borda, as APIs, a função de autenticação, o banco gerenciado e o monitoramento no New Relic. O nome é o que o enunciado dá ao desenho, e o nível é o de contêiner, como o Container Diagram do C4 Model: o diagrama de componentes do C4 abre um contêiner só, e esta visão atravessa vários. O nível de componente da API REST está mais abaixo.

### Diagramas de sequência

#### Autenticação do cliente

![Diagrama de sequência da autenticação: o cliente envia o CPF ao gateway, a função valida, consulta o banco e devolve o JWT; depois, o cliente acompanha a OS com o token, o autorizador o valida e a API REST confere o token e o dono da OS](docs/arquitetura/sequencia-autenticacao.svg)

O cliente obtém o JWT pelo CPF na função de autenticação e o usa nas rotas de acompanhamento. Lá, o autorizador o confere na borda, e a aplicação o confere de novo, junto com o dono da OS. Sem o cabeçalho `Authorization`, o gateway responde 401 antes de chamar o autorizador.

#### Abertura de ordem de serviço

![Diagrama de sequência da abertura de OS: o atendente, autenticado pelo login, envia o pedido ao gateway, que encaminha à API REST; a API confere o cliente e o dono do veículo, abre a OS em RECEBIDA, grava e avisa o cliente por e-mail](docs/arquitetura/sequencia-abertura-de-os.svg)

O funcionário, autenticado pelo login, abre a OS. A aplicação confere o cliente e o dono do veículo, grava a OS em `RECEBIDA` e avisa o cliente por e-mail, numa transação só.

### Componentes da API REST

![Diagrama de componentes da API REST: controllers e presenters, casos de uso, entidades e portas, gateways e configuração, com o API Gateway, o banco de dados, o serviço de e-mail e o New Relic](docs/arquitetura/api-rest.svg)

O contêiner da API REST aberto, no nível de componente do C4 Model: os quatro pacotes de cada contexto delimitado, com as dependências apontando para o domínio. Os pacotes estão em "Estrutura do projeto", e a regra de dependência, com o teste que a prova, no ADR-025.

O cluster, o banco e a autenticação têm o próprio desenho no README de cada repositório, e o diagrama entidade-relacionamento está no [documento do banco](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco/blob/main/docs/banco.md).

## Pré-requisitos

| Caminho | Ferramenta | Versão testada |
|---|---|---|
| Execução local com Docker Compose | Docker Engine | 29.8.2 |
| Execução local com Docker Compose | Docker Compose | v5.5.1 |
| Execução local sem Docker e testes | Java | 25.0.4, fixada em [`.sdkmanrc`](.sdkmanrc) |
| Execução local sem Docker e testes | Maven | 3.9.9 |
| Deploy em Kubernetes | conta AWS e `aws` CLI | 2.37.9 |
| Deploy em Kubernetes | `kubectl` | v1.35.9 |
| Deploy em Kubernetes | `jq` | 1.8.1 |

O Terraform não é pré-requisito deste repositório: ele está nos três repositórios de infraestrutura, com os próprios pré-requisitos.

## Execução local com Docker Compose

Pré-requisitos: Docker e Docker Compose, com as portas **5432**, **8080**, **1025** e **8025** livres. Se houver um PostgreSQL ou outra aplicação ocupando alguma delas na máquina, o `docker compose up` falha com `port is already allocated`: pare o serviço local, ou ajuste o mapeamento no `docker-compose.yml`.

```bash
docker compose up --build
```

O ambiente sobe **populado**: o Flyway cria o schema e, logo depois, o serviço `seed` carrega os dados de demonstração, então não é preciso cadastrar nada para testar.

**Confira que a carga terminou bem.** O `docker compose up` não propaga a falha de um contêiner de tarefa única, então ele pode devolver sucesso com o banco vazio. O comando acima segura o terminal enquanto o ambiente estiver de pé, então **abra outro terminal** para conferir:

```bash
docker compose ps -a    # seed deve estar Exited (0); qualquer outro código é falha
docker compose logs seed
```

O `seed` é um contêiner de tarefa única: espera o schema existir, carrega uma vez e termina, então vê-lo sair da lista de contêineres em execução é o esperado. Os dados de demonstração e o script que os carrega vivem em [`seed/`](seed/), e não em `db/migration`, pelo motivo registrado no ADR-015.

O que já vem carregado: **uma Ordem de Serviço em cada um dos sete status**, com o histórico completo de transições (insumo do tempo médio de execução), clientes PF e PJ, veículos nos dois formatos de placa, catálogo de serviços e peças com saldo e estoque mínimo.

- Usuário administrativo de demonstração: login `admin`, senha `admin123`. Vem na carga de demonstração, que é a mesma no Docker Compose e no ambiente efêmero da nuvem. É uma credencial de avaliação, pública como este repositório, e não serve a nenhum ambiente real.
- Segredos de assinatura do JWT de funcionário e do JWT de cliente: fixados no `application.yml` e no `docker-compose.yml`, **apenas para o ambiente local de avaliação**, para que o ambiente suba sem configuração externa. Como eles estão versionados, qualquer pessoa com o repositório emite um token válido, então **estes valores não servem a nenhum ambiente real**; lá eles entram pelas variáveis `JWT_SEGREDO` e `JWT_SEGREDO_DO_CLIENTE`.
- As Ordens de Serviço em estado **vivo** (recebida, em diagnóstico, aguardando aprovação, em execução) têm datas **relativas ao momento da carga**, de propósito: elas mantêm a ordem aguardando aprovação dentro da janela em que o lembrete é devido, em vez de o ambiente envelhecer junto com o arquivo. O disparo automático do lembrete **não faz parte do MVP** (ADR-008); o que o ambiente entrega é o estado que o torna devido. As **encerradas** mantêm data absoluta no passado, porque são histórico. As duas concluídas alimentam o tempo médio de execução; a cancelada não, porque nunca entrou em execução.
- A carga acontece na **primeira subida**. Como o banco usa volume nomeado, subir de novo não recarrega, e o serviço `seed` detecta que já há dados e não faz nada. Para recomeçar do zero, `docker compose down -v && docker compose up --build`.

- API: `http://localhost:8080/api/v1`
- Banco: PostgreSQL 18 em `localhost:5432` (base, usuário e senha `oficina`, `oficina` e `oficina_local`, apenas para o ambiente local). O papel só de leitura `autenticacao` nasce na migration com a senha `autenticacao_local`, também só para o ambiente local; na nuvem, a senha vem do Secrets Manager
- Caixa de e-mail do ambiente: `http://localhost:8025`. É onde chegam o orçamento e o aviso de cada mudança de status, sem provedor externo e sem credencial (ADR-007).

## Collection das APIs: Swagger, contrato OpenAPI e Postman

Com o ambiente de pé:

- Interface: http://localhost:8080/swagger-ui.html
- Especificação: http://localhost:8080/v3/api-docs
- Contrato fonte versionado: [`openapi.yaml`](openapi.yaml)

As duas primeiras servem a especificação **gerada a partir do código**, e ela difere do contrato versionado em conteúdo, não em quantidade de rotas: a especificação gerada traz o título e a área de negócio de cada operação, mas **nenhuma delas tem descrição longa**; **não publica as respostas de erro nem o schema `Erro`**; não carrega as restrições de valor monetário (mínimo, teto e moeda única); **não traz o `info.description`**, que é onde moram as convenções de autorização e de erro de protocolo; expõe uma propriedade de validação de campo cruzado que o contrato não tem; e sai em OpenAPI 3.1.0 contra 3.0.3 do arquivo versionado. **O `openapi.yaml` é a fonte de verdade do contrato completo**, e é ele que deve ser lido para conhecer o contrato; o Swagger UI serve para experimentar as chamadas.

A documentação, o login, a página de resposta ao orçamento (`/acompanhamento.html`) e as duas sondas de saúde (`/actuator/health/liveness` e `/actuator/health/readiness`) são públicos: a página pelo ADR-026, porque é estática e só pede o CPF, e as sondas porque o Kubernetes as consulta sem credencial. As sondas leem só o estado de disponibilidade da própria aplicação, sem consultar banco nem e-mail, então uma chamada anônima não gera trabalho fora dela. A raiz `/actuator/health` exige JWT, e nenhum outro endpoint do actuator é exposto. As três rotas de acompanhamento exigem o **JWT do cliente** (ADR-033), e todas as demais **sob `/api/v1`** exigem o **JWT de funcionário**.

**A superfície do cliente fica na nuvem.** O JWT do cliente é emitido pela função de autenticação por CPF, que existe só no ambiente na AWS, atrás do API Gateway. No ambiente local a página de resposta abre, em http://localhost:8080/acompanhamento.html?codigo=ACMP-e5a312adaec084e9ea783e0ff3f142a6, com o formulário de CPF da Ordem de Serviço que a carga deixa aguardando aprovação, e, ao enviar um CPF, avisa que a identificação não está disponível ali; o ciclo da OS se percorre inteiro pelas rotas de funcionário até `AGUARDANDO_APROVACAO`, e a aprovação pelo cliente se demonstra pelo gateway, com os comandos do README do [`oficina-mecanica-autenticacao`](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao#como-conferir).

**A collection do Postman**, [`docs/oficina-demo.postman_collection.json`](docs/oficina-demo.postman_collection.json), percorre a solução pelo API Gateway:
- **Demonstração:** a autenticação do cliente pelo CPF, o acompanhamento sem e com o token, e uma OS da abertura até `ENTREGUE`.
- **Preparação do painel:** leva a OS da carga que está em diagnóstico até `ENTREGUE`, para o tempo médio por status do dashboard ter as três barras.
- **Alerta:** a abertura de uma OS com o e-mail parado, que responde 500 e, na nuvem, abre o alerta do New Relic. Ela roda sozinha: no compose, com `docker compose stop email` antes e `docker compose start email` depois; na nuvem, com o `scale` e o `wait` do bloco do alerta do README do [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes). Com o e-mail de pé, ela abre uma OS nova e não mexe na carga.

A variável `gateway` recebe o endereço do gateway, que o resumo do `apply` do repositório da autenticação mostra. Com `http://localhost:8080`, a collection roda contra o Docker Compose até onde a autenticação do cliente não é necessária. Na Demonstração, as chamadas de funcionário passam até a 8, com a OS em `AGUARDANDO_APROVACAO`; as do cliente (1, 2, 4 e 9) pedem o gateway, e as 10 a 12 dependem da aprovação da 9. A Preparação do painel também pede o gateway.

## Autenticação

`POST /api/v1/auth/login` é público e devolve o token; as demais rotas administrativas exigem o cabeçalho `Authorization: Bearer <token>` e respondem `401` com corpo JSON `{"codigo": "NAO_AUTORIZADO", "mensagem": "..."}` quando o token está ausente, é inválido ou expirou.

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"login":"admin","senha":"admin123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/clientes
```

O token é HS256, com validade padrão de 60 minutos, assinado com o segredo de `oficina.jwt.segredo`. O segredo precisa ter no mínimo 32 bytes: abaixo disso a aplicação **não sobe**, e falha com a contagem de bytes na mensagem, em vez de quebrar no primeiro login.

**O cliente** se identifica pelo CPF na função de autenticação, `POST /autenticacao` no API Gateway, e recebe um JWT de outro emissor, `oficina-mecanica-autenticacao`, conferido com outro segredo, o de `oficina.jwt.segredo-do-cliente` (variável `JWT_SEGREDO_DO_CLIENTE`). A aplicação escolhe o segredo pelo emissor do token (ADR-034). O token do cliente abre só as três rotas de acompanhamento, e só da Ordem de Serviço dele: a de outro cliente responde o mesmo 404 de um código inexistente. O de funcionário não abre essas três. Fora do que abre, cada um responde `403` com `{"codigo": "ACESSO_NEGADO", ...}`. Pelo gateway, as rotas do cliente passam antes pelo autorizador, e a recusa é dele: `401` sem o cabeçalho `Authorization`, e `403` com `{"message": "Forbidden"}` para qualquer token que ele não aceite, inclusive o de funcionário.

## Execução local sem Docker

Requer **Java 25** e Maven. A versão exata do JDK está fixada em [`.sdkmanrc`](.sdkmanrc); com SDKMAN, basta `sdk env` na raiz do projeto.

```bash
docker compose up banco email -d    # sobe o PostgreSQL e a caixa de e-mail
TZ=UTC mvn spring-boot:run          # cria o schema pelo Flyway
```

**O `TZ=UTC` não é enfeite.** As colunas de data e hora são `TIMESTAMP` sem fuso, e o driver JDBC impõe o fuso da JVM à sessão do banco, inclusive ao `NOW()` avaliado no servidor. Os dados de demonstração são carregados por um contêiner em UTC; a aplicação rodando fora do Docker herdaria o fuso da máquina, e as duas escritas ficariam em relógios diferentes. Em fuso a oeste de Brasília isso chega a gravar uma transição **antes** da transição inicial da própria Ordem de Serviço, o que corrompe o tempo médio de execução (ADR-008). Pelo `docker compose up`, todos os contêineres estão em UTC e o problema não existe.

Este caminho sobe o banco **vazio**, porque o serviço `seed` não entra nele. O `mvn spring-boot:run` também segura o terminal, então, com a aplicação de pé e o schema criado, carregue os dados de demonstração **em outro terminal**:

```bash
docker compose run --rm --no-deps seed
```

## O ambiente na AWS

**Quem não tem conta AWS roda a aplicação pela [execução local com Docker Compose](#execução-local-com-docker-compose).** Esta seção reproduz o ambiente na nuvem, e ele custa cerca de US$ 0,25 por hora com tudo de pé.

O ambiente é provisionado por Terraform em três repositórios, e este publica a aplicação nele (ADR-030). Um repositório lê o que outro criou por parâmetros do SSM Parameter Store, com o prefixo `/oficina/`, e por isso a ordem de subida é a das dependências:

| Ordem | Repositório | O que cria |
|---|---|---|
| 1 | [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes) | a rede, o cluster EKS de dois nós com o `metrics-server`, o namespace `oficina`, o balanceador interno, o segredo do JWT de funcionário, e a observabilidade: a coleta do cluster, o Secret `observabilidade`, o dashboard e os alertas do New Relic (ADR-031, ADR-036, ADR-038) |
| 2 | [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco) | o banco gerenciado, Amazon RDS for PostgreSQL 18, nas sub-redes privadas da VPC (ADR-031) |
| 3 | [`oficina-mecanica-autenticacao`](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao) | a função de autenticação e o API Gateway |
| 4 | este | a publicação da aplicação no cluster, na seção seguinte |

Para derrubar, a ordem inversa: autenticação, banco e cluster. **O que existe uma vez por conta, antes de tudo**, o bucket do estado, a role que as quatro pipelines assumem e a conta New Relic, com as chaves dela, está no README do [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#uma-vez-por-conta-antes-do-primeiro-apply), e os comandos de subir, conferir e derrubar cada parte estão no README de cada repositório.

A publicação desta aplicação lê do contrato o nome do cluster, o endereço e o nome do banco, o endereço do gateway e os ARNs de quatro segredos do Secrets Manager: a senha do usuário mestre do banco, gerada pelo próprio RDS; a senha do papel `autenticacao`, só de leitura, que a migration desta aplicação cria para a função de autenticação consultar o cliente; o segredo de assinatura do JWT de funcionário, gerado na nuvem; e o do JWT de cliente, gerado pelo repositório da autenticação. Nenhum dos quatro está versionado.

## Deploy em Kubernetes

Com o cluster e o banco de pé e o `kubectl` apontando para o cluster (`aws eks update-kubeconfig --region us-east-1 --name oficina`), a aplicação é publicada pelos manifestos de [`k8s/`](k8s/), aplicados com `kubectl`. A pipeline faz essa publicação a cada merge na `homologacao` e na `main` (seção seguinte); os comandos abaixo fazem o mesmo à mão.

| Arquivo | Objeto | O que é |
|---|---|---|
| `oficina-app-deployment.yaml` | Deployment `oficina-app` | a API, com pedido e limite de CPU e memória, as sondas de inicialização, de prontidão e de vivacidade, uma pausa de 10 segundos antes de desligar cada réplica, para nenhuma chamada cair numa réplica que está saindo, e o agente do New Relic ligado, com a chave lida do Secret `observabilidade` (ADR-038) |
| `oficina-app-service.yaml` | Service `oficina-app` | `NodePort` fixo `30080`, a porta em que o balanceador interno alcança os nós (ADR-036); de fora da AWS, o acesso de quem opera é por `kubectl port-forward` |
| `oficina-app-configmap.yaml` | ConfigMap `oficina-app` | endereço do banco, servidor de e-mail, endereço da página de resposta que vai no e-mail e fuso horário. O endereço do banco é a marca `ENDERECO_DO_BANCO`, e o do gateway, `URL_DO_GATEWAY`, as duas trocadas na publicação |
| `oficina-app-hpa.yaml` | HorizontalPodAutoscaler `oficina-app` | de 1 a 4 réplicas, pela CPU, com alvo de 70%. O Deployment não declara `replicas`, porque o HPA é o dono do número: um valor fixo no manifesto seria reposto a cada `kubectl apply`, desfazendo a escala |
| `email-deployment.yaml` e `email-service.yaml` | Deployment e Service `email` | a caixa de e-mail do ambiente, com a mesma imagem do compose |
| `seed-job.yaml` | Job `seed` | a carga dos dados de demonstração, pelo mesmo `seed/carrega.sh` do compose, contra o RDS |

**Três Secrets não estão em `k8s/`, de propósito:** o `banco`, com o nome do banco, o usuário e a senha mestre e a senha do papel `autenticacao`, e o `oficina-app`, com os segredos do JWT de funcionário e do JWT de cliente, criados na publicação a partir do Secrets Manager; e o `observabilidade`, com a chave de licença do New Relic, criado pelo Terraform do cluster. Nenhum valor deles fica versionado. O coletor de CPU e memória que o HPA consulta, o `metrics-server`, também não está aqui: é um complemento do cluster, criado pelo Terraform do repositório dele.

**A imagem.** O Deployment usa `ghcr.io/paulo-juchimiuk/oficina-mecanica-api:main`, que a pipeline publica a cada merge na `main` no GitHub Container Registry, num pacote público: os nós do cluster a puxam sem credencial. Publicado à mão, o manifesto leva a imagem do último merge na `main`; pela pipeline, ele leva a do próprio commit.

**A publicação**, com os dois Secrets que ela cria, o endereço do banco e o do gateway lidos da AWS. A autenticação precisa estar de pé antes, porque a aplicação lê dela o segredo do token do cliente e o endereço do gateway:

```bash
parametro() { aws ssm get-parameter --name "$1" --query Parameter.Value --output text; }
segredo() { aws secretsmanager get-secret-value --secret-id "$1" --query SecretString --output text; }
MESTRE=$(segredo "$(parametro /oficina/banco/segredo-mestre-arn)")
kubectl -n oficina create secret generic banco \
  --from-literal=POSTGRES_DB="$(parametro /oficina/banco/nome)" \
  --from-literal=POSTGRES_USER="$(jq -r .username <<< "$MESTRE")" \
  --from-literal=POSTGRES_PASSWORD="$(jq -r .password <<< "$MESTRE")" \
  --from-literal=SENHA_AUTENTICACAO="$(segredo "$(parametro /oficina/banco/segredo-autenticacao-arn)")" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n oficina create secret generic oficina-app \
  --from-literal=JWT_SEGREDO="$(segredo "$(parametro /oficina/aplicacao/segredo-jwt-arn)")" \
  --from-literal=JWT_SEGREDO_DO_CLIENTE="$(segredo "$(parametro /oficina/autenticacao/segredo-jwt-arn)")" \
  --dry-run=client -o yaml | kubectl apply -f -
MANIFESTOS=$(mktemp -d)
cp k8s/*.yaml "$MANIFESTOS"
sed -i "s|ENDERECO_DO_BANCO|$(parametro /oficina/banco/endereco)|" \
  "$MANIFESTOS/oficina-app-configmap.yaml" "$MANIFESTOS/seed-job.yaml"
sed -i "s|URL_DO_GATEWAY|$(parametro /oficina/gateway/url)|" "$MANIFESTOS/oficina-app-configmap.yaml"
kubectl -n oficina delete job seed --ignore-not-found
kubectl -n oficina create configmap seed --from-file=seed/ \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f "$MANIFESTOS"
kubectl -n oficina rollout status deployment/oficina-app --timeout=300s
kubectl -n oficina wait --for=condition=complete job/seed --timeout=300s
```

O endereço do banco e o do gateway são trocados numa cópia dos manifestos, e não no arquivo versionado: o do banco depende da conta e da região em que ele é criado, e o do gateway muda a cada subida. O Job é apagado antes do `apply` porque o modelo de Pod de um Job não pode mudar depois de criado; como a carga é idempotente (ADR-015), rodá-la de novo não altera nada, e ela só carrega com o banco vazio. O ConfigMap `seed` é gerado de `seed/` na hora, e não versionado em `k8s/`, para que o script e os dados tenham um dono só. A carga espera o schema, que o Flyway cria no boot da aplicação, então ela termina logo depois de a aplicação ficar pronta: na medição, foram 82 segundos do `apply` ao rollout concluído, com o schema criado no RDS.

**Conferindo.** O `kubectl top` passa a responder até um minuto depois de a aplicação subir, que é o tempo de o `metrics-server` colher as primeiras amostras; antes disso ele devolve `error: Metrics API not available`, e basta repetir o comando.

```bash
kubectl -n oficina get deployment,service,configmap,secret,hpa,job
kubectl top pods -n oficina
kubectl -n oficina logs deployment/oficina-app | grep -E 'Successfully applied|is up to date'
```

A última linha mostra o Flyway aplicando as migrations no RDS, ou dizendo que o schema já está em dia.

**O acesso à API e à caixa de e-mail é por `port-forward`**, um terminal para cada, que fica preso enquanto o encaminhamento durar:

```bash
kubectl -n oficina port-forward service/oficina-app 8080:8080
kubectl -n oficina port-forward service/email 8025:8025
```

Com os dois de pé, a API, o Swagger e a autenticação respondem nos mesmos endereços do ambiente de Compose, em `localhost:8080`, e a caixa de e-mail em `http://localhost:8025`; o link do e-mail do orçamento aponta para a página servida pelo API Gateway, que pede o CPF, e não para o encaminhamento. As portas são as do Compose, então os dois ambientes não ficam de pé ao mesmo tempo na mesma máquina: `docker compose down` antes.

```bash
curl -s localhost:8080/actuator/health/readiness
```

**Escalabilidade automática.** O HPA mede a CPU das réplicas contra o pedido de cada uma, `250m`, e mantém entre 1 e 4 réplicas, com alvo de 70%. Para simular aumento de carga, um Pod dentro do cluster chama o login em laço; o login confere a senha com BCrypt, que é caro em CPU de propósito, então cada chamada pesa de verdade:

```bash
kubectl -n oficina run gerador-carga --image=busybox:1.36 \
  --restart=Never -- /bin/sh -c 'while true; do
  wget -q -O- --header="Content-Type: application/json" \
  --post-data="{\"login\":\"admin\",\"senha\":\"admin123\"}" \
  http://oficina-app:8080/api/v1/auth/login >/dev/null; done'
kubectl -n oficina get hpa oficina-app -w
```

Na medição, o HPA subiu para 2 réplicas 34 segundos depois de a carga começar, pediu 4 aos 49 segundos, e as 4 ficaram prontas em 1m30s, duas em cada nó. Para ver a volta, apague o gerador:

```bash
kubectl -n oficina delete pod gerador-carga
```

A volta a 1 réplica veio 5m50s depois de o gerador ser apagado: o HPA espera a janela de estabilização de 5 minutos antes de reduzir as réplicas, para não oscilar com uma queda momentânea.

A escala é só pela CPU, e a conta que exclui a memória está no ADR-029, reafirmada pelo ADR-032: a memória de uma réplica quase não muda entre parada e sob carga, então ela não acompanha a demanda e, somada à CPU, impediria a volta a 1 réplica.

## Observabilidade

A ferramenta é o New Relic (RFC-004 e ADR-038). O dashboard, os alertas e a coleta do cluster ficam no repositório do cluster, [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes), e o README dele mostra como abrir cada um. Aqui fica o que a aplicação produz.

- **O agente Java** vai na imagem, desligado por padrão: no compose ele não envia nada e não pede chave. O Deployment da nuvem o liga, com a chave de licença do Secret `observabilidade`.
- **Os logs saem em JSON**, no formato ECS do Spring Boot, também no compose. Cada requisição, menos as sondas de saúde, escreve uma linha com método, caminho, status, duração e o `requisicao_id`, o identificador que o API Gateway dá à requisição e envia no `X-Request-Id`; sem o gateway, como no compose, a aplicação gera um. Toda linha escrita durante a requisição, inclusive a de erro, leva o mesmo `requisicao_id`:

```bash
docker logs oficina-app 2>&1 | grep 'Requisicao atendida' | tail -1 | jq '{requisicao_id, metodo, caminho, status, duracao_ms}'
```

- **O evento `TransicaoDeStatus`** sai a cada mudança de status de uma OS, depois do commit: o status que a OS deixou (`status`), o destino (`para`), o tempo que ela ficou no status deixado (`duracao_segundos`) e a OS (`ordem_servico_id`). Dele sai o tempo médio por status do dashboard, com a leitura do ADR-038: Diagnóstico é o tempo em `EM_DIAGNOSTICO`, Execução o tempo em `EM_EXECUCAO` e Finalização o tempo entre `FINALIZADA` e `ENTREGUE`, em média por OS, como no ADR-008.
- **A falha inesperada** chega ao New Relic com a exceção original, que separa o banco do e-mail no painel de erros. Erro do cliente, de 400 a 499, não conta como falha.

## Pipeline de CI/CD

A pipeline é do GitHub Actions, no workflow [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml), o **"CI/CD"**, em runner hospedado pelo GitHub (`ubuntu-24.04`). Ele dispara em todo `push` e `pull_request` na `homologacao` e na `main`, e pelo botão **Run workflow** da aba Actions. Os repositórios de infraestrutura têm as próprias pipelines, com o mesmo desenho (ADR-032).

### Branches e pull requests

Toda mudança entra por pull request: primeiro numa branch de trabalho para a `homologacao`, depois da `homologacao` para a `main`. As duas branches são protegidas, sem commit direto, nem do administrador, com o pull request obrigatório e a conferência da pipeline como condição do merge. Cada uma publica no ambiente do GitHub de mesmo papel, `homologacao` e `producao`, e os dois apontam para o mesmo ambiente na AWS, criado e destruído a cada sessão de uso (ADR-037).

### O fluxo de deploy

| Ordem | Job | O que faz | Quando |
|---|---|---|---|
| 1 | Build e testes | build da aplicação; testes unitários e de integração, com Testcontainers; o percentual de cobertura de linhas e de instruções do projeto inteiro, no log e no resumo da execução | sempre |
| 2 | Build da imagem Docker | constrói a imagem e a publica no GitHub Container Registry com duas tags, o SHA do commit e o nome da branch | na `homologacao` e na `main`, fora de pull request |
| 3 | Deploy no cluster Kubernetes | os passos abaixo, no ambiente do GitHub da branch | na `homologacao` e na `main`, fora de pull request |

Os passos do deploy, com o nome que aparece no log:

1. **Credencial da AWS:** assume a role da pipeline por OIDC, com uma credencial que vale só durante o job.
2. **kubectl na versão do cluster:** baixa o `kubectl` 1.35.9 e confere a soma dele contra a fixada no workflow.
3. **Conferência do cluster:** lê o nome do cluster do parâmetro `/oficina/cluster/nome` e pergunta à AWS se ele existe. **Se o parâmetro ou o cluster não existem, escreve "Cluster não encontrado: publicação pulada" no resumo, os passos seguintes não rodam, e o job termina verde**, porque o ambiente só fica de pé enquanto é usado. Se existe e está ativo, gera um kubeconfig no diretório temporário do job, confere os nós e lê o endereço do banco do parâmetro dele; **sem o banco, escreve "Banco de dados não encontrado: publicação pulada" e termina verde**; o mesmo para a autenticação, lida pelo endereço do gateway, com "Autenticação não encontrada: publicação pulada". Qualquer outra situação, inclusive um erro de permissão ao ler o parâmetro, falha o job.
4. **Segredos do banco e da aplicação:** lê do SSM o nome do banco e os ARNs, e do Secrets Manager as quatro senhas, mascara as quatro no log, e cria ou atualiza os Secrets `banco` e `oficina-app` no namespace.
5. **Aplicação dos manifestos:** numa cópia dos manifestos, troca a tag `main` pela do commit, a marca `ENDERECO_DO_BANCO` pelo endereço do RDS e a `URL_DO_GATEWAY` pelo endereço do gateway, e confere as trocas antes de qualquer comando no cluster: a imagem, o endereço do banco em cada um dos dois arquivos, o do gateway no ConfigMap e nenhuma marca sobrando; depois apaga o Job da carga anterior, gera o ConfigMap `seed`, aplica a cópia e espera o rollout. Cada commit publicado vira uma revisão do Deployment com a imagem dele, que `kubectl -n oficina rollout history deployment/oficina-app` lista.
6. **Deploy do banco de dados:** mostra no log o que o Flyway fez no RDS no boot da aplicação, as migrations aplicadas ou o aviso de que o schema já está em dia, e espera a carga de demonstração. Vem depois da aplicação dos manifestos porque o schema nasce no boot da aplicação e a carga espera por ele.
7. **Conferência da aplicação:** abre um `port-forward` no próprio job e chama a sonda de prontidão.

**Quem provisiona o banco.** O Terraform do [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco) provisiona o banco; esta pipeline é dona do schema e dos dados, e o passo "Deploy do banco de dados" é o que confirma o banco, o schema e a carga (ADR-031, ADR-032).

### O ambiente inteiro pela pipeline

1. **No `oficina-mecanica-infra-kubernetes`, Actions, "Infraestrutura", Run workflow, `apply`.** O tempo de cada `apply` está no README do repositório.
2. **No `oficina-mecanica-infra-banco`, o mesmo botão, `apply`,** quando o primeiro terminar.
3. **No `oficina-mecanica-autenticacao`, o mesmo botão, `apply`,** quando o banco terminar. O resumo da execução mostra o endereço do gateway.
4. **Aqui, Actions, "CI/CD", Run workflow.** Publica a aplicação no cluster, com o schema no RDS e a carga.
5. **Ao fim do uso, o botão `destroy`, na ordem inversa:** primeiro a autenticação, depois o banco, depois o cluster. A conferência de que nada ficou cobrando está no README do [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#como-destruir).

**Nunca dispare o "CI/CD" com um "Infraestrutura" rodando.** Cada workflow tem a sua fila, e as filas de repositórios diferentes não se enxergam: uma publicação no meio de um `apply` ou de um `destroy` encontra o ambiente pela metade.

### Identidade da pipeline na AWS

A pipeline não guarda chave de acesso. A cada execução, o GitHub emite um token assinado, e a AWS o troca por uma credencial temporária da role `oficina-github-actions`, a mesma dos quatro repositórios. A política de confiança da role só a entrega a um job que declara o ambiente `homologacao` ou `producao` de um dos quatro repositórios, e cada ambiente só aceita a própria branch. Um pull request não alcança a role: o job de build não declara ambiente nem pede o token, o deploy não roda em pull request, e o GitHub não entrega token a pull request vindo de fork. A role tem permissão de administrador, porque os repositórios de infraestrutura criam rede, IAM, cluster e banco; o controle está em quem pode assumi-la (ADR-032). Como criar o provedor de identidade e a role está no README do [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes#uma-vez-por-conta-antes-do-primeiro-apply).

O workflow lê um segredo do repositório, em **Settings, Secrets and variables, Actions**: `AWS_ROLE_ARN`, o ARN da role.

### A imagem no registro

A imagem fica em `ghcr.io/paulo-juchimiuk/oficina-mecanica-api`, publicada com o token que o próprio job recebe, sem conta nem segredo a mais. O pacote é público: os nós do cluster a puxam sem credencial, e quem aplica os manifestos à mão recebe a do último merge na `main`.

**Deploy ativo:** o ambiente é efêmero, criado e destruído a cada sessão de uso, então não há endereço permanente a apontar. A evidência de cada publicação é a execução dela na aba **Actions** deste repositório. Um merge com o ambiente derrubado termina verde com a publicação pulada, então a execução mais recente pode não ser uma publicação. A última que publicou, com o ambiente de pé, é a [CI/CD #38](https://github.com/paulo-juchimiuk/oficina-mecanica-api/actions/runs/50307618348), de 18/12/2026, com a tag do commit no log.

## Testes

```bash
mvn verify
```

Roda os testes unitários (Surefire, `*Test`) e os de integração (Failsafe, `*IT`, com Testcontainers, portanto o Docker precisa estar ativo).

### Cobertura

O relatório do JaCoCo fica em `target/site/jacoco/index.html` após o `mvn verify`. Na pipeline, o passo **Cobertura dos testes** mostra o percentual de linhas e de instruções do projeto inteiro, que é outro número que o do gate abaixo.

O build tem **gate de cobertura de 80% nos domínios críticos**, medido sobre os pacotes `domain` de cada contexto delimitado mais o `shared.domain`, que guarda a hierarquia de erros do domínio, e não sobre o projeto inteiro. Abaixo disso, o `mvn verify` falha.

A cobertura é medida sobre **tudo o que o `mvn verify` executa**, unitários e integração juntos: o agente do JaCoCo é preparado uma vez e as duas suítes escrevem no mesmo `target/jacoco.exec`. Rodar só uma das duas dá um número diferente, então o número que vale é o do `mvn verify` completo.

**Quais fluxos são testados, onde o gate morde e como se mede** está em [`docs/estrategia-testes.md`](docs/estrategia-testes.md).

## Análise de vulnerabilidades

Três superfícies, três ferramentas. As duas que rodam pelo Maven ficam no perfil `seguranca`, fora do build padrão; a varredura dinâmica roda por fora, contra o ambiente de pé (ADR-004).

**Análise estática do código**, com SpotBugs mais o plugin find-sec-bugs, que traz as regras de segurança de Java e Spring:

```bash
mvn -Pseguranca -DskipTests -Ddependency-check.skip=true \
  compile com.github.spotbugs:spotbugs-maven-plugin:spotbugs
```

O resultado sai em `target/spotbugsXml.xml`. Para ler no navegador:

```bash
mvn -Pseguranca com.github.spotbugs:spotbugs-maven-plugin:gui
```

**Varredura das dependências declaradas**, casando cada uma com as CVEs conhecidas:

```bash
mvn -Pseguranca verify
```

O relatório sai em `target/dependency-check-report.html`. **A primeira execução leva algo entre 30 e 60 minutos**, porque baixa a base de vulnerabilidades do NVD inteira (mais de 370 mil registros) para um cache local; as execuções seguintes são incrementais e rápidas. O download é limitado a 5 requisições por 30 segundos sem chave de API do NVD. **Salve o HTML fora de `target/` antes de qualquer `mvn clean`**, porque o diretório é descartável e não vai para o repositório.

A varredura da **API em execução** com OWASP ZAP roda **fora do build**, contra o ambiente de pé: é varredura dinâmica, feita sobre a API respondendo. As três ferramentas cobrem superfícies diferentes: o código escrito aqui, a cadeia de dependências e o comportamento em runtime (ADR-004).

## Por que PostgreSQL

O domínio é relacional e transacional por natureza: Ordem de Serviço, Orçamento, Item, Peça e Reserva se ligam por chave estrangeira, e as invariantes que mais importam são de consistência entre linhas, como o Saldo em estoque nunca negativo e a reserva nunca maior que o saldo. O PostgreSQL entrega isso com `CHECK` e chave estrangeira no próprio banco, e entrega o **bloqueio pessimista de linha** (`SELECT ... FOR UPDATE`) que a serialização dos agregados usa, sem depender de coordenação na aplicação.

Somam-se a isso o `TIMESTAMP` de cada Transição de status, que é o dado de onde sai a métrica de tempo médio de execução, e o fato de o driver JDBC e o Testcontainers serem maduros no ecossistema Spring, o que mantém os testes de integração rodando contra o banco real e não contra um substituto em memória que se comporta de outro jeito.

Um banco de documentos foi descartado pelo mesmo motivo: ele resolveria bem a leitura de uma OS inteira, e pioraria exatamente o que aqui é o núcleo, que é consistência entre agregados sob concorrência.

Na nuvem, o PostgreSQL é o Amazon RDS for PostgreSQL 18, gerenciado, num repositório de Terraform próprio, o [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco): a mesma major do ambiente local, sem endereço público e em sub-redes privadas (ADR-031). O schema e os dados continuam sendo desta aplicação, pelo Flyway e pela carga de demonstração.

O raciocínio completo, com a alternativa recusada e a política de versão, está no **ADR-002**, no **ADR-016** e no **ADR-031**.

O documento do banco, com o que o modelo relacional mudou nesta fase, como o schema garante consistência e performance nos acessos novos, e o diagrama entidade-relacionamento com a explicação de cada relacionamento, está no [`docs/banco.md`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco/blob/main/docs/banco.md) do repositório do banco.

## Estrutura do projeto

**Clean Architecture** (ADR-025), com os **contextos delimitados** do Context Map como pacotes de primeiro nível e os **quatro anéis** dentro de cada contexto. Os quatro pacotes são os quatro anéis, e o que define qual é qual é a direção das dependências: nada de um anel interno menciona o nome de algo declarado num anel externo. O contexto vem do DDD, e o anel vem da arquitetura.

```
br.com.oficinamecanica
├── ordemservico      Core.     Agregado: Ordem de Serviço      (implementado)
├── cadastro          Suporte.  Agregados: Cliente, Veículo     (implementado)
├── catalogo          Suporte.  Agregado: Serviço               (implementado)
├── estoque           Suporte.  Agregado: Peça                  (implementado)
├── autenticacao      Genérico. Agregado: Usuário               (implementado)
└── shared            não é contexto, apenas o que não tem dono
```

Dentro de cada contexto:

| Pacote | Anel da Clean Architecture | Responsabilidade |
|---|---|---|
| `api` | Adaptadores de interface: Controllers e Presenters | controllers REST, DTOs de entrada e as respostas que traduzem o agregado para a borda |
| `application` | Casos de uso | orquestra os casos de uso e resolve as pré-condições que atravessam agregados, como o vínculo entre Veículo e Cliente na criação da OS; a regra de dentro de um agregado mora no `domain`. **Não tem uma linha de import do framework** |
| `domain` | Entidades | agregados, value objects, entidades internas, portas de leitura e de saída |
| `infrastructure` | Adaptadores de interface: Gateways, mais a fronteira com Frameworks e drivers | persistência, adaptadores das portas, e as `@Configuration` que registram os casos de uso como bean e declaram a transação |

**A regra de dependência aponta para o centro, e isso tem prova no build.** Um teste de arquitetura afirma que `domain` e `application` não dependem de framework, de borda nem de infraestrutura, e que a borda não depende da infraestrutura; ele foi conferido por controle negativo, com um import proibido inserido de propósito para ver o teste ficar vermelho. Os casos de uso são registrados como bean por métodos explícitos numa `@Configuration` por contexto, na infraestrutura, e a transação é declarada por classe em `shared/infrastructure`: um teste de integração lista os casos de uso que existem no código e exige um bean transacional para cada um, com o atributo esperado. Por isso o `domain` e o `application` são testáveis sem subir o Spring.

**Dentro das camadas não há subpacotes, e isso é decisão (ADR-021).** A unidade de encapsulamento é a camada dentro do contexto: as classes de persistência de `infrastructure` são package-private, então é o compilador que impede qualquer outra camada de importar uma entidade JPA. Como em Java o acesso de pacote não atravessa subpacote, subdividir a camada tornaria essas classes públicas e trocaria uma garantia verificada pelo compilador por uma regra que nada verifica.

### Convenção de idioma do código

Este projeto adota uma regra **semântica**, e não geográfica: o idioma de um identificador é decidido pelo que ele **significa**, nunca pela camada ou pela pasta em que ele vive.

> **Nomeia algo que existe ou acontece no negócio da oficina? Português.**
> **Nomeia como o software implementa, transporta, persiste ou organiza algo? Inglês.**

O fundamento é a **Linguagem Ubíqua**. Todo o modelo deste trabalho, o glossário, o Event Storming, o Domain Storytelling, o Context Map e o modelo de domínio, foi construído em português, porque é a língua em que o negócio da oficina é falado e em que os conceitos foram descobertos. Manter esses mesmos termos no código preserva a continuidade que a Linguagem Ubíqua existe para garantir: **um conceito, um nome, do glossário ao banco de dados**, sem nenhuma camada de tradução entre a documentação e a implementação.

Pelo mesmo princípio, o vocabulário de engenharia permanece em inglês. `Repository`, `Controller`, `Configuration`, `domain`, `application` e `infrastructure` não são termos da oficina: são termos da construção de software, com significado consolidado e internacional. Traduzi-los não aproximaria o código do negócio, apenas afastaria o código da profissão.

A regra aplicada artefato por artefato:

| Artefato | Idioma | Exemplos |
|---|---|---|
| Pacotes de camada | inglês | `domain`, `application`, `infrastructure`, `api` |
| Pacotes de contexto delimitado | português | `ordemservico`, `estoque`, `catalogo` |
| Agregados, entidades e value objects | português | `OrdemServico`, `Orcamento`, `ReservaPeca`, `CodigoAcompanhamento` |
| Comportamentos do domínio | português | `aprovarOrcamento()`, `registrarReparoAdicional()`, `concluirDiagnostico()` |
| Casos de uso | português | `CriarOrdemServicoUseCase`, `ConsultarTempoMedioExecucaoUseCase` |
| Status da OS | português, nome do estado | `AGUARDANDO_APROVACAO`, `EM_EXECUCAO` |
| Exceções de domínio | conceito em português, sufixo técnico em inglês | `PecaComReservaAtivaException` |
| Padrões e mecanismos técnicos | inglês | `Controller`, `Repository`, `UseCase`, `Configuration` |
| Métodos herdados de framework | inglês | `save()`, `findById()` |
| DTOs e campos JSON | conceito em português, função técnica em inglês | `CriarOrdemServicoRequest`, `codigoAcompanhamento` |
| Tabelas e colunas de domínio | português, `snake_case` | `ordem_servico`, `codigo_acompanhamento` |
| Metadados de infraestrutura no banco | inglês | `created_at` |
| Nomes de teste de comportamento | português | `deveRecusarReparoAdicionalForaDeEmExecucao()` |

**Identificadores não usam acento** (`Orcamento`, e não `Orçamento`). O acento é preservado em texto, comentários, `@DisplayName` e dados. Java aceita Unicode em identificadores, mas ASCII reduz atrito de busca, teclado e ferramental.

A correspondência entre cada termo do negócio e seu identificador está no glossário de Linguagem Ubíqua, que é a fonte de verdade: **cada conceito do glossário tem um nome por camada, na convenção de cada uma, e nunca dois nomes concorrentes na mesma camada. Um conceito nunca aparece no projeto sob um segundo nome.** A regra vale para os conceitos do glossário; sufixo técnico (`Request`, `Response`, `UseCase`), vocabulário de framework e palavra de forma de projeção (`Resumo`, `Detalhe`) não são conceitos do negócio e não entram nele.

## Decisões de arquitetura

São **38**, cada uma com fundamento de negócio, fundamento técnico e o porquê, em [`docs/decisoes.md`](docs/decisoes.md). Onde a alternativa recusada é o próprio argumento, ela aparece em uma linha. As decisões da Fase 3 nasceram de propostas registradas em [`docs/rfcs/`](docs/rfcs/): o [RFC-001](docs/rfcs/RFC-001-borda-na-aws.md), da borda na AWS, o [RFC-002](docs/rfcs/RFC-002-banco-de-dados-gerenciado.md), do banco gerenciado, o [RFC-003](docs/rfcs/RFC-003-autenticacao-do-cliente-por-cpf.md), da autenticação do cliente por CPF, e o [RFC-004](docs/rfcs/RFC-004-observabilidade-com-new-relic.md), da observabilidade com o New Relic, cada um com os ADRs que originou.

**Os códigos `ADR-0xx` citados neste README, no contrato da API e nos testes referem-se a esse documento.**
