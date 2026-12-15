# ADR-002: Chaves primárias UUID v7

- Status: Aceita
- Data: 2026-12-08

## Contexto
Os IDs das entidades aparecem nas URLs da API (/tickets/{id}).
Com IDs sequenciais, qualquer pessoa que vê /tickets/15 pode testar
/tickets/16 (enumeração, base de ataques IDOR). Num sistema com várias
organizações, uma falha de autorização somada a IDs previsíveis
vira vazamento de dados entre empresas.

## Opções consideradas
1. BIGINT sequencial: 8 bytes, rápido, ordenado; previsível.
2. UUID v4: imprevisível; 16 bytes; aleatório, fragmenta o índice.
3. UUID v7: imprevisível; 16 bytes; ordenado pelo tempo, insere no fim
   do índice como um sequencial.

## Decisão
Opção 3. O banco gera com uuidv7() (PostgreSQL 18) e o Hibernate
gera com @UuidGenerator(style = VERSION_7).

## Consequências
- Positivas: IDs não enumeráveis; inserções sem fragmentar o índice;
  o ID pode ser gerado na aplicação, antes de salvar.
- Negativas: índices com o dobro do tamanho de um BIGINT; o ID revela
  o momento de criação; exige PostgreSQL 18 ou mais.
- Não muda: toda requisição continua checando permissão; UUID não é
  controle de acesso.
- Para humanos: o chamado tem um número legível separado (HD-1024).
