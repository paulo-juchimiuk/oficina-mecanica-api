# Decisões de arquitetura (ADRs)

São 38 decisões. Cada uma traz o **fundamento de negócio**, o **fundamento técnico** e **o porquê**. Onde a alternativa recusada é o próprio argumento, ela aparece em uma linha. Onde algo ficou fora do MVP, isso está declarado, e não omitido.

---

## ADR-001: Java com Spring Boot

**Decisão:** Java 25 com Spring Boot 4.1, build com Maven.

**Fundamento de negócio:** a oficina precisa do sistema no ar e funcionando. Entregar na linguagem que eu domino é o que reduz o risco de não entregar.

**Fundamento técnico:** o Spring Boot cobre com biblioteca madura tudo o que o sistema pede, sem cola: REST, JWT, Bean Validation para Documento e Placa, JPA com Flyway, springdoc para o Swagger, e JUnit com Testcontainers.

**Porquê:** domínio na linguagem, e o ecossistema resolve os requisitos sem eu precisar escrever infraestrutura.

---

## ADR-002: PostgreSQL

**Decisão:** PostgreSQL 18.

**Fundamento de negócio:** o dinheiro do orçamento e o saldo do estoque não podem divergir. Erro aqui é prejuízo direto e perda de confiança do cliente da oficina.

**Fundamento técnico:** o domínio é relacional e transacional: a OS referencia Cliente, Veículo, Serviços e Peças por identidade, e as invariantes que mais importam são entre linhas, como o saldo nunca negativo e a reserva nunca maior que o saldo. O PostgreSQL entrega isso com `CHECK` e chave estrangeira, entrega a trava pessimista de linha que a serialização dos agregados usa, e guarda o instante de cada Transição de status, que é o dado de onde sai o Tempo médio de execução.

**Porquê:** atende todos os requisitos sem adaptação, e tem o melhor ferramental de migração e teste do ecossistema Java, o que mantém o teste de integração rodando contra o banco real.

**Alternativa recusada:** banco de documentos. Resolveria bem a leitura de uma OS inteira e pioraria justamente o núcleo, que é consistência entre agregados sob concorrência.

---

## ADR-003: Monolito em camadas

**Decisão:** monolito em camadas, com os contextos delimitados como pacotes internos e a regra de dependência apontando para o domínio.

**Fundamento de negócio:** é um MVP para o cliente testar agora. Cada dia gasto em arquitetura não pedida é um dia a menos de funcionalidade entregue.

**Fundamento técnico:** camadas com domínio isolado mantêm agregados e objetos de valor puros, testáveis sem subir o Spring.

**Porquê:** é uma das duas opções que o enunciado admite, e é a base natural para a evolução das fases seguintes, que reorganiza dependências em vez de reescrever.

**Limite declarado:** a configuração de segurança é a única classe de `infrastructure` que importa de `api`. Ela monta o corpo do 401 no envelope do contrato e conhece o prefixo das rotas, que são fatos da borda HTTP, e um filtro de segurança é borda por natureza. A regra que a arquitetura protege continua íntegra e verificável: em nenhum dos cinco contextos o pacote `domain` importa `api`, `infrastructure` ou framework.

**Alternativa recusada:** Clean Architecture já nesta fase. Aumenta o custo agora sem atender nada que o enunciado peça.

**Substituído pelo ADR-025 na Fase 2**, que adota a Clean Architecture quando a fase passa a exigi-la. Este registro fica como histórico da decisão da Fase 1.

---

## ADR-004: Análise de vulnerabilidades em três superfícies

**Decisão:** SpotBugs com o plugin find-sec-bugs sobre o código compilado, OWASP Dependency-Check sobre as dependências declaradas, e OWASP ZAP contra a API em execução, com leitura pelo OWASP Top 10. As três compõem o relatório. As duas primeiras rodam pelo perfil `seguranca` do Maven, fora do build padrão; a terceira roda por fora, contra a aplicação no ar.

**Fundamento de negócio:** o sistema guarda dado de cliente e movimenta o valor do estoque, e as três superfícies por onde isso vaza são diferentes: o código escrito aqui, a cadeia de dependências herdada e a aplicação respondendo na rede. Cobrir só uma delas produz relatório que tranquiliza sem proteger.

**Fundamento técnico:** as três ferramentas medem coisas diferentes e complementares. O SpotBugs com find-sec-bugs faz **análise estática**, lendo o bytecode do próprio projeto, com regras de segurança específicas de Java e Spring; o Dependency-Check é de composição e casa as dependências com CVEs conhecidas; o ZAP é dinâmico e exercita JWT, validação de entrada e cabeçalhos na API real. As duas primeiras são plugin do Maven e rodam com um comando.

**Porquê:** juntas cobrem o que o enunciado pede sem acrescentar esteira de qualidade, que os professores classificaram como além do escopo do MVP.

**Declarado:** o resultado do SpotBugs entra no relatório **com triagem escrita**, e não como contagem bruta. A ferramenta marca padrões, não defeitos: validação no construtor, coleção exposta em DTO e rota de Spring aparecem como achado por construção e são justamente as escolhas de projeto declaradas nos outros ADRs. O que a leitura de código encontra e a ferramenta não vê entra no relatório à mão, e é assim que o segredo de assinatura versionado para o ambiente local está registrado.

---

## ADR-005: JUnit Jupiter, Mockito, Testcontainers e JaCoCo com gate

**Decisão:** JUnit Jupiter com Mockito no unitário; Spring Boot Test com Testcontainers e PostgreSQL real na integração; JaCoCo com gate que falha o build abaixo de 80%, restrito aos pacotes `domain` de cada contexto mais o `shared.domain`.

**Fundamento de negócio:** regressão de cobertura no domínio devolve saldo e status errados à operação da oficina, e um gate no build transforma "temos 80%" em fato que qualquer um verifica com um comando.

**Fundamento técnico:** o Testcontainers sobe o mesmo PostgreSQL do ambiente, então o teste exercita o dialeto e as funções de data de verdade. O gate mira `domain` porque o requisito é 80% nos domínios críticos; medir o projeto inteiro diluiria o número com controladores e configuração.

**Porquê:** é o único arranjo em que o requisito numérico não depende de disciplina humana.

**Alternativa recusada:** banco em memória na integração. Mente no dialeto, e teste verde ali com vermelho no banco real é o pior resultado possível.

---

## ADR-006: Fronteiras dos agregados de Cadastro e o Orçamento versionado

**Decisão:** três fronteiras. **Veículo é agregado próprio**, com identidade por ID e Placa como atributo único e alterável. **Orçamento é entidade com versões dentro da OS**, cada versão imutável depois de enviada, carregando a própria aprovação ou reprovação. **Cliente é um único agregado**, com o Documento como objeto de valor que valida CPF ou CNPJ na construção.

**Fundamento de negócio:** o balcão identifica o cliente pelo Documento e o carro pela Placa, e trata os dois como cadastros independentes. O orçamento aprovado é compromisso com o consumidor, então o que foi aprovado não pode ser sobrescrito.

**Fundamento técnico:** a Placa muda no mundo real, por transferência ou pela conversão ao padrão Mercosul, e identidade de agregado não pode mudar. Agregados pequenos com referência por identidade reduzem contenção e mantêm invariantes locais. Cada Item registra a versão do orçamento que o introduziu, e é isso que separa o escopo aprovado do reparo adicional recusado: uma versão **anterior** já reprovada não entra no escopo, e a versão corrente nunca se autoexclui, senão ela exibiria orçamento vazio justamente para o Cliente que precisa lê-lo.

**Consequência que a implementação torna visível:** como o vínculo entre item e versão é obrigatório, a **versão 1 existe como rascunho** desde a inclusão do primeiro item, com a data de envio ainda nula. **Na Fase 2 esse primeiro item pode chegar na própria abertura da OS** (ADR-026), então a versão 1 pode existir com a OS ainda em `RECEBIDA`; o que não muda é o envio ao cliente, que segue amarrado à conclusão do diagnóstico. Isso é compatível com a decisão, que declara a versão imutável **depois de enviada**, e não depois de criada.

**Porquê:** a fronteira cai onde a linguagem do negócio muda. O Veículo significa algo fora do contexto do Cliente, então não pertence a ele; e o Orçamento reprova no critério de objeto de valor, porque exatamente o que ele não pode ser é substituído.

**Alternativa recusada:** dois agregados de Cliente, um para pessoa física e outro para jurídica. Dobraria CRUD, repositório e endpoints sem uma única regra de negócio que difira no MVP.

---

## ADR-007: Interação do cliente por Código de acompanhamento

**Decisão:** o JWT protege apenas a superfície administrativa. O Cliente consulta e responde o orçamento por um **Código de acompanhamento**, token opaco de 128 bits de aleatoriedade criptográfica, comparado por igualdade exata, com 404 uniforme para código inexistente. O orçamento chega por e-mail, e o ambiente local sobe uma caixa de e-mail própria, sem provedor externo nem credencial.

**Fundamento de negócio:** o cliente precisa ser avisado e aprovar sem criar conta. Menos atrito significa aprovação mais rápida e carro menos tempo parado no pátio, que é a dor que o sistema existe para curar.

**Fundamento técnico:** separar a superfície pública da administrativa reduz a área de ataque de cada uma. O padrão é o de capability URL: token não adivinhável, validado no servidor a cada chamada, com escopo de uma única OS. O poder de aprovar expira pela máquina de estados, porque só existe com a OS em Aguardando aprovação.

**Porquê:** cumpre o enunciado com o mínimo de peças móveis, e a disciplina de Desenvolvimento Seguro ensina exatamente esse padrão de token validado a cada uso.

**Declarado:** o poder de **leitura** não expira no MVP, e o portador do código é tratado como o Cliente. É a premissa de qualquer link de rastreio. A caixa de e-mail é demonstração do ambiente, não feature.

**Substituído pelo ADR-033 na Fase 3**, em que o cliente se identifica pelo CPF e o código de acompanhamento deixa de ser credencial. Este registro fica como histórico da decisão.

---

## ADR-008: Máquina de estados da OS e a métrica de tempo

**Decisão:** o status **Cancelada** entra como sétimo, desfecho terminal. A reprovação é transição automática, decidida por um guard de uma pergunta: **existe versão aprovada nesta OS?** Se não existe, a OS vai a Cancelada; se existe, volta a Em execução e o Mecânico conclui o escopo já aprovado. O **Tempo médio de execução** é a média por OS do tempo em Em execução, **somando os segmentos** quando o reparo adicional faz a OS reentrar nesse estado.

**Fundamento de negócio:** o gestor promete prazo com base no tempo que a oficina controla, não no tempo que o cliente leva para responder. E a OS reprovada precisa sair da fila, senão a fila de aprovação nunca esvazia.

**Fundamento técnico:** a Transição de status grava data e hora de todas as transições, então qualquer recorte futuro é uma agregação, sem mudança de modelo. O guard é formulado por "existe versão aprovada" e não por "é a primeira versão" porque é a lei que protege o que foi **aprovado**, não a ordem de emissão.

**Porquê:** o enunciado aponta o recorte ao dizer tempo médio de **execução**, e a permissão para um sétimo status é condicionada a justificá-lo pelo fluxo, que é o caso.

**Semântica declarada do filtro por Serviço:** ele devolve a **média das OSs que INCLUEM aquele serviço**, e não o tempo do serviço isolado. Medir o serviço isolado exigiria o Mecânico apontar início e fim por item, comandos que o enunciado não pede.

**Na fila de atendimento, Cancelada é tratada como as outras encerradas** (ADR-026): fica fora da listagem sem filtro e continua respondendo pela consulta por identificador e pelo filtro de status. A OS reprovada sai da fila, que é o efeito que esta decisão queria.

**Renegociação fica fora do MVP.** Reprovação é desfecho: se o cliente quiser renegociar, isso acontece antes de formalizar a reprovação, e o retorno dele depois gera OS nova. A estrutura de versões já suporta a renegociação no dia em que ela for requisito.

**Alternativa recusada:** medir de Recebida a Entregue. Misturaria a espera do cliente com a produtividade da oficina, e a média ficaria refém do cliente lento.

**Declarado:** a validade de dez dias do Orçamento é **informativa**, e a resposta do Cliente continua aceita depois de vencida. O CDC fixa prazo para o orçamento vincular o fornecedor, não para extinguir a manifestação do consumidor, e recusar a aprovação tardia deixaria a OS num estado sem saída pela API.

**Fora do MVP e declarado:** o **disparo** do Lembrete de aprovação. Ele está modelado como política no Event Storming, com o critério de três dias sem resposta dentro da validade, e não existe como código nem agendador. O que está entregue é a validade de dez dias, exibida na consulta.

---

## ADR-009: Autenticação como subdomínio Genérico

**Decisão:** a Autenticação é contexto delimitado classificado como subdomínio **Genérico**, com investimento mínimo: um agregado Usuário, credenciais para o JWT administrativo e a validação do token como filtro de borda. Um único perfil, e a senha usa BCrypt direto.

**Fundamento de negócio:** autenticação não diferencia a oficina. Não é onde mora a vantagem competitiva, é infraestrutura de acesso.

**Fundamento técnico:** o Spring Security resolve o JWT na borda e o domínio permanece limpo. Os papéis do negócio (Atendente, Mecânico, Estoquista) existem como atores no modelo, e **não** como perfis de acesso, porque o enunciado pede autenticação e não autorização por papel.

**Porquê:** a disciplina dá "funções de autenticação" como exemplo de subdomínio Genérico e prescreve comprar solução de mercado para genéricos. Spring Security e JWT são essa solução.

**Alternativa recusada:** contexto pleno com padrão formal de integração. Sem tradução de modelo entre contextos do mesmo processo e do mesmo dono, seria cerimônia sem conteúdo, e cada hora ali é hora tirada do núcleo.

**Substituído pelo ADR-034 na Fase 3**, que acrescenta o JWT de cliente, de outro emissor, e o perfil como autoridade. A Autenticação continua Genérica. Este registro fica como histórico da decisão.

---

## ADR-010: Chassi fora do MVP

**Decisão:** o Veículo não tem chassi.

**Fundamento de negócio:** nenhum fluxo do enunciado usa chassi. O atendimento identifica o carro pela Placa, no balcão.

**Fundamento técnico:** incluí-lo exigiria um objeto de valor com validação de VIN, 17 caracteres sem I, O e Q e dígito verificador, sem nenhum consumidor no domínio. Código sem consumidor só pode envelhecer.

**Porquê:** teto de escopo. O que o enunciado não pede, não entra.

---

## ADR-011: Nome do projeto e identidade da entrega

**Decisão:** o projeto e o repositório se chamam `oficina-mecanica-api`.

**Fundamento de negócio:** o repositório é público e serve também como portfólio. Um nome que anuncia "trabalho de faculdade" desperdiça um projeto bom no primeiro filtro de quem lê.

**Fundamento técnico:** o nome amarra repositório, imagem Docker, artefato Maven e o link da entrega. Nomear o **sistema**, e não a fase, faz o repositório sobreviver às fases seguintes, que evoluem esta mesma aplicação sem renomear com histórico publicado.

**Porquê:** equilibra os dois públicos, quem lê o domínio entende de imediato e quem lê o repositório como portfólio não descarta.

---

## ADR-012: Idioma do código decidido pelo significado

**Decisão:** **nomeia algo que existe ou acontece no negócio da oficina? Português. Nomeia como o software implementa, transporta, persiste ou organiza algo? Inglês.** Na prática: `AprovarOrcamento` fica em português mesmo morando em `application`, e `Repository` fica em inglês mesmo servindo ao domínio. Pacotes de contexto em português, pacotes de camada em inglês. Identificadores sem acento; o acento vive em texto e em dados.

**Fundamento de negócio:** o modelo foi descoberto em português, que é a língua em que o negócio da oficina é falado. Manter o mesmo termo do glossário até o código elimina a camada de tradução entre o que foi modelado e o que foi implementado, que é exatamente o que a Linguagem Ubíqua existe para eliminar.

**Fundamento técnico:** a fronteira semântica é objetiva, ao contrário de uma fronteira por camada ou por pasta. `Controller`, `Repository` e `domain` têm significado consolidado na engenharia e não pertencem ao vocabulário da oficina; traduzi-los custaria legibilidade sem ganhar precisão.

**Porquê:** o critério é para quem este código fala. Traduzir o domínio criaria uma segunda representação a manter, e parte das traduções não é mecânica: "Orçamento" é `Estimate` ou `Quote` conforme o quanto vincula a oficina, o que faria da tradução uma decisão de modelagem disfarçada.

**Alternativa recusada:** inglês em tudo, com o glossário traduzindo. O ganho de legibilidade internacional é menor do que parece, porque um repositório com código em inglês e Event Storming, Context Map e Storytelling em português continua inacessível a um leitor estrangeiro.

---

## ADR-013: Fluxo de estoque do MVP

**Decisão:** três regras. Com **estoque insuficiente**, a reserva separa o que existe e abre pendência do que faltou, na mesma operação, e a OS **segue Em execução**, sem status "Aguardando peças". A **baixa acontece na retirada** pelo Mecânico, não na finalização da OS. A **retirada e a devolução identificam a reserva** e não a peça, e movem a reserva inteira; a devolução é manual e aceita até a OS Entregue.

**Fundamento de negócio:** o saldo de estoque é dinheiro, e é dele que sai a decisão de compra. A oficina perde venda quando promete peça que não tem. O que já está na prateleira fica separado para aquela OS, e a pendência pede exatamente o que falta. E sobra de material aparece na conferência física, que muitas vezes acontece depois de o carro sair.

**Fundamento técnico:** a invariante do agregado Peça é o saldo nunca negativo, e ela só se sustenta se cada movimento for comando explícito na raiz, dentro de transação. A Reserva tem ciclo de vida próprio (ativa, consumida, devolvida), e é a situação dela que decide o efeito da devolução: por isso a operação identifica a reserva, e não a peça, já que a mesma peça pode ter duas reservas na mesma OS em situações diferentes.

**Porquê:** resolve o que o enunciado pede com o menor artefato que resolve, e registra por escrito o que ficou de fora.

**Alternativa recusada:** baixa na finalização da OS. Deixaria o saldo mentindo durante toda a execução, que é exatamente a dor que o sistema existe para curar.

**Fora do MVP e declarado:** o **Alerta de reposição**, que está modelado como política automática nos diagramas e não existe no código; o que está entregue é a consulta de peças abaixo do estoque mínimo, que é sob demanda e não é o alerta. E a **resolução da pendência**, que nasce pelos dois caminhos e alimenta a decisão de compra, sem nada que a feche automaticamente.

---

## ADR-014: Remoção lógica nos cadastros

**Decisão:** os quatro cadastros têm coluna `ativo`, e o DELETE marca como inativo. O registro inativo some das listagens e o detalhe responde 404, sem expor a coluna. O DELETE é **recusado com 409** enquanto houver Ordem de Serviço em andamento referenciando o registro, mais Reserva ativa no caso da Peça. **Não há reativação no MVP.**

**Fundamento de negócio:** a oficina precisa tirar do balcão um cliente que não atende mais e uma peça que saiu de linha, sem perder o histórico do serviço já prestado. Ordem de Serviço encerrada é documento de uma relação de consumo, e não pode virar registro órfão porque alguém limpou um cadastro.

**Fundamento técnico:** os quatro são referenciados por chave estrangeira a partir de tabelas de histórico. A remoção lógica preserva a integridade referencial ao custo de uma coluna e de um predicado nas leituras, e o guard do 409 impede inativar registro em uso corrente.

**Porquê:** é a única alternativa que entrega o D do CRUD de forma demonstrável **e** preserva o histórico. Remoção física em cascata destruiria Ordens de Serviço encerradas; com `RESTRICT`, o cadastro ficaria indelével na prática e o requisito não seria demonstrável.

**Esta decisão vale para os quatro cadastros e não para a Ordem de Serviço.** A exclusão lógica que a Fase 2 pede na listagem de OS é por **status**, sem coluna nova, e está no ADR-026: a OS não tem coluna `ativo` e nada aqui muda por causa dela.

**Declarado:** um Documento ou uma Placa de registro inativado ficam **reservados**, porque a chave única não distingue ativo de inativo e não existe reativação. Inativar um Cliente não inativa os Veículos dele. E a **remoção, a alteração e o uso pela Ordem de Serviço disputam a mesma linha**, o que impede tanto ressuscitar um cadastro removido quanto inativar um cadastro enquanto uma OS passa a usá-lo. A serialização entre remoção e alteração é a mesma nos quatro cadastros, e **nos quatro ela tem prova por mutação**: removida a leitura travada do caso de uso de alteração, um teste de concorrência quebra. Em Cliente, Veículo e Serviço a prova vem da disputa entre remoção e alteração; na Peça, da disputa entre a alteração do cadastro e a Entrada de estoque. **O que a trava impede é a perda de escrita do ADR-019:** sem ela, a alteração grava o agregado inteiro por cima do que a operação concorrente acabou de confirmar.

---

## ADR-015: Dados de demonstração fora do fluxo de migrations

**Decisão:** o arquivo de dados de demonstração vive em `seed/`, fora do classpath da aplicação, e é aplicado pelo script `seed/carrega.sh`, que espera o schema aparecer, carrega uma vez e sai: no `docker-compose.yml`, por um serviço próprio, e no cluster Kubernetes, por um Job (ADR-027). A carga é **idempotente** e a espera é **limitada**.

**Fundamento de negócio:** quem opera a oficina precisa de um comando e um ambiente pronto para experimentar o sistema antes de confiar nele. E a estrutura do repositório passa a contar a verdade sobre o que é estrutura e o que é dado de exemplo, leitura que se faz em segundos, antes de qualquer documento ser aberto.

**Fundamento técnico:** migration descreve a evolução da **estrutura**, é versionada e imutável depois de aplicada; seed é dado de **um** ambiente e muda sempre que o cenário muda. Tratar o seed como migration põe dado fictício no histórico de schema e sujeita o arquivo a uma imutabilidade que ele não pode honrar.

**Porquê:** é a única forma de o ambiente subir populado **sem** mentir sobre a natureza do arquivo.

**Alternativa recusada:** carga pelo mecanismo nativo de inicialização da imagem do banco. Ela roda antes de a aplicação subir, e portanto antes de o Flyway criar as tabelas, então quebraria por tabela inexistente.

---

## ADR-016: Política de versão, sempre em versão suportada

**Decisão:** onde existe LTS, usar o LTS corrente, o que vale para o Java. Onde não existe, usar uma versão dentro da janela de suporte, o que vale para o Spring Boot, que não designa nenhuma versão como LTS. Onde o suporte é longo, ficar na corrente quando a troca for barata, o que vale para o PostgreSQL. **A política é reavaliada a cada fase, porque as janelas de suporte mudam sozinhas.**

**Fundamento de negócio:** o sistema guarda dado de cliente da oficina, e CVE conhecida sem correção é risco direto sobre esse dado. Entregar CVEs críticas conhecidas, sem correção disponível, num projeto novo e sem restrição de legado, não tem defesa, porque não existe custo de migração a alegar.

**Fundamento técnico:** o eixo que decide não é "novo contra antigo", é **"com correção contra sem correção"**. Framework fora de suporte acumula CVE por construção, e nenhuma delas será corrigida. O caminho conservador chega na mesma conclusão, porque quem quer estabilidade escolhe a versão suportada mais madura.

**Porquê:** o ônus da prova inverte. Usar a versão corrente é o comportamento padrão de quem inicia um projeto; usar uma versão sem manutenção é que exigiria justificativa.

**Reavaliação da Fase 2:** a política mandou reavaliar, e a reavaliação **mantém as três versões**. O Java 25 é o LTS corrente, o Spring Boot 4.1 está dentro da janela de suporte e o PostgreSQL 18 é a major corrente, que é exatamente o que a decisão pede em cada um dos três eixos. **Nenhuma versão sobe nesta fase**, e o gatilho para reabrir isto é CVE crítica com correção disponível, medida pelo perfil de análise de dependências, não impressão.

**Reavaliação da Fase 3:** a reavaliação **mantém as três versões** e estende a política ao que a fase traz. O Java 25 continua o LTS corrente, o Spring Boot 4.1 continua dentro da janela de suporte, e o PostgreSQL 18 continua a major corrente e está disponível no RDS, desde a 18.1, na classe escolhida pelo ADR-031. O banco gerenciado recebe a política pela major: o Terraform pede a 18, o RDS escolhe a versão menor padrão dela ao criar a instância, e a versão em uso sai no fim do `apply`. A função de autenticação segue a mesma política do Java, no runtime `java25` da AWS Lambda. **Nenhuma versão sobe nesta fase**, e o gatilho para reabrir continua sendo CVE crítica com correção disponível.

**Fora desta política:** ferramenta de build, que não é superfície de ataque do produto entregue.

---

## ADR-017: Dinheiro replicado por contexto, sem kernel compartilhado

**Decisão:** cada contexto que precisa de dinheiro declara o próprio `Dinheiro` no seu pacote de domínio, com a validação no construtor. O pacote `shared` fica restrito ao que **não** é domínio de negócio, e nenhum conceito do glossário mora nele.

**Fundamento de negócio:** preço de peça e valor de mão de obra são preços de coisas diferentes, formados por gente diferente. O preço da peça vem do fornecedor e muda com a nota de compra; o valor da mão de obra é tabela da oficina. Amarrar os dois ao mesmo tipo faz uma decisão comercial de um lado atravessar o outro.

**Fundamento técnico:** contexto delimitado como pacote só entrega isolamento se o pacote for autocontido. Um objeto de valor comum transforma pacotes independentes num grafo com raiz compartilhada, que é justamente o acoplamento que o Context Map existe para tornar visível.

**Porquê:** o custo da cópia é um `record` de poucas linhas, pago uma vez. O custo do kernel compartilhado é permanente e cresce com o número de contextos, porque toda mudança nele passa a exigir concordância de todos.

**Consequência que é instrumento de leitura:** divergência entre as **regras de validação** das cópias é a informação de que a regra monetária de um contexto deixou de ser a do outro. Aritmética de apoio pode divergir sem significar nada.

---

## ADR-018: Identidade de Serviço e Peça sem chave natural

**Decisão:** Serviço e Peça têm identidade por ID e **nenhuma chave natural**. Nome é atributo descritivo, livre e alterável, e cadastrar dois registros com o mesmo nome não é erro.

**Fundamento de negócio:** o balcão reconhece o cliente pelo documento e o carro pela placa porque são identidades que o mundo já atribuiu. Peça e serviço não têm isso. Duas peças chamadas "Filtro de óleo", de fabricantes diferentes e preços diferentes, é caso corriqueiro de oficina.

**Fundamento técnico:** identidade de agregado precisa ser imutável, e nome de catálogo é o atributo que mais muda, por fornecedor, por marketing e por correção de digitação.

**Porquê:** unicidade é invariante de negócio, não higiene de cadastro, e nenhuma fonte do trabalho pede que dois serviços não possam ter o mesmo nome.

**Alternativa recusada:** chave única no nome. Combinada com a remoção lógica sem reativação do ADR-014, ela reservaria o nome **para sempre**, e corrigir um cadastro errado apagando e recriando ficaria impossível.

---

## ADR-019: Concorrência no agregado Peça

**Decisão:** a linha da Peça é o **ponto único de serialização** do agregado, com trava pessimista adquirida antes de qualquer decisão, e a leitura travada é a autoritativa. **Quando uma requisição toca mais de uma Peça, a aquisição é ordenada pelo identificador da Peça.**

**Fundamento de negócio:** o saldo de estoque é dinheiro. Um movimento perdido não aparece como erro: aparece como peça que sumiu da prateleira ou apareceu do nada, e a oficina só descobre no inventário.

**Fundamento técnico:** o isolamento efetivo aqui é READ COMMITTED, e **nele transação não impede perda de escrita**: duas transações que leem o mesmo saldo e gravam valores derivados dessa leitura sobrescrevem uma à outra sem erro nenhum. E `CHECK` protege invariante, não protege valor, porque segue satisfeito por números coerentes entre si e errados em relação ao mundo. Travar a raiz cobre o agregado inteiro, porque as entidades internas só mudam através dela. A ordenação total sobre o recurso travado é o que elimina o ciclo de espera.

**Porquê:** é a única alternativa que mantém a regra dentro do domínio **e** o valor correto. Um `UPDATE` condicional atômico funcionaria, e mudaria a regra de lugar: a invariante passaria a viver na cláusula SQL, e o domínio deixaria de ser onde a regra mora.

**Consequência aceita:** operações sobre a mesma Peça passam a ser seriais. O volume é de unidades de linhas, e o custo de errar o saldo é maior que o de esperar.

---

## ADR-020: Concorrência no agregado Ordem de Serviço

**Decisão:** a linha da Ordem de Serviço é o ponto único de serialização do agregado, e as oito operações que mudam status, itens ou versões do orçamento adquirem a trava antes de decidir. **Quem perde a corrida cai na máquina de estados**, recebendo o 409 que ela já produzia em uso sequencial. As consultas **não** travam. Mas **leitura que decide trava**: os guards que o Estoque faz sobre o status da OS são pré-condição de escrita, não exibição.

**Fundamento de negócio:** o que se perde sem isso não aparece como erro. Aparece como um orçamento que o cliente aprovou por um valor e a oficina executou por outro, como um comprovante de cancelamento de um serviço que está sendo feito, e como um histórico de status que a própria máquina declara impossível.

**Fundamento técnico:** valem as mesmas duas premissas do ADR-019. Medido sem trava: quatro aprovações simultâneas do mesmo código respondiam 200 nas quatro e reservavam peça em quádruplo; quatro inclusões de item deixavam o total do orçamento menor que a soma dos próprios itens. **A ordem de aquisição é sempre Ordem de Serviço antes de Peça**, e **Cliente antes de Veículo** nos caminhos que tocam os dois, o que preserva a ordenação total que elimina o impasse. A segunda metade tem custo medido: sem ela, alterar o proprietário de um veículo enquanto nasce uma Ordem de Serviço para o mesmo par produz impasse no banco e resposta 500, porque gravar a chave estrangeira trava a linha do Cliente depois da do Veículo.

**Porquê:** é a mesma escolha do ADR-019 pelo mesmo motivo. Aplicar uma decisão existente a um segundo agregado é mais barato de defender do que inventar um segundo padrão de concorrência no mesmo projeto.

**Declarado:** a trava está coberta por teste de concorrência com prova por mutação nas operações da OS. O guard de leitura que decide é exceção: o estado final de uma corrida legítima é indistinguível do estado final da corrida sem trava, então o teste afirma o que é observável e **não** serve de prova por mutação.

---

## ADR-021: A camada como unidade de encapsulamento

**Decisão:** a camada dentro do contexto delimitado é a unidade de organização e de encapsulamento. **Nenhuma das quatro camadas tem subpacote**, e a distinção entre tipos de arquivo é feita pelo nome da classe. A camada de infraestrutura mantém suas classes package-private.

**Fundamento de negócio:** o encapsulamento por camada é o que garante a regra de que **somente a lógica do agregado altera o próprio estado**. Como a classe de persistência não é visível fora da sua camada, nenhuma outra camada consegue importar a entidade JPA, e por isso a tabela só é alcançada pelo adaptador.

**Fundamento técnico:** em Java, uma declaração sem modificador de acesso é acessível apenas dentro do pacote que a contém, e **subpacote é outro pacote**. Os tipos package-private da infraestrutura sobrevivem exatamente porque cada camada é um pacote único. Subdividir os tornaria públicos.

**Porquê:** entre uma garantia que o compilador verifica e uma arrumação que só o olho verifica, a decisão fica com o compilador.

**Consequência aceita:** o maior pacote do projeto fica com 32 arquivos, e navegar nele exige conhecer o sufixo dos nomes, não abrir pastas.

---

## ADR-022: Transições disparadas por endpoint de comando, não por escrita de status

**Decisão:** cada transição da Ordem de Serviço tem um endpoint próprio que nomeia o **evento do negócio** (`POST /{id}/diagnostico/inicio`, `/diagnostico/conclusao`, `/execucao/conclusao`, `/entrega`, `/reparos-adicionais`, mais aprovação e reprovação na superfície do cliente). **Nenhuma rota recebe o status como dado de entrada de escrita.** Onde o status aparece na entrada é só como filtro de leitura da fila, em `GET /ordens-servico?status=`.

**Fundamento de negócio:** o Atendente não escolhe um status, ele registra um fato que aconteceu na oficina. "Concluí o diagnóstico" é o que ele faz; "Aguardando aprovação" é a consequência.

**Fundamento técnico:** o enunciado exige que o status mude **automaticamente** conforme o andamento. Um `PATCH /{id}/status` transferiria a máquina de estados para o cliente da API, e a validação da transição viraria conferência de um valor que veio de fora. Com endpoint de comando, `transicionarPara` é privado ao agregado e a máquina de estados é a única autoridade: o método de transição não tem chamador fora da raiz.

**Porquê:** é a diferença entre uma API que expõe o modelo e uma API que expõe o negócio. A segunda é o que a linguagem ubíqua pede, e é ela que torna o requisito de automatismo verificável em vez de prometido.

**Alternativa recusada:** um único `PATCH /ordens-servico/{id}/status` recebendo o status de destino. É menos código e é exatamente o que o enunciado não quer, porque deixa o cliente escrever o estado.

---

## ADR-023: O envio do Orçamento é atômico com a transição que o gera

**Decisão:** o envio do Orçamento ao Cliente acontece **dentro da mesma transação** que grava a transição de status, na conclusão do diagnóstico e no registro de reparo adicional. Falha no envio derruba a transação inteira, e a Ordem de Serviço permanece no status anterior.

**Fundamento de negócio:** o Código de acompanhamento só chega ao Cliente pelo e-mail. Uma Ordem de Serviço que entrasse em Aguardando aprovação sem o e-mail ter saído ficaria esperando a resposta de alguém que nunca foi avisado, e não existe rota para reenviar. O estado "aguardando quem não sabe" é pior que o erro visível.

**Fundamento técnico:** medido com o serviço de e-mail derrubado: a operação responde 500 e o banco volta ao estado anterior, sem transição gravada e sem orçamento com data de envio. Repetida com o serviço no ar, a mesma chamada responde 200. O comportamento é conservador por construção, e não deixa estado parcial.

**Porquê:** entre falhar visivelmente e avançar em silêncio para um estado sem saída, a escolha é falhar.

**Alternativa recusada:** gravar a transição e notificar depois, fora da transação. É o padrão correto quando existe reenvio, fila ou retentativa; sem nenhum dos três, ele troca um erro que o operador vê por uma Ordem de Serviço travada que ninguém percebe. Mensageria e agendador estão fora do escopo do MVP.

---

## ADR-024: Cluster Kubernetes local, provisionado por Terraform

**Decisão:** o cluster Kubernetes desta fase é **local**, criado com `kind` e provisionado pelo Terraform, e o **banco de dados é provisionado pelo mesmo `apply`, dentro do cluster**. Os providers são `tehcyx/kind`, para o cluster, e `hashicorp/kubernetes`, para o namespace, o segredo, o volume, o banco e o serviço dele. **Não se usa `helm`.** Os objetos da aplicação são declarados em manifestos YAML em `/k8s` e aplicados com `kubectl`, fora do Terraform. Nenhum recurso é criado em provedor de nuvem.

**Fundamento de negócio:** o valor que esta fase precisa demonstrar é o ciclo completo, provisionar, publicar, escalar e observar a aplicação escalando. Esse ciclo é o mesmo com ou sem nuvem, e a nuvem acrescenta ao caminho crítico três coisas que não são o objeto da avaliação: identidade e acesso, rede virtual e faturamento. O enunciado da fase autoriza as duas formas de maneira explícita, ao pedir *"provisionamento do cluster Kubernetes (local ou cloud)"*, então a forma local satisfaz o requisito pela letra.

**Fundamento técnico:** `kind` executa um cluster Kubernetes conforme dentro de contêineres Docker, e é mantido pelo próprio SIG de testes do Kubernetes, o que o torna a implementação local mais próxima de um cluster real. O `metrics-server` roda nele, e sem métrica de CPU e memória o Horizontal Pod Autoscaler não escala, o que tornaria a demonstração de escalabilidade impossível. O Terraform gerencia o cluster pelo provider do `kind` e o banco por recursos tipados do provider `kubernetes`, de modo que o mesmo `apply` que existe contra a nuvem existe aqui. Três detalhes do ambiente decorrem disso e estão documentados em `infra/README.md`: a versão do Kubernetes é a que o provider embute, porque ele não chama o CLI do `kind` e sim a biblioteca dele, e por isso a imagem do nó é fixada por digest; o volume do banco é declarado sem esperar ligação, porque a StorageClass do cluster só liga o volume quando um Pod o monta, e o Pod que o monta nasce depois; e o banco é provado de pé pelo `rollout` do Deployment, que o `apply` acompanha até o fim.

**Porquê:** a diferença decisiva não é custo, é **quem controla o ambiente no momento da gravação**. Um cluster local sobe do zero em minutos, sempre igual, sem depender de quota, de região ou de conta. Um cluster gerenciado esquecido ligado durante os dois meses da fase custaria mais que a fase inteira, e o risco de esquecer não é hipotético em uma rotina com agenda imprevisível.

**Onde fica a fronteira entre Terraform e `kubectl`, e por que ela não é arbitrária:** o Terraform cria o que precisa existir **antes** da aplicação, ou seja, o cluster, o namespace e o banco, e é isso que o enunciado pede dele. Os objetos da aplicação ficam em `/k8s` como YAML porque é o que o enunciado pede em outro item, e porque é o que a pipeline aplica a cada publicação. Declarar os mesmos objetos nos dois lugares criaria dois donos para o mesmo fato e uma disputa a cada `apply`. **`helm` fica fora por três razões somadas:** o enunciado pede manifestos, não gráficos; a disciplina de Kubernetes Avançado usa Helm para empacotar a própria aplicação, que é problema de distribuição e não de provisionamento; e um pacote a mais entre o YAML e o cluster esconde justamente o que o vídeo precisa mostrar.

**O anti-padrão que a apostila nomeia, e a resposta:** a apostila de StatefulSets chama de *"a falácia do deployment para bancos de dados"* rodar banco em Deployment, e os três problemas que ela lista partem todos da mesma premissa, *"se você usar um Deployment com replicas: 3"*: o disco único disputado por três Pods, os nomes aleatórios que impedem o quórum, e a colisão de eleições somada ao desligamento que manda o sinal de parada aos três ao mesmo tempo, sem deixar o banco drenar para o disco. **Nenhum dos três existe com uma réplica e estratégia `Recreate`:** há um Pod por vez, montando sempre o mesmo volume, sem vizinho para reconhecer, sem líder para eleger, e recebendo sozinho o sinal de parada, com o período de carência do próprio Pod para encerrar. O StatefulSet resolve identidade estável e volume por réplica, e este ambiente não tem réplicas para distinguir. Se o banco desta aplicação algum dia precisar de réplica, a decisão muda com ela.

**Alternativa recusada:** o banco como contêiner Docker ao lado do cluster, pelo provider `kreuzwerker/docker`. Tiraria o volume do caminho, mas a pipeline publicaria a aplicação num cluster que não contém o banco dela, o vídeo teria dois mundos para explicar, e a persistência dentro do cluster é exatamente o que a disciplina de Kubernetes ensina.

**Consequência aceita:** o runner hospedado do provedor de CI não alcança um cluster que roda na máquina do desenvolvedor, então a etapa de publicação do pipeline precisa de um runner com acesso ao cluster. O estado do Terraform é local, então a pipeline não executa `apply`: ela encontra o ambiente já provisionado. E o desenho da arquitetura entregue descreve um ambiente local, não um ambiente de produção em nuvem, o que precisa estar dito no README para que documento e ambiente não se contradigam.

**Substituído pelo ADR-028 na Fase 2**, que leva o cluster para a AWS. Este registro fica como histórico da decisão.

---

## ADR-025: Clean Architecture, com o framework fora dos casos de uso

**Decisão:** a aplicação adota **Clean Architecture** nos quatro anéis que os quatro pacotes de cada contexto já formam, e o framework sai do anel dos casos de uso: o pacote `application` não importa nada do Spring. O registro dos casos de uso como bean e a declaração de transação passam para a infraestrutura, e a regra de dependência passa a ser provada pelo build. **Este ADR substitui o ADR-003**, que declarava monolito em camadas e recusava a Clean Architecture para o MVP da Fase 1.

**Fundamento de negócio:** esta mesma aplicação vai ser evoluída nas fases seguintes do curso, e a tabela comparativa da disciplina de Arquitetura de Software indica a Clean Architecture justamente para *"projetos com expectativa de longo prazo, mudanças tecnológicas e alta exigência de qualidade"*, listando *"independência de frameworks"* entre os benefícios. O custo que a mesma tabela cobra, *"verbosidade"* e *"maior esforço inicial de estruturação"*, é pago uma vez e aproveitado por três fases.

**Fundamento técnico:** o artigo de Robert C. Martin publicado em 13 de agosto de 2012, que a disciplina indica como fonte, nomeia quatro círculos, Entities, Use Cases, Interface Adapters e Frameworks and Drivers, e enuncia a regra de dependência assim: *"Source code dependencies can only point inwards. Nothing in an inner circle can know anything at all about something in an outer circle."*, e adiante, de forma literal: *"The name of something declared in an outer circle must not be mentioned by the code in an inner circle."* A apostila diz o mesmo em uma linha, *"as dependências de código devem sempre apontar para o centro"*, e atribui a inversão de dependência ao fato de que *"frameworks e ferramentas dependem do domínio, e não o contrário"*.

Os quatro pacotes de cada contexto já eram esses quatro círculos, e a direção das dependências já era obedecida: nenhuma das classes de `domain` importa framework, borda ou infraestrutura. O que faltava estava em um lugar só: as anotações `@Service` e `@Transactional` nos casos de uso. Anotação é o nome de algo declarado no círculo externo escrito dentro do círculo interno, que é exatamente o que a segunda frase do artigo proíbe.

**O grau, declarado:** os 41 casos de uso não têm anotação nenhuma e não importam Spring. Cada contexto ganha na infraestrutura uma `@Configuration` com um método `@Bean` por caso de uso, que é o círculo onde o artigo põe a cola com o framework. A transação é declarada em `shared/infrastructure`, por classe e não por nome de método, com a máquina padrão do Spring: uma fonte de atributos de transação própria mais o advisor. Todo caso de uso é transacional, os 14 de consulta em `readOnly`, listados nominalmente, e `AutenticarUsuarioUseCase` fora de transação, que é o que as anotações anteriores diziam. A dependência do `PasswordEncoder` do Spring Security sai do caso de uso por uma porta, `VerificadorDeSenha`, implementada na infraestrutura com BCrypt, mantendo o ADR-009.

**O que prova, e é execução e não promessa:** um teste de arquitetura afirma que `domain` e `application` não dependem de framework, de borda nem de infraestrutura, e que a borda não depende da infraestrutura. Um teste de integração lista os casos de uso que existem no código, exige um bean para cada um, e afirma o atributo de transação de cada bean: quem criar um caso de uso e esquecer de registrá-lo ou de declarar a transação derruba o build.

**Os nomes do artigo neste código:**

| Nome no artigo | Onde vive aqui |
|---|---|
| Entities | pacote `domain` de cada contexto: agregados, objetos de valor e as exceções de invariante |
| Use Cases | pacote `application`: as classes `*UseCase`, um método `executar` cada |
| Interface Adapters, Controllers | pacote `api`: os `*Controller` |
| Interface Adapters, Presenters | pacote `api`: os `*Response`, com o `static de(...)` que traduz o agregado para a borda |
| Interface Adapters, Gateways | as portas de saída declaradas em `domain` e `application`, e os adaptadores JPA que as implementam em `infrastructure` |
| Frameworks and Drivers | as classes `*Config` da infraestrutura, mais Tomcat, JPA e Flyway |

**Porquê:** é a forma de ser Clean de fato que custa menos sobre 212 arquivos de produção e preserva três decisões inteiras: o ADR-021, porque nenhum pacote é renomeado nem ganha subpacote; o ADR-005, porque o gate de cobertura mira `*.domain` pelo nome; e o ADR-012, porque nenhuma classe é renomeada.

**Alternativa recusada:** Arquitetura Hexagonal. Ela cabe nos mesmos quatro pacotes e custaria praticamente o mesmo, porque as portas de saída já existem e `api` e `infrastructure` já são adaptadores. Recusada porque a tabela da disciplina indica a Hexagonal para *"sistemas que precisam se comunicar com múltiplas interfaces"*, e este sistema tem uma borda, REST, e uma persistência, PostgreSQL, e porque a Clean nomeia os anéis que os quatro pacotes já são.

**Limites declarados, dois:** o artigo desenha uma porta de entrada por caso de uso, a Use Case Input Port, e aqui não existe interface separada para isso, porque o único chamador de um caso de uso é a borda REST e a interface não teria segundo implementador nem segundo consumidor. E a configuração de segurança segue sendo a única classe de `infrastructure` que importa de `api`, limite que o ADR-003 já declarava: ela monta o corpo do 401 no envelope do contrato e conhece o prefixo das rotas, que são fatos da borda HTTP. Ela também libera sem JWT as duas sondas de saúde do actuator, vivacidade e prontidão, porque o Kubernetes as consulta sem credencial; as duas leem só o estado de disponibilidade da aplicação, sem consultar banco nem e-mail, e nenhum outro endpoint do actuator é exposto. E libera a página pública de resposta ao orçamento, `/acompanhamento.html`, pelo mesmo motivo: quem a abre é o cliente, sem credencial. Ela é um arquivo estático, sem dado nenhum: pede o CPF, obtém o token pelo gateway e só então chama as rotas de acompanhamento, que desde o ADR-033 exigem o JWT do cliente.

---

## ADR-026: As APIs da Fase 2

**Decisão:** as cinco mudanças de API que a fase pede entram sem rota de API nova além do que o enunciado descreve, e a única superfície nova é uma página estática; cada uma tem a leitura adotada declarada aqui: **(1)** os identificadores de status continuam os de hoje, com a tabela de nomes no README e no contrato; **(2)** a abertura da OS aceita serviços e peças opcionais; **(3)** as duas rotas de resposta ao orçamento são a entrada da notificação externa, e o e-mail do orçamento leva o cliente até elas por uma página pública de resposta; **(4)** a listagem sem filtro devolve a fila de atendimento ordenada por status, sem as encerradas; **(5)** toda transição de status envia e-mail ao cliente, como complemento do item 3, e o envio é atômico com a transição.

**Fundamento de negócio:** as cinco mudanças descrevem o mesmo atendimento visto de fora: o cliente pede serviço no balcão, acompanha por um código, responde ao orçamento sem login, recebe aviso a cada passo, e o atendente trabalha por uma fila que mostra primeiro o que está na bancada.

### 1. Identificadores de status, e a tabela de nomes

**Decisão: os identificadores ficam.** O enunciado grafa os nomes em português corrente, e usa grafias diferentes no mesmo documento, "Execução" na consulta de status e "Em Execução" na ordenação da listagem. A API responde `RECEBIDA`, `EM_DIAGNOSTICO`, `AGUARDANDO_APROVACAO`, `EM_EXECUCAO`, `FINALIZADA`, `ENTREGUE` e `CANCELADA`, e o README e as descrições do contrato trazem a tabela que liga o nome do enunciado ao identificador.

**Fundamento técnico:** renomear custaria migration alterando três `CHECK` da primeira versão do schema, a carga de demonstração, o contrato, mais de cento e cinquenta linhas de literais em código e teste, e a Linguagem Ubíqua entregue na fase anterior passaria a divergir do código. O prefixo não é literal nem para quem escreveu o enunciado, e `DIAGNOSTICO` também não seria "Diagnóstico".

**Porquê:** o item pede que a consulta informe a situação atual, e informa; o nome do enunciado chega ao leitor pela tabela, que é onde ele procura.

### 2. Abertura da OS com serviços e peças

**Decisão:** a abertura aceita duas listas **opcionais**, de serviços e de peças, e o caso de uso inclui os itens como o pedido inicial do cliente. Sem itens, a OS nasce sem orçamento, como antes. O guard do agregado passou a aceitar item em `RECEBIDA` e em `EM_DIAGNOSTICO`.

**Fundamento de negócio:** o cliente chega dizendo o que quer, e o atendente não tem por que digitar isso duas vezes. O que ele pede na abertura é pedido, não diagnóstico: o orçamento nasce como rascunho e só vai ao cliente quando o diagnóstico é concluído.

**Fundamento técnico:** a versão 1 do orçamento continua nascendo na inclusão do primeiro item, que é o que o ADR-006 já declarava; o que mudou é que esse primeiro item pode chegar mais cedo. Nada mais no ciclo muda, porque o envio ao cliente segue amarrado à conclusão do diagnóstico.

**Alternativa recusada:** manter item só no diagnóstico e pedir ao atendente uma segunda chamada. Deixaria a letra do requisito descoberta.

### 3. Notificação externa de aprovação e de recusa

**Decisão:** as duas rotas do cliente que já existem, de aprovação e de reprovação pelo código de acompanhamento, **são** a entrada da notificação externa. Nada novo se cria; o contrato e o README passam a chamá-las pelas palavras do enunciado.

**Fundamento técnico:** quem chama essas rotas está fora do sistema e porta o código da OS (ADR-007 e ADR-022), que desde o ADR-033 só identifica a OS: quem responde é o cliente identificado pelo CPF, com o JWT dele. O requisito pede um endpoint para receber a notificação de aprovação ou recusa, e é exatamente o que elas fazem.

**Alternativa recusada:** um endpoint único com a decisão no corpo da requisição. Traria de volta a escrita de decisão como dado, contra o ADR-022, que é a razão de as transições serem disparadas por comando e não por escrita de status.

**O e-mail do orçamento é o front da notificação externa.** Ele leva o link de uma página pública de resposta, `/acompanhamento.html?codigo=<código>`, servida pela própria aplicação como arquivo estático, fora do prefixo da API, com o endereço vindo de `oficina.acompanhamento.url-base`. A página pede o CPF, obtém o JWT do cliente (ADR-033), consulta a situação pela rota de acompanhamento, mostra o orçamento e, só em `AGUARDANDO_APROVACAO`, os botões de aprovar e de recusar, que chamam as duas rotas acima por `POST`. É a atualização de status por ferramenta como e-mail que a fase pede: o cliente recebe o orçamento, clica, e a OS muda de status pela aprovação ou pela recusa.

**Alternativas recusadas para o front:** links que aprovam e recusam por `GET` direto nas rotas, porque `GET` é método seguro e não pode ter efeito colateral (RFC 9110, seção 9.2.1), um cliente de e-mail que pré-carrega os links aprovaria o orçamento sozinho, e a transição deixaria de ser disparada por comando, contra o ADR-022; a página servida por um controller sob `/api/v1`, porque o contrato promete JSON sob o prefixo; e um front-end em contêiner próprio, que custaria uma segunda imagem e um segundo serviço no compose e em `k8s/` para uma tela só.

### 4. A fila de atendimento, com exclusão lógica por status

**Decisão:** a listagem sem filtro devolve a fila ordenada por `EM_EXECUCAO`, `AGUARDANDO_APROVACAO`, `EM_DIAGNOSTICO`, `RECEBIDA` e, dentro do mesmo status, das mais antigas para as mais novas; as OSs `FINALIZADA`, `ENTREGUE` e `CANCELADA` ficam **fora** dela. Com o filtro de status, a listagem devolve as OSs daquele status, **inclusive as encerradas**.

**A exclusão é lógica, e é isso que a torna verificável:** o registro não é apagado nem marcado, continua respondendo pela consulta por identificador e reaparece quando o filtro o pede. **Sem coluna nova:** o critério é o próprio status, então o ADR-014 continua valendo apenas para os quatro cadastros e a OS segue sem coluna `ativo`.

**Fundamento técnico:** a prioridade mora no domínio, no próprio `StatusOrdemServico`, e o caso de uso da listagem apenas ordena por ela; a exclusão é declarada como o complemento dos status encerrados, então um status novo entra na fila por construção, em vez de ficar fora em silêncio.

**Porquê:** a fila existe para o atendente saber o que está na bancada agora. OS entregue não é trabalho, é histórico, e histórico se consulta, não se enfileira.

### 5. E-mail a cada transição de status

**Decisão:** **toda transição de status envia um e-mail ao cliente**, com o status novo e o endereço de acompanhamento, que é a mesma página, pela mesma porta de notificação que envia o orçamento. **O envio é atômico com a transição:** se o e-mail não sai, a transição não acontece. **Cada transição produz exatamente um e-mail:** quando a transição gera orçamento, o e-mail do orçamento é a notificação dela, porque já carrega o status novo e o mesmo endereço. **A abertura da OS também notifica**, porque é a transição que entrega o código de acompanhamento ao cliente, sem o qual a notificação externa de aprovação não tem como chegar.

**O aviso é complemento do item 3.** A atualização de status por e-mail que a fase pede é a resposta ao orçamento pelo link; o aviso a cada passo mantém o cliente informado das transições que ele não decide.

**Fundamento de negócio:** o cliente da oficina liga para saber do carro. O aviso a cada passo é o que substitui o telefonema, e é por isso que ele carrega o endereço de acompanhamento em vez de só o nome do status.

**Fundamento técnico, e ele é próprio deste ADR:** a caixa de e-mail faz parte do ambiente que a entrega sobe, então o envio não depende de provedor externo nem de credencial. Falha visível é preferível a notificação perdida em silêncio, e sem fila nem retentativa a única forma de não perder é derrubar a operação. Um só caminho de código e um só de teste: quem cria um caso de uso que transiciona e esquece de notificar não tem como o teste passar, porque a contagem de e-mails é afirmada contra a contagem de transições gravadas.

**O custo assumido, declarado:** a caixa de e-mail do ambiente passa a ser dependência de toda transição, e não só das duas do orçamento. É o mesmo risco que o ADR-023 já aceitava, agora mais amplo, e ele é local: a caixa sobe no mesmo `docker compose` da aplicação.

**Por que não herdar o fundamento do ADR-023:** aquele ADR justifica a atomicidade dizendo que o cliente precisa receber o orçamento para poder agir, e esse argumento não transfere para uma transição informativa, como a entrega. O fundamento desta decisão é outro, e está escrito acima.

**A notificação lê o contato do cliente da OS mesmo com o cadastro inativado**, e a razão está no ADR-014: Ordem de Serviço encerrada é documento de uma relação de consumo e não pode virar registro órfão porque alguém limpou um cadastro. O guard da inativação recusa apagar cadastro com OS **em andamento**, mas uma OS já finalizada pode ter o cliente inativado depois, e a entrega dela precisa continuar possível. Abrir OS nova para cliente inativo segue recusado, porque essa é a superfície do cadastro, e não a de uma OS que já existe.

**O status vai no identificador da API, não em nome de exibição, no e-mail e na página de resposta.** Um segundo vocabulário para o mesmo fato precisaria de dono, e a tabela do README já liga o identificador ao nome do enunciado.

**Alternativa recusada:** atomicidade só onde o e-mail habilita ação do cliente e melhor esforço nas demais. Cria duas políticas para o mesmo fato, e a segunda é a que perde aviso sem ninguém ver.

---

## ADR-027: Publicação no Kubernetes por manifestos e pipeline, com escala pela CPU

**Decisão:** a aplicação é publicada no cluster do ADR-024 por manifestos YAML em `/k8s`, aplicados com `kubectl`: Deployment, Service, ConfigMap, Secret e HorizontalPodAutoscaler da aplicação, a caixa de e-mail do ambiente, o Job da carga de demonstração e o `metrics-server`. O HPA escala a aplicação de 1 a 4 réplicas **só pela CPU**, com alvo de 70% do pedido de cada réplica. A publicação é feita por uma pipeline do GitHub Actions, em `.github/workflows/ci-cd.yml`, com três jobs: build e testes e a imagem no runner hospedado pelo GitHub, e o deploy num **runner auto-hospedado** na máquina onde o cluster roda. A imagem vai para o GitHub Container Registry. A pipeline não provisiona nada: o Terraform provisiona o cluster e o banco, e a pipeline confirma o banco, publica a aplicação e carrega os dados de demonstração.

**Fundamento de negócio:** o uso do sistema varia ao longo do dia, e a capacidade precisa acompanhar essa variação sem alguém ajustando réplicas à mão: ela sobe quando a demanda sobe e é devolvida quando a demanda cai. E cada mudança no código precisa chegar ao ambiente pelo mesmo caminho, construída e testada antes, sem depender de alguém lembrar a sequência de comandos.

**Fundamento técnico:** cada escolha dos manifestos responde a um comportamento do Kubernetes reproduzido neste cluster, a escolha da métrica do HPA responde a uma conta feita com o uso medido das réplicas, e a forma da pipeline responde a onde o cluster roda. As seções abaixo trazem as três.

### 1. O que os manifestos decidem

- **O Deployment não declara `replicas`.** Quem decide o número de réplicas é o HPA, e o `minReplicas` dele é o piso. Com um número fixo no manifesto, cada `kubectl apply` devolveria o Deployment àquele número e desfaria a escala em andamento.
- **Toda réplica declara pedido e limite de CPU e de memória.** O HPA calcula a utilização como o uso dividido pelo pedido, e sem pedido não há percentual para comparar com o alvo.
- **Três sondas HTTP, como a aula de probes da disciplina de Kubernetes ensina:** inicialização, prontidão e vivacidade. A aula recomenda um endpoint para cada tipo de sonda, para evitar conflito entre elas. Prontidão e vivacidade seguem a recomendação, com `/actuator/health/readiness` e `/actuator/health/liveness`, e usam os intervalos do exemplo da aula: prontidão a cada 5 segundos com espera de 3, vivacidade a cada 10 com espera de 5. A sonda de inicialização se afasta da recomendação e repete o endpoint da vivacidade, porque ela existe para segurar a vivacidade até o boot terminar e pergunta a mesma coisa com mais paciência: a cada 5 segundos, por até 3 minutos. O exemplo da aula espera 120 segundos antes da primeira consulta; aqui o boot leva cerca de 16 segundos, e uma espera fixa de 2 minutos deixaria cada réplica nova fora do Service justamente na janela em que o HPA precisa dela.
- **A atualização é gradual e não perde capacidade:** `RollingUpdate` com `maxUnavailable: 0` e `maxSurge: 1`, então uma réplica nova fica pronta antes de uma antiga sair.
- **Cada réplica espera 10 segundos antes de começar a desligar**, por um `preStop` com `sleep`. Quando uma réplica sai, pelo rollout ou pela descida do HPA, a retirada dela do Service e o desligamento da aplicação correm ao mesmo tempo, e por um instante chamadas ainda chegam a uma réplica que já parou de aceitar conexão. Medido neste cluster, com duas réplicas e chamadas contínuas à porta 8080 durante um rollout: sem a pausa, 3 de 405 chamadas falharam, uma delas presa até o tempo limite; com a pausa, nenhuma de 418. É o ajuste que a documentação do Spring Boot recomenda para rodar no Kubernetes, e é ele que sustenta a frase de cima, de que a atualização não perde capacidade.
- **O Service é `NodePort` na porta `30080`**, que o cluster publica em `127.0.0.1:8080` pelo mapeamento declarado no Terraform (ADR-024). Com uma aplicação só num cluster local, um Ingress acrescentaria um controlador sem acrescentar rota.
- **Configuração e segredo ficam separados.** O ConfigMap guarda o que não é sensível, e o Secret guarda o segredo do JWT, com o mesmo valor local de avaliação que o `docker-compose.yml` já usa e o README já declara. Usuário e senha do banco não são repetidos: a aplicação os lê do Secret `banco`, que o Terraform cria, e o fato fica com um dono só.
- **A carga de demonstração é um Job** que roda o mesmo `seed/carrega.sh` do compose, lendo os arquivos de um ConfigMap gerado de `seed/` na hora da publicação. O Job é apagado antes de cada `apply`, porque o modelo de Pod de um Job não pode mudar depois de criado; como a carga é idempotente (ADR-015), rodá-la de novo não altera nada.
- **Todo objeto da aplicação declara o namespace `oficina`.** O `kubectl apply -f k8s/` aplica objetos de dois namespaces, porque o `metrics-server` vive em `kube-system`, e por isso não pode receber `-n`; e o endereço curto do banco, `banco:5432`, só resolve de dentro do namespace dele, pelo motivo registrado em `infra/README.md`.
- **O `metrics-server` é o manifesto oficial da versão 0.9.0, com a opção `--kubelet-insecure-tls`.** O kubelet do `kind` usa certificado autoassinado, e sem essa opção o coletor recusa a conexão, não há métrica e o HPA não escala. O projeto do `metrics-server` marca a opção como própria para teste, e é o caso: o cluster é local e descartável.

### 2. A escala pela CPU, e a conta que exclui a memória

A aula de dimensionamento automático da disciplina de Kubernetes apresenta o HPA com CPU, memória e métricas personalizadas, diz que *"a escolha da métrica certa dependerá do aplicativo e das necessidades específicas do ambiente"*, e o exemplo dela monitora só a CPU: `autoscaling/v1`, mínimo de 1 réplica, máximo de 10, `targetCPUUtilizationPercentage: 70`. O manifesto daqui é o mesmo exemplo na versão atual da API, `autoscaling/v2`, em que o alvo de 70% se escreve `averageUtilization: 70`. O máximo é 4, e não 10, porque o cluster são dois nós na mesma máquina.

**Por que a memória fica fora, medido e não estimado.** O HPA calcula as réplicas desejadas de cada métrica como `teto(réplicas atuais × uso ÷ alvo)` e segue a maior das contas. Neste cluster, contra um pedido de 512 MiB, a réplica usou 277 MiB antes da carga, cada uma das quatro usou cerca de 300 MiB sob carga, e a que sobrou depois da descida seguiu em 302 MiB com a CPU parada: 54%, 59% e 59%. A memória de uma JVM quase não se move com a carga, porque o heap que ela ocupou continua ocupado. Com a memória como segunda métrica, e o mesmo alvo de 70%, a conta dela depois de a carga acabar daria `teto(4 × 59 ÷ 70) = 4`, e o HPA ficaria em 4 réplicas enquanto a CPU já pedisse 1. Para a memória autorizar a volta de 4 para 1, o uso teria de cair abaixo de 17,5% do pedido, e a aplicação parada usa 54%. **O "CPU/memória" do enunciado é lido como uma ou outra**, e a métrica que acompanha a demanda desta aplicação é a CPU.

**A carga que prova a escala** é um Pod dentro do cluster chamando o login em laço. O login confere a senha com BCrypt, que custa CPU a cada chamada, e isso simula o aumento de carga que o enunciado pede sem instalar ferramenta; a aula cita K6 e JMeter, que fariam o mesmo com uma instalação a mais. Medido neste cluster: a CPU passou do alvo cerca de 30 segundos depois de a carga começar, e o HPA chegou a 4 réplicas em menos de um minuto, numa medição passando por 3 e nas outras indo direto de 1 para 4. As duas sequências são a mesma conta: a primeira leitura acima do alvo dá `teto(1 × uso ÷ 70)`, que já é 4 quando o uso passa de 210%. Com a carga desligada, a CPU caiu abaixo do alvo em pouco mais de um minuto, e o HPA voltou a 1 réplica cerca de 6 minutos depois de a carga parar, dos quais 5 são a janela de estabilização padrão da descida.

### 3. A pipeline

- **Um arquivo só, `.github/workflows/ci-cd.yml`**, o nome que a aula de fundamentos da disciplina de GitHub Actions usa. Ela dispara em `push` e `pull_request` na `main` e pelo botão de execução manual da aba Actions.
- **Build e testes, no runner hospedado pelo GitHub:** o build da aplicação e o `mvn verify`, com os testes de integração em Testcontainers, porque o runner hospedado pelo GitHub tem Docker. No mesmo job, `terraform init -backend=false`, `fmt -check` e `validate`, comandos da aula de principais comandos da disciplina de Terraform, que conferem o código sem precisar do estado. A aula de IaC em pipelines da disciplina de DevOps põe o `plan` na pipeline como ensaio antes de aplicar; aqui ele fica fora, porque o estado é local (ADR-024) e o runner hospedado não o tem, então um `plan` lá anunciaria criar tudo de novo a cada execução. O `validate` sem `init` falha por não encontrar os providers, e por isso o `init` sem backend vem antes.
- **A imagem, no runner hospedado pelo GitHub, só na `main` e fora de pull request:** publicada no GitHub Container Registry com o token do próprio job, com a tag do SHA do commit, que é imutável, e a tag `main`. A disciplina de GitHub Actions ensina o Docker Hub com um token pessoal guardado em segredo; o registro do GitHub faz o mesmo sem conta nova e sem segredo a rotacionar.
- **O deploy, no runner auto-hospedado, só na `main` e fora de pull request.** A tag do SHA substitui `main` numa cópia dos manifestos, e a troca é conferida na cópia antes de qualquer comando no cluster, então cada commit publicado vira exatamente uma revisão do Deployment, apontando para a imagem dele; aplicar o manifesto com `main` e trocar a imagem depois geraria duas revisões por publicação, e publicar de novo o mesmo commit não cria revisão, porque o Deployment não muda. O manifesto versionado continua com `main`, para que `kubectl apply -f k8s/` funcione à mão, e o job carrega a imagem nos nós com as duas tags.
- **O job gera o próprio kubeconfig** com `kind get kubeconfig`, no diretório temporário do job, e não usa o contexto corrente do `kubectl` da máquina: se a máquina conhece outros clusters, a publicação não tem como cair num deles.
- **O passo "Deploy do banco de dados" vem depois da aplicação dos manifestos**, porque o schema nasce no boot da aplicação, pelo Flyway, e a carga espera o schema existir.

### 4. O runner auto-hospedado, e o alerta que a disciplina faz

**Por que um runner auto-hospedado:** o cluster roda na máquina de quem o provisionou (ADR-024), e o runner hospedado pelo GitHub não alcança essa máquina. A aula de GitHub Actions em ambientes on-premises apresenta o runner auto-hospedado justamente para jobs que precisam de recursos dentro da rede local.

**O alerta:** a aula de otimização de pipelines da disciplina de DevOps diz que *"self-hosted runners não são recomendados para repositórios públicos, pois o código de qualquer pull request pode ser executado em sua infraestrutura"*. Este repositório é público, e a resposta são cinco medidas somadas:

1. o repositório exige aprovação para rodar workflow de qualquer colaborador externo, e é essa a medida que de fato segura, porque num pull request o workflow executado é o do branch do próprio pull request;
2. o job de deploy só roda em `push` na `main` e pelo botão de execução manual;
3. o runner tem rótulo próprio, `oficina-local`, e roda em primeiro plano só nas janelas de trabalho, nunca como serviço;
4. o workflow declara a permissão mínima: leitura do conteúdo, escrita de pacote só no job da imagem e leitura de pacote no deploy;
5. nenhum segredo fica gravado no runner, que é uma das boas práticas da aula de on-premises: o login no registro usa o token do job e é desfeito ao fim dele, o checkout não guarda credencial, e o kubeconfig vive no diretório temporário do job.

**Com o runner desligado,** o deploy espera na fila e os outros dois jobs rodam normalmente. A aula de on-premises registra o limite: um job para runner auto-hospedado fica no máximo 24 horas na fila antes de falhar.

### 5. O banco de dados na pipeline

O enunciado pede o banco provisionado pelo Terraform e, na pipeline, o deploy do banco de dados. **A leitura adotada:** o Terraform **provisiona** o banco, e a pipeline **não roda `terraform apply`**. O estado do Terraform é local (ADR-024), e um `apply` disparado pelo runner teria um estado diferente do `apply` feito no terminal da mesma máquina, e tentaria criar um cluster que já existe. O deploy do banco de dados, na pipeline, é o passo com esse nome, que confirma o banco provisionado de pé, mostra no log o que o Flyway fez no boot da aplicação, a migration aplicada ou o aviso de que o schema já está em dia, e espera a carga de demonstração terminar.

**Porquê:** é a configuração que sobe e desce sozinha com a demanda desta aplicação, com os objetos que o enunciado nomeia e mais os três que o ambiente precisa para funcionar: a caixa de e-mail, a carga de demonstração e o coletor de métricas. E a pipeline publica no mesmo cluster em que o Terraform provisionou o banco e em que o HPA escala, então publicação, banco e escala são um ambiente só.

**Alternativa recusada:** escalar por CPU e memória juntas. É a leitura mais literal do enunciado, e a conta acima mostra que ela prende a aplicação no máximo de réplicas depois do primeiro pico. Helm e Kustomize ficam fora pelo mesmo motivo do ADR-024: o enunciado pede manifestos YAML, e uma camada a mais esconderia o que precisa ficar à vista. Um cluster efêmero criado dentro do job hospedado não dependeria da máquina ligada, mas publicaria num cluster que morre com o job e que não é o provisionado pelo Terraform. O `terraform apply` na pipeline, com o estado num caminho fixo fora do checkout, seria um mecanismo a mais para manter em sincronia com o terminal. E o Docker Hub traria uma conta e um segredo a mais.

**Consequência aceita:** os manifestos seguem os valores padrão do Terraform, o nome do cluster, o namespace e o nome do banco, então quem trocar esses valores no `terraform.tfvars` troca também em `k8s/`. E a opção do `metrics-server` confia no certificado do kubelet sem verificá-lo, o que só é aceitável num cluster local e descartável. O deploy depende de a máquina estar ligada, com o cluster de pé e o runner rodando, e o terminal do runner fica preso enquanto ele estiver ligado.

**Substituído pelo ADR-029 na Fase 2**, que leva a publicação e o provisionamento para a pipeline na nuvem. Este registro fica como histórico da decisão.

---

## ADR-028: Cluster Kubernetes na AWS (EKS), provisionado por Terraform

**Decisão:** o cluster Kubernetes desta fase é um **Amazon EKS** na região `us-east-1`, provisionado pelo Terraform em `infra/`, e o **banco de dados é provisionado pelo mesmo `apply`, dentro do cluster**. Um assunto por arquivo: `rede.tf` cria a VPC com duas sub-redes públicas, o internet gateway e a rota de saída; `iam.tf`, as roles do cluster, dos nós e do driver de volumes, só com políticas gerenciadas pela AWS; `eks.tf`, o cluster em Kubernetes 1.35, em suporte padrão e com acesso por access entry; `nos.tf`, dois nós `t3.medium` em número fixo; `acesso.tf`, o usuário de quem aplica e a role da pipeline como administradores do cluster; `complementos.tf`, o agente de Pod Identity, o driver de volumes EBS e o `metrics-server`; `armazenamento.tf`, a StorageClass `gp3`; `namespace.tf` e `banco.tf`, o namespace e o banco, com segredo, volume, Deployment e Service. O estado fica num bucket S3, com trava nativa. Os objetos da aplicação ficam em manifestos YAML em `/k8s`, aplicados com `kubectl` (ADR-029). **Não se usa `helm`, nem módulo pronto.**

**Fundamento de negócio:** o enunciado pede o *"provisionamento do cluster Kubernetes (local ou cloud)"* e deixa a escolha com quem constrói. A disciplina de Terraform da fase ensina o provisionamento na AWS do começo ao fim, e a aula de criação de infraestrutura na AWS é esta mesma stack: VPC, sub-redes públicas, EKS, node group e access entry. Na aula ao vivo de apresentação do Tech Challenge, o professor sugere mostrar no vídeo a subida da infraestrutura. O custo, que é o argumento contra a nuvem, fica contido por construção: o ambiente sobe e desce na mesma sessão de uso, e um alarme de orçamento na conta avisa se algo ficar de pé.

**Fundamento técnico:**

- **A rede segue a aula, com duas sub-redes em vez de três.** O EKS exige duas zonas, e a terceira só serviria a um terceiro nó que a cota de uma conta nova não comporta. As zonas são escolhidas sem a de ID `use1-az3`, que o EKS não aceita em `us-east-1`. Sem NAT e sem sub-rede privada, como na aula.
- **Kubernetes 1.35, com a política de suporte e o modo de acesso declarados.** A versão da aula está hoje em suporte estendido, que cobra seis vezes mais pela hora do plano de controle; a 1.35 fica em suporte padrão até março de 2027 e é a mesma versão em que os manifestos foram provados. Os dois atributos vão escritos porque o padrão da API é o suporte estendido e o modo de acesso antigo, por ConfigMap, e o modo de acesso não se muda depois.
- **Dois nós `t3.medium`, fixos**, 4 vCPUs dentro da cota de 5 de uma conta nova, com folga para a aplicação em até 4 réplicas, o banco e a caixa de e-mail.
- **O banco é um Deployment de uma réplica com volume EBS**, criado pelo driver CSI com identidade própria por Pod Identity, e não pela role dos nós, que todo Pod herdaria. A disciplina de Kubernetes cita o EBS entre os backends de volume persistente e ensina a StorageClass que o liga.
- **O estado fica num bucket S3, com a trava do próprio backend** (`use_lockfile`), porque o terminal e a pipeline aplicam a mesma infraestrutura. A trava por tabela DynamoDB, que a aula de backends cita, está declarada obsoleta pela HashiCorp.
- **Três comportamentos da AWS, medidos, estão tratados no código** e descritos em `infra/README.md`: a permissão de administrador associada ao cluster leva alguns segundos para valer dentro dele; os nós falam com a API do cluster pelo endereço público dela, então a rota de saída precisa sair depois deles na destruição; e o driver de volumes precisa de alguns segundos depois de liberado o volume do banco para apagá-lo, antes de ser removido.

**Porquê:** o que a nuvem muda é onde o cluster roda e quanto ele custa por hora. O que não muda é o que a avaliação olha: os mesmos objetos de Kubernetes, o mesmo método do Terraform (`plan`, `apply`, `destroy`, estado), o banco provisionado junto do cluster e o mesmo caminho de execução local para quem corrige. E a nuvem acrescenta o que a fase ensina e um cluster na máquina do desenvolvedor não mostra: rede, identidade e um estado que o terminal e a pipeline dividem.

**Alternativas recusadas:**

- **Cluster local com `kind`**, que foi a decisão do ADR-024. Ela se sustentava no controle do ambiente na hora da gravação e no custo zero. Deixa de ser a melhor quando a fase ensina a nuvem e o custo fica contido pela destruição ao fim de cada sessão.
- **RDS para o banco:** nenhuma aula da fase o provisiona, ele cobra por hora mesmo parado, e a persistência dentro do cluster é o que a disciplina de Kubernetes ensina.
- **NAT gateway e sub-rede privada:** cobram por hora e por volume trafegado, e a própria aula não os cria.
- **Service do tipo `LoadBalancer`:** cria um balanceador fora do Terraform, que cobra por hora e é o resto mais comum depois da destruição. O acesso é por `kubectl port-forward` (ADR-029).
- **Módulos prontos de VPC e de EKS:** não aparecem nas aulas, que copiam os recursos da documentação do provider, e o de EKS cria por padrão uma chave KMS, mais um recurso a sobrar.
- **Plano gratuito da AWS:** a conta fecha sozinha quando o crédito acaba ou aos seis meses, e os tipos de instância do plano são pequenos demais para a aplicação em quatro réplicas.

**Consequência aceita:** o ambiente custa cerca de US$ 0,20 por hora de pé; a subida levou 12m40s e a destruição 11m38s na medição; e ele depende de terceiros que o cluster local não tinha, a AWS e o GitHub Actions. Entre as sessões de uso o cluster não existe, e a pipeline trata isso (ADR-029). Reproduzir o Kubernetes exige conta AWS: quem não tem roda a aplicação pelo `docker compose`, o caminho de execução local do README, e vê o cluster no vídeo. O bucket do estado e a identidade da pipeline nascem fora do Terraform, uma vez, porque ele depende dos dois.

**Substituído pelo ADR-031 na Fase 3**, que leva o banco para o RDS e o cluster para um repositório próprio. Este registro fica como histórico da decisão.

---

## ADR-029: A pipeline na nuvem: OIDC, provisionamento por botão e publicação sem runner próprio

**Decisão:** a aplicação é publicada no cluster do ADR-028 por manifestos YAML em `/k8s`, aplicados com `kubectl`: Deployment, Service, ConfigMap, Secret e HorizontalPodAutoscaler da aplicação, a caixa de e-mail do ambiente e o Job da carga de demonstração. O HPA escala a aplicação de 1 a 4 réplicas **só pela CPU**, com alvo de 70% do pedido de cada réplica. O Service é `ClusterIP`, e o acesso é por `kubectl port-forward`. São dois workflows do GitHub Actions, os dois em runner hospedado pelo GitHub: **`ci-cd.yml`**, que a cada push na `main` faz o build, os testes e a conferência do Terraform, publica a imagem no GitHub Container Registry e publica a aplicação no cluster, e **`infra.yml`**, o workflow "Infraestrutura", que **provisiona ou destrói o ambiente por botão**, com o `apply` ou o `destroy` do Terraform sobre o mesmo estado que o terminal usa. A pipeline entra na AWS **por OIDC**, assumindo uma role só, sem chave guardada. Substitui o ADR-027 inteiro: o que dele continua valendo está reafirmado abaixo.

**Fundamento de negócio:** o uso do sistema varia ao longo do dia, e a capacidade precisa acompanhar essa variação sem alguém ajustando réplicas à mão. Cada mudança no código precisa chegar ao ambiente pelo mesmo caminho, construída e testada antes. E o ambiente custa por hora, então ele só existe quando alguém o usa: a pipeline precisa saber criá-lo e destruí-lo, e precisa saber se comportar quando ele não existe.

**Fundamento técnico:** as escolhas dos manifestos respondem a comportamentos do Kubernetes medidos, a métrica do HPA responde a uma conta feita com o uso medido das réplicas, e a forma da pipeline responde a onde o cluster roda e a quanto ele custa. As seções abaixo trazem as quatro partes.

### 1. O que os manifestos decidem

- **O Deployment não declara `replicas`.** Quem decide o número de réplicas é o HPA, e o `minReplicas` dele é o piso. Com um número fixo no manifesto, cada `kubectl apply` devolveria o Deployment àquele número e desfaria a escala em andamento.
- **Toda réplica declara pedido e limite de CPU e de memória.** O HPA calcula a utilização como o uso dividido pelo pedido, e sem pedido não há percentual para comparar com o alvo.
- **Três sondas HTTP, como a aula de probes da disciplina de Kubernetes ensina:** inicialização, prontidão e vivacidade. Prontidão e vivacidade usam endpoints próprios, `/actuator/health/readiness` e `/actuator/health/liveness`, com os intervalos do exemplo da aula: prontidão a cada 5 segundos com espera de 3, vivacidade a cada 10 com espera de 5. A sonda de inicialização repete o endpoint da vivacidade, porque existe para segurar a vivacidade até o boot terminar: a cada 5 segundos, por até 3 minutos. O boot leva cerca de 30 segundos num nó `t3.medium`, e uma espera fixa de 2 minutos, como a do exemplo, deixaria cada réplica nova fora do Service justamente na janela em que o HPA precisa dela.
- **A atualização é gradual e não perde capacidade:** `RollingUpdate` com `maxUnavailable: 0` e `maxSurge: 1`.
- **Cada réplica espera 10 segundos antes de começar a desligar**, por um `preStop` com `sleep`. Quando uma réplica sai, a retirada dela do Service e o desligamento da aplicação correm ao mesmo tempo, e por um instante chamadas ainda chegam a uma réplica que já parou de aceitar conexão. Medido com duas réplicas e chamadas contínuas durante um rollout: sem a pausa, 3 de 405 chamadas falharam; com a pausa, nenhuma de 418. É o ajuste que a documentação do Spring Boot recomenda para o Kubernetes.
- **O Service é `ClusterIP`, e o acesso de fora do cluster é por `kubectl port-forward`**, o método que a aula de Services da disciplina de Kubernetes usa, e que passa pela API do cluster com a credencial de quem o roda. Nenhuma porta dos nós fica aberta para a internet, e nenhum balanceador é criado fora do Terraform.
- **Configuração e segredo ficam separados.** O ConfigMap guarda o que não é sensível, e o Secret guarda o segredo do JWT, com o mesmo valor de avaliação do `docker-compose.yml`. Usuário e senha do banco não são repetidos: a aplicação os lê do Secret `banco`, que o Terraform cria, e o fato fica com um dono só.
- **A carga de demonstração é um Job** que roda o mesmo `seed/carrega.sh` do compose, lendo os arquivos de um ConfigMap gerado de `seed/` na hora da publicação. O Job é apagado antes de cada `apply`, porque o modelo de Pod de um Job não pode mudar depois de criado; como a carga é idempotente (ADR-015), rodá-la de novo não altera nada.
- **Todo objeto da aplicação declara o namespace `oficina`**, então `kubectl apply -f k8s/` publica no lugar certo qualquer que seja o namespace corrente de quem o roda; e o endereço curto do banco, `banco:5432`, só resolve de dentro do namespace dele, pelo motivo registrado em `infra/README.md`.
- **O `metrics-server` não está em `/k8s`:** ele é um complemento do cluster, criado pelo Terraform (ADR-028), na versão que a AWS valida para a versão do Kubernetes, e confia no certificado do kubelet sem precisar desligar a verificação.

### 2. A escala pela CPU, e a conta que exclui a memória

A aula de dimensionamento automático da disciplina de Kubernetes apresenta o HPA com CPU, memória e métricas personalizadas, diz que *"a escolha da métrica certa dependerá do aplicativo e das necessidades específicas do ambiente"*, e o exemplo dela monitora só a CPU, com alvo de 70%. O manifesto daqui é o mesmo exemplo na versão atual da API, `autoscaling/v2`. O máximo é 4, e não 10, porque o cluster são dois nós `t3.medium`: quatro réplicas de `250m` e 512 MiB, mais o banco e a caixa de e-mail, cabem com folga na CPU e na memória que os dois nós oferecem aos Pods.

**Por que a memória fica fora, medido e não estimado.** O HPA calcula as réplicas desejadas de cada métrica como `teto(réplicas atuais × uso ÷ alvo)` e segue a maior das contas. Contra um pedido de 512 MiB, a réplica usou 277 MiB antes da carga, cada uma das quatro usou cerca de 300 MiB sob carga, e a que sobrou depois da descida seguiu em 302 MiB com a CPU parada: 54%, 59% e 59%. A memória de uma JVM quase não se move com a carga, porque o heap que ela ocupou continua ocupado. Com a memória como segunda métrica e o mesmo alvo de 70%, a conta dela depois de a carga acabar daria `teto(4 × 59 ÷ 70) = 4`, e o HPA ficaria em 4 réplicas enquanto a CPU já pedisse 1. **O "CPU/memória" do enunciado é lido como uma ou outra**, e a métrica que acompanha a demanda desta aplicação é a CPU.

**A carga que prova a escala** é um Pod dentro do cluster chamando o login em laço, como a aula de dimensionamento automático faz com um laço em bash chamando a aplicação, ao lado do K6. O login confere a senha com BCrypt, que custa CPU a cada chamada, e isso simula o aumento de carga sem instalar ferramenta. Medido no cluster da AWS: o HPA subiu para 2 réplicas 34 segundos depois de a carga começar, pediu 4 aos 49 segundos, e as 4 estavam prontas em 1m30s, duas em cada nó. Com a carga desligada, voltou a 1 réplica 5m50s depois, dos quais 5 minutos são a janela de estabilização padrão da descida.

### 3. A pipeline

- **Dois arquivos.** `.github/workflows/ci-cd.yml`, o nome que a aula de fundamentos da disciplina de GitHub Actions usa, dispara em `push` e `pull_request` na `main` e pelo botão de execução manual. `.github/workflows/infra.yml`, o workflow "Infraestrutura", dispara só pelo botão, com a escolha entre `apply` e `destroy`. Os dois rodam em `ubuntu-24.04`, versão fixada porque o rótulo `ubuntu-latest` troca de versão maior entre outubro e novembro de 2026, com ferramentas de versão nova.
- **Build e testes:** o build da aplicação e o `mvn verify`, com os testes de integração em Testcontainers. No mesmo job, `terraform init -backend=false`, `fmt -check` e `validate`, que conferem o código do Terraform sem credencial e sem estado, a cada push e a cada pull request.
- **A imagem, só na `main` e fora de pull request:** publicada no GitHub Container Registry com o token do próprio job, com a tag do SHA do commit, que é imutável, e a tag `main`. O pacote é público, e os nós do cluster puxam a imagem sem credencial nenhuma.
- **O deploy, só na `main` e fora de pull request**, em seis passos: a **credencial da AWS**, pela role da seção 4; o **`kubectl` na versão do cluster**, pelo motivo do item seguinte; a **conferência do cluster**, que pergunta à AWS se o cluster existe, e só com ele `ACTIVE` gera um kubeconfig no diretório temporário do job e confere os nós e o banco; a **aplicação dos manifestos**, com a tag do SHA no lugar de `main` numa cópia dos manifestos, conferida antes de qualquer comando no cluster, de modo que cada commit publicado vira exatamente uma revisão do Deployment; o **deploy do banco de dados**; e a **conferência da aplicação**, que chama a sonda de prontidão por um `port-forward` aberto no próprio job.
- **O `kubectl` do job é baixado na versão do cluster e conferido por uma soma fixada no workflow.** O que vem no runner está duas versões menores acima, fora da distância de uma versão que o Kubernetes garante entre cliente e servidor.
- **Publicação e provisionamento têm cada um a sua fila** (`concurrency`): dois deploys não rodam juntos, nem dois `apply`.

### 4. A identidade da pipeline na AWS

**Por OIDC, e não por chave guardada em segredo.** O GitHub emite para cada execução um token assinado, e a AWS o troca por uma credencial temporária da role `oficina-github-actions`, que vale só durante o job. A apostila de CI/CD para arquiteturas serverless, da disciplina de DevOps, diz que a melhor prática é o OpenID Connect; os exemplos das aulas usam chaves de acesso porque o ambiente de laboratório delas não permite criar role.

**A política de confiança é o controle.** A role só aceita um token cuja audiência seja `sts.amazonaws.com` e cujo assunto seja a branch `main` deste repositório, nos dois formatos que o GitHub emite para um repositório criado depois de 15/07/2026: com os IDs do dono e do repositório, e com os nomes. Um pull request não alcança a role por três caminhos independentes: o assunto dele não é a `main`, o job de deploy não roda em pull request, e o GitHub não entrega o token a um pull request vindo de fork. Na `main` só o dono do repositório escreve.

**`AdministratorAccess`, e a divergência declarada do menor privilégio.** O Terraform cria rede, IAM, cluster, instâncias e lê o bucket do estado; uma política sob medida para isso tem centenas de linhas e quebra a cada recurso novo. O que restringe a role é quem pode assumi-la, e não o que ela pode fazer: é uma role só, para o provisionamento e a publicação, porque uma segunda role para o deploy dobraria a configuração sem reduzir o que a primeira já pode.

**Sem runner próprio.** Com o cluster na AWS, o runner hospedado pelo GitHub o alcança pela API pública dele, autenticado pela role. O alerta da aula de otimização de pipelines da disciplina de DevOps, de que *"self-hosted runners não são recomendados para repositórios públicos"*, não se aplica aqui: nenhum job deste repositório roda em máquina de alguém.

### 5. O banco de dados e o provisionamento na pipeline

O enunciado pede o banco provisionado pelo Terraform e, na pipeline, o deploy do banco de dados. **O Terraform provisiona o banco junto com o cluster, e a pipeline roda esse `terraform apply`, pelo botão do workflow "Infraestrutura"**, sobre o estado no bucket S3 que o terminal também usa. A aula de IaC em pipelines da disciplina de DevOps e a aula de Terraform Cloud da disciplina de Terraform põem o `apply` na esteira, e na aula ao vivo de apresentação do Tech Challenge o professor pede a infraestrutura inteira em código e na esteira. O passo "Deploy do banco de dados" do `ci-cd.yml` confirma o banco provisionado de pé, mostra no log o que o Flyway fez no boot da aplicação e espera a carga de demonstração.

**Por botão, e não a cada push.** O cluster é destruído ao fim de cada sessão de uso. Um `apply` a cada push recriaria o EKS em 12 minutos a cada commit e o deixaria cobrando até alguém lembrar de destruí-lo. A doutrina da apostila, o `plan` na integração contínua e o `apply` em ambiente controlado, fica atendida pelo `validate` a cada push e pelo `apply` só por ação explícita de quem tem escrita na `main`, com o `plan` impresso no log antes de ser aplicado.

**Com o cluster destruído, o deploy termina verde e diz que pulou.** A conferência do cluster distingue três casos: o cluster não existe, e o job escreve no resumo "Cluster oficina não encontrado: publicação pulada" e os passos seguintes não rodam; o cluster existe mas não está ativo, e o job falha; ou a pergunta à AWS falha por outro motivo, como permissão negada ou credencial ausente, e o job falha. Um cluster numa região diferente da configurada é, para a AWS, um cluster que não existe, e cai no primeiro caso. Um job vermelho a cada push entre sessões treinaria quem olha a pipeline a ignorar o vermelho.

**Porquê:** é a configuração que sobe e desce sozinha com a demanda desta aplicação, num cluster que só existe enquanto é usado, com a pipeline capaz de criá-lo, publicar nele e destruí-lo, sem chave guardada e sem máquina de ninguém no caminho.

**Alternativas recusadas:**

- **`apply` a cada push na `main`**, a demonstração literal da aula de IaC em pipelines: com o cluster destruído entre sessões, cada push recriaria e deixaria de pé um cluster que cobra por hora.
- **Provisionamento só pelo terminal:** o estado mora num bucket que o terminal e a pipeline alcançam, e o material e o professor põem o `apply` na esteira.
- **Chaves de acesso em segredos do repositório**, como nos exemplos das aulas: credencial de longa duração que vaza por qualquer descuido, contra uma credencial que vale só durante o job.
- **Política IAM sob medida** e **duas roles**: as razões estão na seção 4.
- **Service `NodePort`:** no EKS exigiria abrir a porta no security group dos nós e expor na internet uma API com usuário de demonstração.
- **Service `LoadBalancer`:** cria um balanceador pelo controlador da AWS, fora do Terraform, que cobra por hora e impede a VPC de ser apagada se sobrar.
- **Amazon ECR:** um repositório a mais no Terraform, imagens que sobrevivem à destruição e uma credencial a mais, para o mesmo papel que o GitHub Container Registry cumpre com o token do job.
- **Escalar por CPU e memória juntas:** a conta da seção 2 mostra que a memória prende a aplicação no máximo de réplicas depois do primeiro pico.
- **Helm e Kustomize:** o enunciado pede manifestos YAML, e uma camada a mais esconderia o que precisa ficar à vista.

**Consequência aceita:** o bucket do estado e a identidade da pipeline nascem fora do Terraform, uma vez, e estão descritos no README. O ID da conta AWS aparece no log público das execuções, e a AWS não o classifica como segredo; os ARNs vêm de segredos do repositório e saem mascarados. Quem olha a aba Actions vê a última execução de cada workflow, então a última publicação antes de destruir o ambiente é um deploy de verdade, com o cluster de pé. A API só é alcançável da máquina de quem roda o `port-forward`, com credencial no cluster. E as duas filas não se enxergam: disparar uma publicação com o "Infraestrutura" rodando é erro de quem dispara, e o README diz isso.

**Substituído pelo ADR-032 na Fase 3**, que estende a pipeline aos quatro repositórios. Este registro fica como histórico da decisão.

---

## ADR-030: Quatro repositórios, e o contrato entre eles no SSM

**Decisão:** a solução vive em **quatro repositórios públicos**, um por responsabilidade, como o enunciado da Fase 3 pede:

| Repositório | Responsabilidade |
|---|---|
| [`oficina-mecanica-api`](https://github.com/paulo-juchimiuk/oficina-mecanica-api) | a aplicação, os manifestos que a publicam no Kubernetes, os RFCs e os ADRs. É o repositório das Fases 1 e 2, continuado com o histórico; o estado entregue na Fase 2 fica marcado pela tag `fase-2` |
| [`oficina-mecanica-infra-kubernetes`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-kubernetes) | a rede, o cluster EKS e o balanceador interno que recebe o tráfego do API Gateway |
| [`oficina-mecanica-infra-banco`](https://github.com/paulo-juchimiuk/oficina-mecanica-infra-banco) | o banco de dados gerenciado e o documento do modelo relacional |
| [`oficina-mecanica-autenticacao`](https://github.com/paulo-juchimiuk/oficina-mecanica-autenticacao) | a função serverless de autenticação por CPF e o API Gateway |

**Um repositório lê o que outro criou por parâmetros do SSM Parameter Store, com o prefixo `/oficina/`.** Quem cria o recurso escreve o parâmetro, com `aws_ssm_parameter`; quem depende dele o lê, com `data "aws_ssm_parameter"` no Terraform ou com `aws ssm get-parameter` na pipeline. Segredo não vai para parâmetro: fica no Secrets Manager, e o parâmetro guarda só o ARN dele. O contrato, nomeado:

| Parâmetro | Escrito por | Lido por |
|---|---|---|
| `/oficina/rede/vpc-id`, `/oficina/rede/sub-redes-privadas` | infra-kubernetes | infra-banco, autenticacao |
| `/oficina/rede/sub-redes` | infra-kubernetes | autenticacao |
| `/oficina/rede/sg-dos-nos` | infra-kubernetes | infra-banco |
| `/oficina/cluster/nome` | infra-kubernetes | api |
| `/oficina/balanceador/listener-arn`, `/oficina/balanceador/sg` | infra-kubernetes | autenticacao |
| `/oficina/balanceador/target-group-arn` | infra-kubernetes | a conferência da saúde dos nós, no README do cluster |
| `/oficina/aplicacao/segredo-jwt-arn` | infra-kubernetes | api |
| `/oficina/banco/endereco`, `/oficina/banco/nome` | infra-banco | api, autenticacao |
| `/oficina/banco/porta`, `/oficina/banco/sg` | infra-banco | autenticacao |
| `/oficina/banco/segredo-mestre-arn` | infra-banco | api |
| `/oficina/banco/segredo-autenticacao-arn` | infra-banco | api, autenticacao |
| `/oficina/autenticacao/segredo-jwt-arn`, `/oficina/gateway/url` | autenticacao | api |

**A documentação mora com o que ela descreve.** Cada README descreve o próprio repositório, com o próprio desenho; o documento do modelo relacional mora no repositório do banco; os RFCs e os ADRs moram neste repositório, cujo README indexa os outros três.

**Fundamento de negócio:** cada parte tem um ciclo de vida e um custo próprios. O cluster e o banco cobram por hora e são criados e destruídos em momentos diferentes; uma mudança na função de autenticação não deveria reconstruir o cluster, e uma mudança na aplicação não deveria tocar no banco. Separar por repositório separa também quem muda o quê, e quem lê o repositório do banco encontra só o banco.

**Fundamento técnico:** na aula ao vivo de apresentação do Tech Challenge da Fase 3, a divisão nos quatro repositórios é *"um requisito obrigatório"*, e é *"só separar em repositórios o que eles já fizeram"*, dito da turma: o repositório da aplicação continua, e o `infra/` da Fase 2, menos o banco em contêiner, é a matéria-prima do repositório do cluster. O contrato por SSM resolve a dependência entre repositórios sem que um conheça o estado do outro: o `terraform_remote_state` daria ao repositório que lê acesso ao estado inteiro do que escreve, e o estado guarda em texto puro os valores gerados, como as senhas do `random_password`; o parâmetro expõe só o valor nomeado. E a pipeline da aplicação, que não roda Terraform, lê o mesmo contrato com o `aws` CLI. Os parâmetros são do tipo `String` padrão, sem custo.

**Porquê:** quatro repositórios com dependência explícita e nomeada, em vez de quatro repositórios que precisam ser lidos juntos para se entender.

**Alternativas recusadas:**

- **Repositório novo para a aplicação:** perderia o histórico das duas fases e a continuidade que a live pede.
- **Um quinto repositório só de documentação:** a live aceita a documentação numa pasta do repositório, e um quinto repositório separaria a decisão do código que ela explica.
- **`terraform_remote_state`:** acopla o repositório que lê ao layout do estado do outro e lhe dá acesso aos segredos que o estado guarda.
- **Valores copiados à mão em variáveis:** mudam a cada subida, porque o ambiente é recriado, e ficariam errados na primeira.

**Consequência aceita:** a ordem de subida passa a ser obrigatória (ADR-032), porque o `plan` de quem lê falha se o parâmetro ainda não existe. O nome do parâmetro é o contrato: renomear um é mudança em dois repositórios.

---

## ADR-031: Cluster EKS e banco gerenciado RDS, em dois repositórios de Terraform

**Decisão:** a infraestrutura na AWS fica em dois repositórios de Terraform, cada um com o próprio estado no mesmo bucket S3, com a trava do próprio backend.

**O cluster, em `oficina-mecanica-infra-kubernetes`, continua o do ADR-028**, que este ADR substitui: região `us-east-1`; VPC com duas sub-redes públicas em duas zonas, sem a de ID `use1-az3`, com internet gateway e sem NAT; EKS 1.35 em suporte padrão, com acesso por access entry para o administrador e para a role da pipeline; dois nós `t3.medium` em número fixo; o `metrics-server` como complemento do cluster; e o namespace `oficina`. **Saem dele** o banco, a StorageClass, o driver de volumes EBS e o complemento de Pod Identity, que só existiam pelo volume do banco. **Entram** duas sub-redes privadas, sem rota para fora da VPC, onde o banco fica; o balanceador interno do ADR-036; o segredo de assinatura do JWT de funcionário, gerado na nuvem; e os parâmetros do contrato do ADR-030.

**O banco, em `oficina-mecanica-infra-banco`, é um Amazon RDS for PostgreSQL 18**, classe `db.t4g.micro`, 20 GiB em `gp3`, em uma zona, nas duas sub-redes privadas da VPC do cluster, sem endereço público. O security group dele aceita a porta 5432 só a partir do security group dos nós, por uma regra própria, e o repositório da autenticação acrescenta outra para a função. A senha do usuário mestre é gerada e guardada pelo próprio RDS no Secrets Manager. O mesmo `apply` gera, no Secrets Manager, a senha do papel `autenticacao`, só de leitura, que a função usa para consultar o cliente; o papel em si é criado pela migration da aplicação, que é a dona do schema. O schema continua sendo da aplicação, pelo Flyway, no boot, e a carga de demonstração continua sendo o Job da publicação.

**Fundamento de negócio:** o banco guarda o cliente, a Ordem de Serviço, o dinheiro do orçamento e o saldo do estoque. Operar banco, com cópia de segurança, atualização de versão e troca para outra zona quando uma cai, não é o negócio da oficina; num serviço gerenciado, cada uma dessas coisas é uma opção de configuração, e não um sistema a mais para manter. E o banco sai de dentro dos nós de computação, que passam a só rodar a aplicação.

**Fundamento técnico:**

- **O PostgreSQL continua**, pelo ADR-002, e a versão é a 18, que o RDS oferece desde a 18.1, na classe escolhida e em `gp3`. Pelo ADR-016, a major corrente.
- **`db.t4g.micro`, em uma zona.** É a menor classe que roda o PostgreSQL 18, com 2 vCPUs e 1 GiB, suficiente para a carga de demonstração e para as consultas de uma oficina de médio porte. A réplica de espera em outra zona é a variável `multi_az` do Terraform: desligada aqui, porque o ambiente é criado e destruído a cada uso e a réplica dobraria o custo por hora e o tempo de subida, e ligada por uma linha num ambiente que fica de pé.
- **Sub-redes privadas, sem NAT.** O banco não precisa sair da VPC: recebe conexões e não inicia nenhuma. Por isso as sub-redes dele não têm rota para fora, e o motivo de a Fase 2 recusar sub-rede privada, o custo do NAT, não se aplica. Sem endereço público e sem rota, o banco só é alcançável de dentro da VPC, e dentro dela só pelo security group dos nós e pelo da função.
- **A senha mestre nunca passa pelo Terraform.** Com `manage_master_user_password`, o RDS gera a senha e a guarda no Secrets Manager, e o estado do Terraform guarda só o ARN do segredo. A pipeline da aplicação lê a senha de lá na hora da publicação (ADR-032).
- **A conexão é cifrada.** O RDS exige TLS por padrão a partir do PostgreSQL 15, pelo parâmetro `rds.force_ssl`, e o driver JDBC e o `psql` negociam TLS sozinhos quando o servidor o exige.
- **O ambiente é descartável, e a configuração diz isso:** sem cópia de segurança automática, sem snapshot final, sem proteção contra exclusão e com as mudanças aplicadas na hora. Os dois segredos gerados pelo Terraform têm janela de recuperação zero, porque o nome deles é fixo, e um segredo apagado com a janela padrão fica 30 dias agendado para exclusão, bloqueando o nome no `apply` seguinte.
- **Autenticação do banco por IAM fica fora:** ela exige de 300 a 1000 MiB de memória a mais na instância, segundo a documentação do RDS, e a classe escolhida tem 1 GiB.

**Porquê:** a mesma stack de cluster da Fase 2, que funcionou e foi avaliada, sem o banco dentro dele; e um banco gerenciado no menor tamanho que serve, isolado na rede, com os controles de produção a uma variável de distância.

**Alternativas recusadas:**

- **Banco no cluster**, a decisão do ADR-028: o enunciado da Fase 3 pede banco gerenciado.
- **Multi-AZ ligado e réplica de leitura:** nenhum requisito da fase os pede, e o ambiente não fica de pé; o Multi-AZ fica como variável.
- **`db.t3.micro`:** a mesma memória, processador x86 e preço maior por hora.
- **PostgreSQL 17:** o ADR-016 pede a major corrente, e a 18 está disponível no RDS.
- **Sub-redes públicas para o banco:** sem endereço público ele já não seria alcançável de fora, mas a rota para a internet continuaria existindo sem servir a nada; a sub-rede privada sem NAT custa o mesmo e tira a rota.
- **Um repositório só para cluster e banco:** o enunciado pede os dois separados, e eles mudam por motivos diferentes.

**Consequência aceita:** o banco cobra cerca de US$ 0,02 por hora de pé e é destruído com o resto do ambiente, com os dados dele: nada sobrevive entre uma sessão e outra, e a primeira publicação da aplicação depois da subida o repovoa com a carga de demonstração. A subida e a descida do banco somam minutos ao ciclo do ambiente, medidos no README do repositório do banco. O banco só é alcançável de dentro da VPC, então quem quer consultá-lo à mão o faz por um Pod no cluster, como o README do banco mostra.

---

## ADR-032: A pipeline nos quatro repositórios: OIDC por ambiente, botões e publicação automática

**Decisão:** cada um dos quatro repositórios tem a própria pipeline no GitHub Actions, em runner hospedado pelo GitHub, e todas entram na AWS **por OIDC**, assumindo a mesma role `oficina-github-actions`. Este ADR substitui o ADR-029, e o que dele continua valendo está reafirmado abaixo.

**Nos três repositórios com Terraform**, o do cluster, o do banco e o da autenticação, dois workflows:

- **"CI"** (`ci.yml`): em todo pull request para `main` ou `homologacao`, a **conferência** do Terraform sem credencial e sem estado, com `init -backend=false`, `fmt -check` e `validate`, e, no da autenticação, antes dela, os testes e o pacote da função. Em todo push nessas duas branches, que é o merge de um pull request, a **publicação**: assume a role no ambiente da branch (ADR-037), pergunta à AWS se o pré-requisito existe e, se existe, roda o `plan` e aplica o plano salvo. Se não existe, escreve "Publicação pulada: o ambiente está derrubado." no resumo da execução e termina verde.
- **"Infraestrutura"** (`infra.yml`): só pelo botão, com a escolha entre `apply` e `destroy`, sobre o mesmo estado que o terminal usa.

**Na aplicação**, o **"CI/CD"** (`ci-cd.yml`) faz o build, os testes e a cobertura em todo push e pull request; em push na `main` ou na `homologacao`, publica a imagem no GitHub Container Registry e publica a aplicação no cluster, com o pré-requisito conferido da mesma forma: sem o cluster, sem o banco ou sem a autenticação, escreve que a publicação foi pulada e termina verde, e qualquer outro erro da consulta falha o job.

**O ambiente sobe numa ordem, e desce na inversa.** Sobe o cluster, pelo botão do repositório dele; depois o banco, pelo botão do dele; depois a autenticação e o API Gateway; e por último a aplicação, pelo botão ou por um merge. Desce a autenticação, depois o banco, depois o cluster. A ordem é a das dependências do contrato do ADR-030: quem lê um parâmetro sobe depois de quem o escreve.

**Fundamento de negócio:** cada mudança, em qualquer das quatro partes, chega ao ambiente pelo mesmo caminho, conferida antes. E o ambiente custa por hora, então ele só existe quando alguém o usa: criar e destruir é ação explícita de quem paga, e a pipeline sabe se comportar quando ele não existe.

**Fundamento técnico:**

- **O pré-requisito de cada repositório é o que ele lê do contrato.** O do cluster e o do banco é a rede, procurada pela etiqueta `Name=oficina` da VPC; o da autenticação é o listener do balanceador e o endereço do banco; o da aplicação é o cluster que o parâmetro `/oficina/cluster/nome` aponta, ativo, o parâmetro do endereço do banco e, desde a autenticação por CPF (ADR-033), o do endereço do gateway. Só a ausência do parâmetro ou do cluster pula a publicação; um erro de permissão ou de limite da AWS falha o job, para não passar por ambiente derrubado. Isso faz um merge no repositório do cluster atualizar o cluster de pé, mas nunca criá-lo do zero, porque sem a VPC a publicação pula; criar do zero é o botão. No banco, com a rede de pé, um merge cria ou atualiza o banco.
- **A publicação da aplicação monta os Secrets na hora.** O passo "Segredos do banco e da aplicação" lê do SSM os ARNs, do Secrets Manager a senha mestre do banco, a senha do papel `autenticacao` e os segredos do JWT de funcionário e do JWT de cliente, mascara todos no log e cria os Secrets `banco` e `oficina-app` no namespace. O endereço do banco entra no ConfigMap e no Job da carga, e o do gateway no ConfigMap, para o link do e-mail, numa cópia dos manifestos, como a imagem do commit já entrava. Nenhum segredo fica versionado nos manifestos, e nenhum valor muda de nome entre uma subida e outra.
- **O passo "Deploy do banco de dados" mostra o Flyway aplicando as migrations no RDS** e espera a carga de demonstração. O banco é provisionado pelo Terraform, no repositório do banco; a pipeline da aplicação é dona do schema e dos dados.
- **A política de confiança da role aceita oito assuntos**, um por repositório e por ambiente, no formato que o GitHub emite para os repositórios criados depois de 15/07/2026, com os IDs do dono e do repositório: `repo:<dono>@<id>/<repositório>@<id>:environment:<ambiente>`. Todo job que assume a role declara o ambiente da branch, e o ambiente só aceita a própria branch (ADR-037), então a cadeia é branch, ambiente, role. Um pull request não alcança a role por três caminhos independentes: o job de conferência não declara ambiente nem pede o token, o GitHub não entrega o token a pull request vindo de fork, e o ambiente recusa uma branch que não é a dele.
- **`AdministratorAccess`, como no ADR-029.** Os quatro repositórios criam rede, IAM, cluster, banco, função e gateway; uma política sob medida teria centenas de linhas e quebraria a cada recurso novo. O que restringe a role é quem pode assumi-la. Uma role por repositório repetiria a mesma política quatro vezes, com o mesmo alcance.
- **Publicação e provisionamento têm cada um a sua fila** (`concurrency`): dois deploys da aplicação não rodam juntos, nem dois `apply` no mesmo repositório.

**O que continua do ADR-029, reafirmado:** os manifestos em `/k8s`, aplicados com `kubectl`, com o Deployment sem `replicas`, pedido e limite de CPU e memória, as três sondas, a atualização gradual sem perder capacidade e a pausa de 10 segundos antes de desligar cada réplica; o HPA de 1 a 4 réplicas, só pela CPU, com alvo de 70%, e a conta que exclui a memória; a imagem com a tag do commit trocada numa cópia dos manifestos; o `kubectl` do job na versão do cluster, conferido por soma; o GitHub Container Registry com o token do job; e nenhum runner próprio. **O que muda nos manifestos:** o Service passa a `NodePort` fixo (ADR-036), e o Secret da aplicação sai do repositório, porque passa a ser criado pela publicação.

**Porquê:** quatro pipelines com o mesmo desenho, em que cada push conferido chega ao ambiente quando ele está de pé e termina verde quando não está, e em que criar e destruir continua sendo um botão.

**Alternativas recusadas:**

- **`apply` a cada push, com ou sem ambiente:** cada merge recriaria e deixaria de pé um cluster que cobra por hora.
- **Um workflow que orquestra os quatro repositórios:** exigiria um token com escrita entre repositórios, guardado em segredo, para disparar um a partir do outro; os botões na ordem fazem o mesmo sem credencial a mais.
- **Quatro roles, uma por repositório:** o mesmo alcance, com a configuração quatro vezes.
- **Secrets do Kubernetes criados pelo Terraform do cluster:** o Terraform do cluster não lê o banco, que sobe depois dele, e a senha mestre passaria pelo estado.

**Consequência aceita:** o ID da conta AWS aparece no log público das execuções, e a AWS não o classifica como segredo; os ARNs vêm de segredos do repositório e saem mascarados. As filas não se enxergam entre repositórios: disparar a publicação da aplicação com o "Infraestrutura" do cluster rodando é erro de quem dispara, e o README da aplicação diz isso. Um merge com o ambiente derrubado termina verde com a publicação pulada, então a execução mais recente de um workflow pode não ser uma publicação; por isso o README de cada repositório aponta a última execução que publicou com o ambiente de pé.

---

## ADR-033: O cliente se identifica pelo CPF, e o código de acompanhamento deixa de ser credencial

**Decisão:** o cliente da oficina se identifica pelo **CPF**, ou pelo CNPJ quando é pessoa jurídica, na rota `POST /autenticacao` do API Gateway, atendida pela função serverless do ADR-035, e recebe um JWT de cliente (ADR-034). **As três rotas do cliente**, a consulta do acompanhamento, a aprovação e a recusa do orçamento, passam a exigir esse token, conferido duas vezes: no gateway, pelo autorizador, antes de a chamada chegar à aplicação; e na aplicação, que confere a assinatura de novo e exige que a Ordem de Serviço do código seja do cliente do token. **O código de acompanhamento continua sendo o identificador da OS** na URL e no link do e-mail, mas deixa de ser credencial: sem o token do titular, ele não abre nada. Uma OS de outro cliente responde o mesmo 404 de um código que não existe, e a resposta nunca distingue "não existe" de "não é seu". A página de resposta ao orçamento, `acompanhamento.html`, continua pública, porque é um arquivo estático sem dado nenhum: ela pede o CPF, obtém o token na mesma origem, pelo gateway, guarda-o só na memória da aba e o envia nas três chamadas. O link do e-mail passa a apontar para a página servida pelo gateway. Este ADR substitui o ADR-007.

**Fundamento de negócio:** a consulta mostra o orçamento, com os valores, e a aprovação libera peças e mão de obra. Com o código como credencial, qualquer pessoa que recebesse o link do e-mail encaminhado podia aprovar o serviço no lugar do dono do carro. Agora só o titular da OS vê e responde, e o cliente continua sem conta nem senha: o CPF que ele já deu no balcão é a identificação.

**Fundamento técnico:**

- **"Rotas sensíveis" é leitura, e a leitura é esta:** o enunciado pede autenticação por CPF para acessar as rotas sensíveis da aplicação e não as enumera. As sensíveis são as que o cliente alcança, porque eram as que qualquer portador do link acionava. As 36 rotas de funcionário já exigiam o JWT de funcionário, e nenhuma fonte manda o cliente operá-las.
- **O gateway barra antes, e a aplicação confere de novo.** A disciplina de API Gateway apresenta a autenticação na borda como o controle que impede a chamada não autorizada de chegar ao serviço. A aplicação valida de novo porque precisa do `sub` do token para saber de quem é a OS, e porque o acesso do operador pelo `port-forward` não passa pelo gateway.
- **O 404 uniforme continua, agora para "não é seu".** A titularidade é conferida na mesma busca que encontra a OS pelo código, inclusive na versão com trava da aprovação, então a OS de outro cliente cai no mesmo `AcompanhamentoNaoEncontradoException` do código inexistente, com o mesmo corpo.
- **O CNPJ é aceito**, com o dígito verificador de CNPJ, porque o cadastro aceita pessoa física e jurídica (ADR-006) e dois clientes da carga de demonstração são empresas. Recusá-los seria uma regra que nenhuma fonte pede, e tiraria deles o acesso que a Fase 2 dava.
- **O cliente inativo não recebe token** (`403` na função). O que ele já tinha recebido vale até expirar, em 60 minutos.

**O alcance sobre três ADRs que continuam vigentes:** o ADR-022 continua, e a aprovação e a recusa seguem sendo comandos; o que muda é quem pode chamá-los. O ADR-026 continua, e a página de resposta e o aviso por e-mail seguem como estão; o que muda é que a página pede o CPF antes de mostrar o orçamento. O ADR-025 continua: o controller entrega ao caso de uso o documento do token, e é o caso de uso que confere a titularidade, pela porta `Clientes`, sem framework no anel da aplicação.

**O que continua do ADR-007, que este substitui:** o código de acompanhamento como identificador opaco de 128 bits, comparado por igualdade exata, com 404 uniforme; o poder de aprovar e de reprovar expirando pela máquina de estados, porque só existe com a OS em Aguardando aprovação; e a caixa de e-mail do ambiente local, sem provedor externo nem credencial.

**Porquê:** é a autenticação que o enunciado pede, na borda e no lugar que conhece a OS, sem tirar do cliente a simplicidade do link do e-mail.

**Alternativas recusadas:**

- **Manter a página e as rotas sem CPF:** deixaria a autenticação por CPF sem nenhuma rota para proteger.
- **Só no gateway:** a aplicação confiaria num cabeçalho e ficaria aberta pelo `port-forward`, e não saberia de quem é a OS.
- **Só na aplicação:** o gateway viraria um roteador, sem o controle de borda que a disciplina ensina.
- **O token na URL do e-mail:** um link encaminhado voltaria a ser credencial.
- **403 para a OS de outro cliente:** mais informativo, e por isso mesmo diria a quem tenta códigos que a OS existe.

**Consequência aceita:** o link do e-mail sozinho não abre mais o orçamento. Recarregar a página pede o CPF de novo, porque o token não é gravado no navegador. **No ambiente local, pelo `docker compose`, a página não consegue identificar o cliente**, porque a função de autenticação e o gateway só existem na nuvem: a página diz isso, o fluxo do cliente vai até `AGUARDANDO_APROVACAO` pelas rotas de funcionário, e a aprovação pelo cliente se demonstra no ambiente na nuvem. Um emissor de token local seria superfície nova sem item que a peça.

---

## ADR-034: Dois emissores de JWT, cada um com o próprio segredo

**Decisão:** a aplicação aceita tokens de **dois emissores**, cada um conferido com o próprio segredo. O de funcionário continua sendo emitido pela própria aplicação, no login, com `iss` igual a `oficina-mecanica-api`. O de cliente é emitido pela função de autenticação, com `iss` igual a `oficina-mecanica-autenticacao`, `sub` igual ao documento, `perfil` igual a `CLIENTE` e validade de 60 minutos, assinado com um segredo que o repositório da autenticação gera e guarda no Secrets Manager. A aplicação lê o `iss` do token, escolhe o decodificador daquele emissor (`JwtIssuerAuthenticationManagerResolver`, do Spring Security), e cada decodificador confere a assinatura HS256 com o segredo dele, o emissor e a validade. O claim `perfil` vira a autoridade do token: as rotas do cliente exigem o perfil `CLIENTE`, e todas as outras exigem um token autenticado que **não** seja de cliente. Token de perfil sem acesso responde `403` com o corpo de erro da API, `ACESSO_NEGADO`. A Autenticação continua sendo um subdomínio Genérico, como o ADR-009 decidiu; este ADR o substitui porque ele declarava um perfil só e um token só.

**Fundamento de negócio:** funcionário e cliente são públicos diferentes, com acessos diferentes. O cliente vê e responde a própria OS; o funcionário opera a oficina. Um token não pode abrir a porta do outro.

**Fundamento técnico:**

- **Um segredo por emissor.** Com um segredo só, quem tivesse o da função poderia assinar um token de funcionário, e a função roda fora do cluster, em outro repositório, com outra role. Separados, e com cada decodificador conferindo também o perfil (o do cliente só aceita `CLIENTE`; o da aplicação recusa `CLIENTE` e o token sem perfil), o segredo da função só assina tokens que abrem as três rotas do cliente, e o da aplicação continua sem sair dela.
- **O emissor escolhe o decodificador, e o decodificador confere o emissor.** Um token assinado com o segredo do cliente mas declarando o emissor da aplicação vai para o decodificador da aplicação e falha na assinatura; o contrário também. Os testes de integração cobrem os dois casos, o token sem assinatura válida e o de perfil trocado, nos dois emissores.
- **O gateway guarda a resposta do autorizador por até 300 segundos** para o mesmo cabeçalho `Authorization`, e a aplicação confere assinatura, emissor, perfil e validade a cada chamada. Um token que vence nesse intervalo passa pelo gateway e é recusado pela aplicação com `401`, passada a tolerância de relógio padrão do Spring Security, de 60 segundos.
- **HS256, como o JWT de funcionário já era.** O autorizador JWT nativo do HTTP API aceita só algoritmos RSA e exige um endereço de chaves públicas do emissor, o que obrigaria a função a publicar chaves e a aplicação a validar outro esquema. O autorizador por função (ADR-035) confere HS256 com o mesmo segredo.
- **O perfil como autoridade** é o que o Spring Security já sabe ler (`JwtGrantedAuthoritiesConverter`, com o claim `perfil` e o prefixo `PERFIL_`), sem código de autorização espalhado pelos controllers.

**Porquê:** dois públicos, duas chaves, e uma regra de acesso por perfil que cabe na configuração de segurança.

**Alternativas recusadas:**

- **Um segredo compartilhado:** a função poderia forjar o token de funcionário.
- **RSA com chaves públicas publicadas:** um serviço a mais para a função, e um segundo esquema de validação na aplicação.
- **Amazon Cognito:** emitiria o token no lugar da função, e a função de autenticação que o enunciado pede deixaria de emitir o token.

**Consequência aceita:** são dois segredos a guardar e a trocar. O do cliente chega à aplicação pela publicação, lido do Secrets Manager (ADR-032), e no ambiente local fica um valor fixo de avaliação, público como o do JWT de funcionário.

---

## ADR-035: A função de autenticação em Java, na AWS Lambda

**Decisão:** a autenticação do cliente é uma **função na AWS Lambda em Java 25**, no runtime `java25`, num repositório próprio, `oficina-mecanica-autenticacao`, empacotada pelo Maven num jar com as dependências, com 2048 MB e **SnapStart** sobre a versão publicada, invocada pelo gateway por um alias. O mesmo pacote tem duas entradas: a função de autenticação, que atende `POST /autenticacao`, e o autorizador do gateway, que confere o token nas rotas do cliente. **A função lê o banco**: consulta `select ativo from cliente where documento = ?` com o papel `autenticacao`, que só tem `SELECT` na tabela `cliente`, com conexão cifrada, e roda dentro da VPC, nas sub-redes privadas, ao lado do banco. As senhas, a do papel e a do segredo do token, vêm do Secrets Manager, lidas na primeira chamada e guardadas na instância, por um endpoint de VPC, porque uma função dentro da VPC não tem saída para a internet. O autorizador roda fora da VPC, porque só confere assinatura. Cada chamada grava uma linha JSON com o `requestId` do gateway e o documento mascarado. **O aviso por e-mail continua na aplicação.**

**Fundamento de negócio:** a autenticação do cliente é chamada poucas vezes, quando ele abre o link do orçamento. Uma função cobra por chamada e não ocupa os nós do cluster, que ficam para a aplicação.

**Fundamento técnico:**

- **Java, a linguagem da solução (ADR-001).** A disciplina de serverless demonstra funções em Java, e uma segunda linguagem num repositório da oficina não traria nada que o requisito peça.
- **Pacote zip, e não imagem de contêiner:** a aula desaconselha a imagem para funções, porque *"gasta mais memória, mais vCPU"* para o mesmo trabalho.
- **SnapStart contra a partida a frio do Java.** A Lambda restaura a função de um retrato tirado depois da inicialização, sem custo adicional para Java. Por isso nada que precise ser único por instância nasce na inicialização: a conexão com o banco abre a cada chamada, e os segredos são lidos na primeira chamada, e não no retrato.
- **2048 MB, medido.** A CPU da Lambda cresce com a memória, e a primeira chamada de cada ambiente restaurado paga o carregamento do SDK da AWS e a abertura do TLS. O gateway HTTP API espera o autorizador por 10 segundos, limite que não se aumenta (docs.aws.amazon.com, http-api-quotas). Medido na nuvem: com 512 MB, essa primeira chamada levou 10,9 s no autorizador, e o gateway respondeu 500; com 2048 MB, 3,0 s no autorizador e 4,0 s na autenticação, e as seguintes, milissegundos. O custo por GB-s continua em centavos por sessão de uso.
- **Pela letra do enunciado, a função consulta a base de dados**, e não a API da aplicação: chamar a aplicação desviaria da letra e faria a autenticação depender de a aplicação estar de pé. O papel só de leitura limita o que a função pode fazer no banco ao que ela precisa.
- **O documento é validado antes de qualquer consulta**, com o mesmo algoritmo do `Documento` da aplicação, copiado, porque os dois repositórios não compartilham biblioteca.
- **O endpoint de VPC do Secrets Manager**, numa sub-rede privada, com DNS privado, é o caminho da função até os segredos sem NAT.

**Porquê:** a menor peça que faz o que o enunciado pede, na linguagem da solução, perto do banco que ela lê.

**Alternativas recusadas:**

- **Node ou Python:** partida a frio menor, mas uma segunda linguagem na solução.
- **Imagem de contêiner na Lambda:** mais memória e mais CPU, pela aula.
- **AWS SAM:** gera CloudFormation, e o enunciado pede Terraform.
- **A função chamar a API da aplicação:** desvia da letra e cria dependência entre as duas.
- **Autenticação do banco por IAM:** exige de 300 a 1000 MiB a mais de memória na instância (ADR-031).
- **RDS Proxy:** cobra pela CPU da instância, com mínimo de duas, para uma função chamada poucas vezes por sessão.
- **Uma segunda função para os avisos por e-mail:** o enunciado fala em serverless para notificações no desafio, mas os requisitos obrigatórios pedem a função só para a autenticação. O aviso é atômico com a transição de status (ADR-023), e tirá-lo da aplicação quebraria essa atomicidade ou exigiria uma fila.

**Consequência aceita:** a função dentro da VPC deixa interfaces de rede que a AWS libera de alguns minutos a mais de vinte depois de a função sair, e a destruição do repositório espera por elas; o tempo medido está no README dele. A primeira chamada depois de uma publicação restaura o retrato e é mais lenta que as seguintes.

---

## ADR-036: A borda na AWS: API Gateway HTTP API, VPC Link e balanceador interno

**Decisão:** a entrada da solução na nuvem é um **Amazon API Gateway do tipo HTTP API**. Ele encaminha as rotas da aplicação, por um **VPC Link**, a um **Application Load Balancer interno**, que encaminha para a porta `30080` dos nós do EKS, por um target group do tipo `instance`; nessa porta responde o Service `oficina-app`, do tipo `NodePort` fixo. O gateway acrescenta a cada requisição o cabeçalho `X-Request-Id`, com o id que ele mesmo atribui à requisição. O balanceador, o target group, o listener e a regra que abre a porta `30080` nos nós só para o balanceador nascem no Terraform do cluster; o gateway, o VPC Link e as rotas nascem no Terraform da autenticação, que lê o listener e o security group do balanceador pelo contrato do ADR-030. O acesso de quem opera o cluster continua por `kubectl port-forward`.

**Fundamento de negócio:** na Fase 3 o cliente da oficina se autentica pelo CPF para acompanhar e aprovar o orçamento, e isso pede uma porta de entrada única, que controla quem passa antes de a requisição chegar à aplicação. Atrás dessa porta, nada da aplicação fica exposto.

**Fundamento técnico:**

- **É a arquitetura da Aula 4 de Desenvolvimento Serverless**, de conexão com outros serviços: um HTTP API com integração privada por VPC Link até um balanceador interno, com o EKS no lugar do ECS da aula.
- **HTTP API, e não REST API.** O HTTP API custa US$ 1,00 por milhão de chamadas, contra US$ 3,50 do REST API, e oferece o que a solução usa: integração privada com ALB, autorizador por função e log de acesso. O que só o REST API tem, como plano de uso, chave de API e cache, nenhum requisito pede.
- **Balanceador interno e target group `instance` na `NodePort`.** O ALB não tem endereço público, e o único caminho até ele é o VPC Link. O target group aponta para os nós pelo Auto Scaling Group do node group, e confere a saúde pela sonda de prontidão da aplicação, `/actuator/health/readiness`, que é pública. Com a política de tráfego padrão do Service, qualquer nó responde na porta e encaminha a uma réplica pronta.
- **A porta `30080` só aceita o balanceador.** A regra de entrada no security group dos nós referencia o security group do balanceador, e nenhuma outra origem; os nós continuam sem porta aberta para a internet, que foi o motivo de o ADR-029 recusar o `NodePort`.
- **Tudo no Terraform, nada criado por controlador dentro do cluster.** O balanceador criado pelo controlador da AWS a partir de um Service `LoadBalancer` ou de um Ingress fica fora do estado do Terraform, sobrevive ao `destroy` e impede a VPC de ser apagada, que é o resto mais comum depois da destruição (ADR-028).

**Porquê:** uma porta de entrada gerenciada, que a autenticação do cliente usa, na frente de uma aplicação que continua sem nenhuma porta pública.

**Alternativas recusadas:**

- **REST API:** 3,5 vezes o preço por chamada, por recursos que nenhum requisito pede.
- **Kong ou outro gateway dentro do cluster:** um segundo sistema a instalar e operar dentro dos dois nós, para o papel que o serviço gerenciado cumpre.
- **Network Load Balancer:** a aula usa o ALB, e o ALB confere a saúde pela sonda HTTP da aplicação.
- **Service `LoadBalancer` ou Ingress com o controlador da AWS:** o balanceador nasceria fora do Terraform.

**Consequência aceita:** o endereço do gateway muda a cada subida do ambiente, então ele sai no resumo da execução do `apply` da autenticação e no parâmetro `/oficina/gateway/url`, e não fica escrito em lugar nenhum. O balanceador cobra cerca de US$ 0,02 por hora de pé. Quem opera o cluster sem passar pelo gateway continua usando `port-forward`, com a credencial do cluster.

---

## ADR-037: Branches e ambientes: homologação e produção, por pull request

**Decisão:** os quatro repositórios têm duas branches permanentes, **`homologacao` e `main`**, e **toda mudança entra por pull request**: primeiro numa branch de trabalho para a `homologacao`, depois da `homologacao` para a `main`. As duas branches são protegidas pela mesma regra, sem exceção para o administrador: ninguém faz commit direto nelas, o pull request é obrigatório, a conferência da pipeline precisa passar antes do merge, e a aprovação de outra pessoa não é exigida. O merge é por commit de merge, nas duas passagens. Cada repositório tem dois **ambientes do GitHub**: `homologacao`, que só aceita a branch `homologacao`, e `producao`, que só aceita a `main`; todo job que publica declara o ambiente da própria branch. **Os dois ambientes publicam no mesmo ambiente físico na AWS**, um cluster e um banco, criado e destruído a cada sessão de uso.

**Fundamento de negócio:** a mudança é provada no ambiente real antes de chegar à branch que representa produção. O que está na `main` foi publicado e conferido antes, na `homologacao`.

**Fundamento técnico:**

- **É o que o enunciado pede:** a `main` protegida, sem commit direto, o pull request obrigatório para o merge, e o deploy automático das branches de homologação e de produção. O deploy automático das duas é o do ADR-032: o merge em qualquer uma delas publica, com o ambiente de pé.
- **Um ambiente físico só.** Na aula ao vivo de apresentação do Tech Challenge, o professor diz que pedia *"pelo menos dois ambientes"*, *"mas você pode fazer um ambiente só"*. Dois ambientes completos dobrariam o que sobe e desce a cada sessão, e o custo por hora. Os dois ambientes do GitHub separam o que importa sem dobrar a nuvem: a branch que publicou, a trilha de cada publicação na aba de ambientes do repositório e o assunto do token OIDC, que a política de confiança da role confere (ADR-032).
- **Sem aprovação obrigatória.** Os repositórios têm um desenvolvedor só, e o GitHub não deixa o autor aprovar o próprio pull request; exigir aprovação travaria todo merge. O que impede a mudança sem conferência é a conferência da pipeline como condição do merge.
- **Sem exceção para o administrador.** Sem a opção que proíbe passar por cima da regra, ela não valeria para o dono do repositório, que é quem faz todos os merges.
- **Commit de merge, e não squash.** O squash apagaria os commits de cada parte da mudança, e a segunda passagem, da `homologacao` para a `main`, entraria em conflito com a primeira.

**Porquê:** a letra do enunciado, com a nuvem que a live aceita: duas branches de deploy automático e um ambiente que só existe enquanto é usado.

**Alternativas recusadas:**

- **Dois clusters e dois bancos:** o dobro do custo e do tempo de subida, para um ambiente que não fica de pé.
- **Um namespace de homologação no mesmo cluster, com o mesmo banco:** o Flyway das duas aplicações disputaria um schema só.
- **Squash:** pelo motivo acima.

**Consequência aceita:** a `homologacao` e a `main` publicam a mesma infraestrutura, então a segunda publicação de uma mudança, a da `main`, encontra o ambiente já atualizado pela primeira, e o `apply` dela não muda nada. A conferência como condição de merge só pode ser marcada depois de rodar uma vez, porque o GitHub só oferece uma conferência que já rodou no repositório.

---

## ADR-038: Observabilidade: agente na aplicação, chart no cluster, AWS por consulta, e o painel e os alertas como código

**Decisão:** a observabilidade usa o **New Relic**, no plano gratuito, escolhido no RFC-004. A **aplicação** leva o agente Java 9.6.0 na imagem, desligado por padrão e ligado só pelo Deployment da nuvem, com a chave de licença do Secret `observabilidade`. Ela escreve os **logs em JSON** no formato ECS do Spring Boot, uma linha por requisição com o `requisicao_id` que o API Gateway envia no `X-Request-Id`, e manda ao agente dois sinais por portas da camada de casos de uso: o **evento `TransicaoDeStatus`**, depois do commit de cada mudança de status, com o status que a OS deixou (`status`), o destino (`para`), o tempo que ela ficou no status deixado (`duracao_segundos`) e a OS (`ordem_servico_id`); e a **falha inesperada**, com a exceção original. O **cluster** recebe o chart `nri-bundle` 9.0.5 do fornecedor pelo `helm_release` do Terraform, só com a coleta do kubelet e do kube-state-metrics. A **função e o banco** entram pela consulta do New Relic à AWS a cada 5 minutos, por uma role só de leitura. O **dashboard "Oficina"**, a **política de alertas "Oficina"**, com duas condições, e o **e-mail** de cada incidente são recursos do provider `newrelic` no Terraform do cluster, que nascem e morrem com ele.

**Fundamento de negócio:** a oficina precisa saber quando uma ordem de serviço deixa de andar, quanto tempo cada etapa leva e se o sistema está no ar. A falha que mais custa é a transição que não acontece: pelo ADR-026, a OS não muda de status sem o e-mail ao cliente, então um serviço de e-mail fora do ar para a oficina inteira. É essa falha que o alerta precisa pegar.

**Fundamento técnico:**

- **O agente vai na imagem e fica desligado por padrão.** O Maven baixa o agente na mesma versão da API dele, com o checksum conferido, e a imagem sobe com `NEW_RELIC_AGENT_ENABLED=false`: o compose e quem roda a imagem sem chave não dependem do New Relic. O Deployment liga o agente e lê a chave do Secret que o Terraform do cluster cria.
- **Erro do cliente não é falha.** O agente ignora por padrão só o 404, então o 409 de uma transição fora de ordem ou o 401 de uma chamada sem token abririam incidente. O Deployment declara `400-499` como ignorados, e só o 5xx conta como erro.
- **A falha chega ao agente com a exceção original.** O tratador global responde 500 sem relançar a exceção, e o agente veria só o código de status. Por isso o tratador notifica a falha pela porta `RegistroDeFalhas`, e o painel separa banco de e-mail pela classe do erro.
- **O evento de negócio sai depois do commit.** O adaptador da porta `RegistroDeTelemetria` registra o envio para depois do commit da transação do caso de uso: uma transição desfeita, pelo e-mail que caiu ou pela reserva de peça que falhou, não vira dado no dashboard.
- **A API do agente só existe na infraestrutura.** O domínio, os casos de uso e a borda REST falam com as duas portas, e uma regra do ArchUnit reprova o build se qualquer classe fora da infraestrutura depender do pacote do agente.
- **Uma linha de log por requisição, em JSON.** O filtro de correlação substitui o log de acesso em texto do Tomcat: põe o `requisicao_id` no contexto de log e na transação do agente, e escreve método, caminho, status e duração. As sondas de saúde ficam fora, porque o Kubernetes as chama a cada poucos segundos. O identificador recebido só é aceito no formato do gateway, para nenhum texto ser injetado no log; fora dele, a aplicação gera um. O agente encaminha os logs com o `trace.id`, o `span.id` e o contexto de log.
- **Um identificador atravessa o gateway, a função e a aplicação.** O gateway sobrescreve o `X-Request-Id` com o `$context.requestId` dele, o mesmo que aparece no log de acesso do gateway e no log da função (ADR-035), e a aplicação o leva aos logs e à transação.
- **O nome de cada transação é o da rota.** O agente nomeia a transação pelas anotações do controller, como `WebTransaction/SpringController/ordens-servico/{id}/diagnostico/inicio (POST)`, então a latência sai por rota, e não por identificador. A nomeação das sondas do actuator vem desligada no agente, e o Deployment a liga, para as sondas terem nome próprio.
- **O Helm entra só para o chart do fornecedor.** O `helm_release` é o caminho de instalação que o New Relic suporta, e o manifesto que o `helm template` produz é o que a documentação dele chama de não suportado. A aplicação continua em manifestos YAML aplicados com `kubectl` (ADR-032). Do chart, só o kubelet e o kube-state-metrics, que o consumo de CPU e de memória pede; o injetor de metadados, ligado por padrão, sai, e o coletor do plano de controle também, porque ele só agenda em nós de plano de controle, e o do EKS é da AWS.
- **A AWS por consulta, e não por stream.** A consulta a cada 5 minutos não exige Firehose nem bucket, e basta para a função e o banco. A role tem `ReadOnlyAccess`, confia só na conta AWS do New Relic, e exige como external ID o número da conta New Relic. O gateway é do tipo HTTP API, que a integração por consulta não cobre: as métricas e o log de acesso dele ficam no CloudWatch. Os logs das duas funções também: a de autenticação roda na VPC sem saída para a internet, e a extensão do New Relic não alcançaria o fornecedor; o autorizador roda fora da VPC (ADR-035) e fica no mesmo lugar, para os logs das duas entradas do mesmo pacote não se dividirem entre duas ferramentas.
- **A chave de licença é a exceção declarada ao contrato do ADR-030.** O Terraform do cluster cria o Secret `observabilidade`, que o ADR-032 recusa para os segredos do banco. Os dois motivos daquela recusa não valem para esta chave: ela é da conta New Relic e existe antes de qualquer subida, sem depender do banco, e já passa pelo estado do cluster, que a entrega ao chart, então o Secret não a expõe em lugar novo.
- **O painel e os alertas nascem e morrem com o cluster.** As duas condições saem antes dos nós no `destroy`, então descer o ambiente não abre incidente de perda de sinal; e a perda de sinal só começa a contar depois do primeiro dado, então subir o cluster antes da aplicação também não abre.
- **O alerta de falha no processamento de OS** é uma condição NRQL sobre `TransactionError` das rotas de ordem de serviço e das rotas do cliente, crítica acima de zero. Ela agrega por temporizador, que a documentação do New Relic indica para sinais esparsos como contagem de erro, com janela de 60 segundos, e fecha o incidente sozinha quando o sinal expira, depois de cinco minutos sem erro novo, o que deu cerca de seis minutos depois do último erro na medição. Dispara de verdade com o serviço de e-mail derrubado e uma transição pedida.
- **O uptime** é o percentual de respostas 200 das sondas de saúde, ao lado dos Pods prontos, com uma condição de perda de sinal quando a aplicação para de responder por três minutos.
- **O e-mail é o canal, e a recomendação da aula fica declarada.** A Aula 5 de Monitoramento e Acesso recomenda Slack ou Teams por equipe, PagerDuty ou SMS para emergência, e o e-mail para informação. Aqui há um integrante só e nenhum workspace, e o destino é um recurso: trocar de canal é trocar o destino, sem tocar nas condições.
- **O tempo médio por status** usa a média do ADR-008, por OS e com os segmentos somados, que ele define para o tempo em execução, e a leitura dos três tempos é deste ADR: Diagnóstico é o tempo em `EM_DIAGNOSTICO`, Execução o tempo em `EM_EXECUCAO` e Finalização o tempo entre `FINALIZADA` e `ENTREGUE`. **Os erros nas integrações** são os das três que o sistema chama: o banco, o e-mail e as funções da autenticação. O gateway é a entrada, e não uma integração chamada. Das funções, o painel mostra o erro como a AWS o conta, a invocação que termina em exceção ou em tempo esgotado. A função de autenticação trata a falha de banco ou de segredo e responde 500 com `ERRO_INTERNO`, a resposta que o README da autenticação promete; essa falha fica no log da função, no CloudWatch, com o `requestId` do gateway, e não na série. Relançar a exceção trocaria essa resposta pela resposta genérica do gateway.

**Porquê:** uma ferramenta só, sem custo, fora do cluster efêmero, com a regra de negócio medida onde ela acontece e o fornecedor isolado atrás de duas portas.

**Alternativas recusadas:**

- **Micrometer com o registro do New Relic:** o Spring Boot ainda o documenta, mas a documentação atual do New Relic aponta para a ponte do OpenTelemetry, e a API do agente já está na aplicação.
- **O agente Java do OpenTelemetry:** seria um segundo agente na mesma JVM.
- **CloudWatch Metric Streams:** cobra por atualização de métrica e exige Firehose e bucket.
- **A extensão do New Relic nas funções:** a de autenticação não tem saída para a internet, e só o autorizador a usaria.
- **O coletor de logs do chart (Fluent Bit):** os logs chegariam em dobro, pelo agente e pelo coletor.
- **W3C `traceparent` de ponta a ponta:** o cliente não o envia e o gateway não o cria.

**Consequência aceita:** o dashboard e as condições são recriados a cada subida, e o endereço do dashboard muda a cada vez. Os eventos de negócio só existem para as transições feitas nas sessões, e o New Relic os guarda por 8 dias: não se fabrica histórico.
