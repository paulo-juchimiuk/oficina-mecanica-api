# RFC-002: Banco de dados gerenciado, com Amazon RDS for PostgreSQL

| | |
|---|---|
| **Data** | 08/11/2026 |
| **Status** | Encerrada - Aprovada. Originou o ADR-031, que substitui o ADR-028, e a reavaliação da Fase 3 no ADR-016 |

## Resumo

Tirar o PostgreSQL de dentro do cluster EKS e passá-lo para o Amazon RDS for PostgreSQL 18, provisionado por Terraform num repositório próprio, em sub-redes privadas e sem endereço público.

## Problema

Na Fase 2 o banco era um Deployment de uma réplica dentro do cluster, com volume EBS (ADR-028). Ele dividia os dois nós com a aplicação, dependia de um driver de volumes e de uma identidade própria para esse driver, e deixava a cópia de segurança, a atualização de versão e a troca de zona por conta de quem opera. O enunciado da Fase 3 pede um banco de dados gerenciado, num repositório de Terraform separado do cluster, e no feedback da Fase 2 o professor indicou o RDS como a transição natural, com os dados isolados em sub-redes privadas.

## Proposta técnica

- **Amazon RDS for PostgreSQL 18**, a mesma major da aplicação, classe `db.t4g.micro`, 20 GiB em `gp3`, em uma zona, com a réplica de espera em outra zona como variável do Terraform.
- **Na VPC do cluster, em duas sub-redes privadas** criadas pelo Terraform do cluster, sem rota para fora da VPC e sem NAT, porque o banco só recebe conexões. Sem endereço público.
- **Security group próprio**, com a porta 5432 aberta só para o security group dos nós e, quando a função de autenticação existir, para o dela, por regras separadas.
- **Senha do usuário mestre gerada e guardada pelo próprio RDS no Secrets Manager**, fora do estado do Terraform. Uma segunda senha, para o papel `autenticacao`, só de leitura, gerada pelo Terraform e guardada no Secrets Manager; o papel é criado pela migration da aplicação, dona do schema.
- **O contrato com os outros repositórios por parâmetros do SSM:** o endereço, a porta, o nome do banco, o security group e os ARNs dos dois segredos.
- **O schema continua sendo da aplicação**, pelo Flyway no boot, e a carga de demonstração continua no Job da publicação. As 12 tabelas e os índices não mudam.
- **Configuração de ambiente descartável:** sem cópia de segurança automática, sem snapshot final e sem proteção contra exclusão, porque o ambiente é criado e destruído a cada sessão de uso.

## Impacto esperado

- **Ganho:** o banco sai dos nós de computação; cópia de segurança, atualização e troca de zona viram configuração; a conexão é cifrada por padrão; e os dados ficam numa rede sem caminho de ou para a internet.
- **Custo:** cerca de US$ 0,016 por hora da instância e US$ 0,003 por hora do disco, de pé.
- **Operação:** o banco soma minutos à subida e à descida do ambiente, e eles são medidos no README do repositório do banco. Consultá-lo à mão passa a exigir um Pod no cluster, porque ele só é alcançável de dentro da VPC.
- **Risco:** o nome fixo dos segredos bloquear o `apply` seguinte, se um segredo apagado ficar agendado para exclusão. Os segredos gerados pelo Terraform têm janela de recuperação zero.

## Alternativas consideradas

- **Manter o banco no cluster:** o enunciado pede banco gerenciado.
- **Amazon Aurora PostgreSQL:** o Aurora não oferece classe micro, e a menor instância dele custa várias vezes a `db.t4g.micro`, por recursos de escala que a carga da oficina não usa.
- **Multi-AZ ligado e réplica de leitura:** nenhum requisito os pede, e dobrariam custo e tempo de subida de um ambiente que não fica de pé. O Multi-AZ fica como variável.
- **`db.t3.micro`:** mesma memória, processador x86, preço maior.
- **PostgreSQL 17:** a política de versão do ADR-016 pede a major corrente.
- **Autenticação do banco por IAM:** exige de 300 a 1000 MiB de memória a mais na instância, e a classe escolhida tem 1 GiB.
- **Sub-redes públicas para o banco:** sem endereço público ele já não seria alcançável de fora, mas a rota para a internet existiria sem servir a nada.

## Pontos em aberto

Nenhum. O documento do modelo relacional, com o diagrama ER e o que a fase mudou nele, mora no repositório do banco.
