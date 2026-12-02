# Avaliações: API e PostgreSQL

Projeto de estudo com API Java/Spring Boot, PostgreSQL e front-end React. As instruções de execução no computador estão em [LEIA-ME-ESTUDO.md](LEIA-ME-ESTUDO.md).

## Deploy de estudo

O workflow `.github/workflows/deploy.yml` executa testes em push e pull request. O deploy na EC2 é iniciado manualmente por `workflow_dispatch` na branch `main` e só começa se os testes passarem. Ele envia o backend e `compose.aws.yaml` para `~/apps/avaliacoes-estudo`, constrói a imagem na EC2 e inicia a API e o PostgreSQL.

Este fluxo constrói a imagem na própria EC2, portanto não necessita Docker Hub. Requer Docker e Compose na EC2, permissão de uso do Docker pelo usuário SSH, acesso SSH do runner e um arquivo `~/apps/avaliacoes-estudo/.env` com `DB_PASSWORD` definido. Esse arquivo não deve ser versionado. O volume `avaliacoes-aws_dados_aws` guarda os dados; não use `down -v` para atualizar. Volume não substitui backup.

Configure os secrets de Actions `HOST_TEST`, `KEY_TEST` e `SSH_KNOWN_HOSTS` (chave de host verificada por canal confiável), e a variável `SERVER_USER`. A configuração e os acessos da EC2 ainda devem ser confirmados antes da execução.

Para este estudo, a API usa o perfil `local`, sem autenticação; a porta 8087 é vinculada apenas ao loopback da EC2, assim como o banco não é publicado. A API só deverá ser acessada por túnel SSH. Essa configuração não é para publicação pública; para um serviço público, configure autenticação, HTTPS e acesso apropriado. O front-end atual permanece no computador e ainda requer adaptação para usar o túnel.
