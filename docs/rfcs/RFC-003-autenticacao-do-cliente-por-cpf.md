# RFC-003: Autenticação do cliente por CPF, com função serverless e autorizador no gateway

| | |
|---|---|
| **Data** | 08/11/2026 |
| **Status** | Encerrada - Aprovada. Originou o ADR-033, que substitui o ADR-007, o ADR-034, que substitui o ADR-009, e o ADR-035 |

## Resumo

Identificar o cliente da oficina pelo CPF numa função serverless que consulta o cadastro e emite um JWT, conferir esse token no API Gateway antes de a chamada chegar à aplicação, e exigir na aplicação que a Ordem de Serviço seja do cliente do token.

## Problema

Até a Fase 2, o cliente consultava e respondia o orçamento portando só o código de acompanhamento, que chegava no link do e-mail (ADR-007). O código era a credencial: quem recebesse o e-mail encaminhado podia ver os valores e aprovar o serviço. O enunciado da Fase 3 pede uma função serverless que valide o CPF, consulte a existência e o status do cliente na base de dados e emita um JWT, e pede que o API Gateway controle o acesso às rotas sensíveis com esse token. Ele não diz quais são as rotas sensíveis, e a aplicação já tem um JWT de funcionário, que não pode passar a abrir a porta do cliente, nem o contrário.

## Proposta técnica

```
página (pede o CPF) ──> POST /autenticacao ──> função ──> RDS (papel só de leitura)
                                                  └──> JWT do cliente
página ──> GET/POST /api/v1/acompanhamento/... + Bearer ──> autorizador ──> balanceador ──> aplicação
```

- **A função** recebe o documento, valida o formato e os dígitos verificadores de CPF ou de CNPJ, consulta `ativo` na tabela `cliente` com um papel que só tem `SELECT` nela, e responde `200` com o token, `400` para documento inválido, `401` para documento sem cadastro e `403` para cliente inativo.
- **O token** é HS256, com `iss` igual a `oficina-mecanica-autenticacao`, `sub` igual ao documento, `perfil` igual a `CLIENTE` e validade de 60 minutos, assinado com um segredo só da função.
- **As rotas sensíveis são as três do cliente**: a consulta do acompanhamento, a aprovação e a recusa do orçamento. São as que o link do e-mail abria. O autorizador do gateway, uma segunda entrada do mesmo pacote da função, recusa qualquer token que não seja de cliente.
- **A aplicação aceita dois emissores**, cada um com o próprio segredo, escolhendo o decodificador pelo `iss`; as rotas do cliente exigem o perfil `CLIENTE` e conferem que a OS é do documento do token, com o mesmo 404 do código inexistente quando não é; as demais exigem um token que não seja de cliente.
- **A página de resposta ao orçamento** continua pública e estática, e passa a pedir o CPF antes de mostrar o orçamento. O link do e-mail aponta para ela no gateway.
- **O aviso por e-mail continua na aplicação**, atômico com a transição de status.

## Impacto esperado

- **Ganho:** só o titular da OS vê e responde o orçamento; o cliente continua sem conta e sem senha.
- **Custo:** a função cobra por chamada; o endpoint de VPC que leva a função aos segredos, cerca de US$ 0,01 por hora de pé.
- **Operação:** o link do e-mail deixa de bastar sozinho. No ambiente local não há função nem gateway, e a aprovação pelo cliente se demonstra na nuvem.
- **Risco:** a partida a frio de uma função em Java na primeira chamada. O SnapStart restaura a função de um retrato tirado depois da inicialização.

## Alternativas consideradas

- **Manter o código como credencial:** a autenticação por CPF não protegeria rota nenhuma.
- **Proteger as 36 rotas de funcionário no gateway:** elas já exigem o JWT de funcionário na aplicação, e o token delas é de outro emissor.
- **Um segredo só para os dois emissores:** a função poderia forjar o token de funcionário.
- **O autorizador JWT nativo do HTTP API:** aceita só RSA e exige um endereço de chaves públicas do emissor.
- **Amazon Cognito:** emitiria o token no lugar da função que o enunciado pede.
- **A função chamar a API da aplicação em vez do banco:** desvia da letra do enunciado e cria dependência entre as duas.
- **Recusar o cliente com CNPJ:** o cadastro aceita pessoa jurídica, e dois clientes da carga de demonstração são empresas.

## Pontos em aberto

Nenhum. O tempo de subida e de descida da função e do gateway é medido e fica no README do repositório da autenticação.
