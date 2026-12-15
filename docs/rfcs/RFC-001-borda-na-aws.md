# RFC-001: A borda na AWS, com API Gateway e balanceador interno

| | |
|---|---|
| **Data** | 08/11/2026 |
| **Status** | Encerrada - Aprovada. Originou o ADR-036 e a parte do ADR-031 que leva o balanceador para o repositório do cluster |

## Resumo

Pôr um API Gateway gerenciado da AWS na frente da aplicação, como a única entrada pública da solução, alcançando o cluster EKS por um VPC Link e um balanceador interno, sem abrir nenhuma porta dos nós para a internet.

## Problema

Na Fase 2 a aplicação não tinha entrada pública: o acesso era por `kubectl port-forward`, com a credencial do cluster (ADR-029). A Fase 3 pede um API Gateway para controle e roteamento, e uma autenticação do cliente pelo CPF que precisa barrar a requisição antes de ela chegar à aplicação. O cliente da oficina não tem credencial do cluster, então a solução precisa de um endereço público, e precisa dele sem expor os nós nem criar recurso fora do Terraform, que foi o motivo de a Fase 2 recusar o Service `LoadBalancer`.

## Proposta técnica

```
cliente ──> API Gateway (HTTP API) ──> VPC Link ──> ALB interno ──> nós do EKS :30080 ──> Service oficina-app ──> réplicas
                  │
                  └── POST /autenticacao ──> função de autenticação
```

- **API Gateway do tipo HTTP API**, com o estágio `$default`. As rotas da aplicação vão por integração privada; a rota de autenticação vai para a função, e as rotas do cliente passam pelo autorizador da função antes de seguir.
- **VPC Link** do gateway para dentro da VPC do cluster, e um **Application Load Balancer interno**, sem endereço público, com listener HTTP na porta 80.
- **Target group do tipo `instance`** na porta `30080`, ligado ao Auto Scaling Group do node group, com a saúde conferida pela sonda de prontidão da aplicação.
- **O Service `oficina-app` passa a `NodePort` fixo `30080`**, e o security group dos nós abre essa porta só para o security group do balanceador.
- **Onde cada peça nasce:** o balanceador e a regra da porta no Terraform do cluster, que já é dono da rede e dos nós; o gateway, o VPC Link e as rotas no Terraform da autenticação, que lê o listener e o security group do balanceador pelos parâmetros do SSM.
- **O gateway acrescenta o cabeçalho `X-Request-Id`** com o id da requisição, para a correlação dos logs entre gateway, função e aplicação.

É a arquitetura da Aula 4 de Desenvolvimento Serverless, de conexão com outros serviços e API Gateway, com o EKS no lugar do ECS.

## Impacto esperado

- **Ganho:** uma entrada pública única e gerenciada, com autenticação na borda, e a aplicação continua sem porta aberta para a internet.
- **Custo:** o balanceador, cerca de US$ 0,02 por hora de pé; o gateway, US$ 1,00 por milhão de chamadas.
- **Operação:** o endereço do gateway muda a cada subida do ambiente, então ele sai no resumo da execução e num parâmetro do SSM, e não fica escrito em documento. O VPC Link leva alguns minutos para ficar disponível, e a subida do ambiente absorve isso.
- **Risco:** o balanceador marcar os nós como não saudáveis, por security group ou por sonda. A regra de entrada referencia o security group do balanceador, e a sonda de prontidão é pública na aplicação.

## Alternativas consideradas

- **REST API do API Gateway:** 3,5 vezes o preço por chamada, por plano de uso, chave de API e cache, que nenhum requisito pede.
- **Kong ou outro gateway dentro do cluster:** um segundo sistema a instalar e operar nos dois nós, para o papel que o serviço gerenciado cumpre.
- **Network Load Balancer:** a aula usa o ALB, e o ALB confere a saúde pela sonda HTTP.
- **Service `LoadBalancer` ou Ingress com o controlador da AWS:** o balanceador nasceria fora do Terraform e sobreviveria ao `destroy`.
- **Integração direta do gateway com os nós, sem balanceador:** o HTTP API só faz integração privada com ALB, NLB ou Cloud Map.

## Pontos em aberto

Nenhum. Os tempos de subida e de descida do balanceador e do VPC Link são medidos e ficam nos READMEs dos repositórios que os criam.
