# RFC-004: Observabilidade com o New Relic, do cluster à regra de negócio

| | |
|---|---|
| **Data** | 08/11/2026 |
| **Status** | Encerrada - Aprovada. Originou o ADR-038 |

## Resumo

Monitorar a aplicação, o cluster, a função de autenticação e o banco numa ferramenta só, o New Relic no plano gratuito: o agente Java vai na imagem da aplicação, o chart do fornecedor vai no cluster, a AWS entra por consulta periódica, e o dashboard e os alertas são código no Terraform do cluster.

## Problema

O enunciado pede integração com uma ferramenta como Datadog ou New Relic, a latência das APIs, o consumo de CPU e memória do Kubernetes, os healthchecks e o uptime, alertas para falhas no processamento de ordens de serviço, logs estruturados em JSON com correlação entre requisições, e um dashboard com o volume diário de OS, o tempo médio por status e os erros nas integrações. O ambiente sobe e desce a cada sessão para não gerar custo: o que morar dentro do cluster nasce vazio a cada subida. As aulas ensinam três caminhos, o Datadog, o New Relic e uma pilha aberta, e a escolha precisa caber num custo zero durante as semanas da construção e da avaliação.

## Proposta técnica

```
aplicação (agente Java) ───────────────┐
cluster (nri-bundle: kubelet e KSM) ────┼──> New Relic ──> dashboard "Oficina"
função e banco (consulta a cada 5 min) ─┘          └──> política "Oficina" ──> e-mail
```

- **Na aplicação**, o agente Java na imagem, ligado só no Deployment da nuvem, com a chave de licença lida de um Secret. Ele mede as transações, encaminha os logs com o trace e recebe dois sinais da aplicação: a falha inesperada, com a exceção original, e o evento de negócio `TransicaoDeStatus`, a cada mudança de status de uma OS.
- **Os logs** saem em JSON, no formato ECS do Spring Boot, com o identificador que o API Gateway dá a cada requisição.
- **No cluster**, o chart `nri-bundle` do fornecedor, só com a coleta do kubelet e do kube-state-metrics, instalado pelo Terraform do cluster.
- **Na AWS**, a função e o banco entram pela consulta periódica do New Relic, a cada 5 minutos, por uma role só de leitura.
- **O dashboard e os alertas** são recursos do provider `newrelic` no mesmo Terraform do cluster, e o e-mail do responsável recebe cada incidente.

## Impacto esperado

- **Ganho:** um lugar só para ver a aplicação, o cluster, a função e o banco, com o histórico fora do cluster efêmero.
- **Custo:** zero no New Relic, cujo plano gratuito é permanente, sem cartão, com 100 GB de ingestão por mês e um usuário completo (newrelic.com/pricing; o professor chama esse plano de *"vitalício"* na Aula 6 de APM). A ingestão por sessão, estimada abaixo de 1 GB, se mede na página Data management.
- **Operação:** o dashboard e os alertas nascem e morrem com o cluster, pelo mesmo `apply` e o mesmo `destroy`. O New Relic guarda o que recebeu, então o dashboard mostra as sessões da semana.
- **Risco:** o agente atrasa a partida da aplicação, e a sonda de inicialização espera até 3 minutos. O chart roda com privilégio nos nós, que é como o fornecedor coleta as métricas do kubelet.

## Alternativas consideradas

- **Datadog:** o plano gratuito cobre só infraestrutura, com retenção de um dia; o APM custa a partir de US$ 31 por host por mês, e os logs são cobrados por ingestão e indexação (datadoghq.com/pricing, 08/11/2026). O trial de 14 dias não cobre as semanas da construção.
- **Pilha aberta no cluster** (Prometheus, Grafana, Loki): nasce vazia a cada subida do ambiente e consome a CPU e a memória dos dois nós.
- **Grafana Cloud no plano gratuito:** guarda o histórico, mas ainda exige coletores dentro do cluster.

## Pontos em aberto

Os nomes de atributo dos eventos do cluster e da função, que o dashboard consulta, se conferem na primeira sessão na nuvem com `keyset()`.
