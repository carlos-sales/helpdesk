# ADR-001: Multi-tenant com coluna organization_id

- Status: Aceita
- Data: 2026-12-08

## Contexto
O HelpDesk atende várias empresas (organizações) na mesma instalação.
Os dados de uma organização nunca podem aparecer para outra.
É um projeto de uma pessoa, com orçamento baixo de infraestrutura.

## Opções consideradas
1. Um banco por organização: isolamento máximo, mas exige um banco
   e uma migração por cliente, e o custo cresce com cada empresa.
2. Um schema por organização no mesmo banco: bom isolamento, mas as
   migrações rodam N vezes e o Hibernate precisa trocar de schema.
3. Tabelas compartilhadas com a coluna organization_id: um banco,
   uma migração, simples de operar; o isolamento depende do código.

## Decisão
Opção 3: toda tabela-raiz tem organization_id, e toda consulta de
negócio filtra por ela.

## Consequências
- Positivas: um só banco e um só deploy; relatórios entre organizações
  (para o dono do SaaS) são consultas comuns.
- Negativas: esquecer o filtro numa consulta vaza dados de outra empresa.
- Mitigações obrigatórias:
  - organization_id vem sempre do token JWT, nunca do corpo da requisição;
  - repositórios usam métodos como findByIdAndOrganizationId;
  - recurso de outra organização responde 404;
  - o teste TenantIsolationIT roda no CI e falha se houver vazamento.
- Evolução possível: Row-Level Security do PostgreSQL como segunda
  barreira, aplicada pelo próprio banco.
