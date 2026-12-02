# Avaliações: API e PostgreSQL

Projeto de estudo com API Java/Spring Boot, PostgreSQL e front-end React. As instruções de execução no computador estão em [LEIA-ME-ESTUDO.md](LEIA-ME-ESTUDO.md).

## Deploy de estudo

O workflow `.github/workflows/deploy.yml` executa testes em push e pull request. Ao enviar um commit para `main`, os testes são executados e, se passarem, a imagem da API é enviada ao Docker Hub e implantada na EC2 automaticamente. Também é possível iniciar o processo manualmente pela aba Actions. Pull requests executam apenas os testes.

Este fluxo requer Docker Hub, Docker e Compose na EC2, permissão de uso do Docker pelo usuário SSH, acesso SSH do runner e um arquivo `~/apps/avaliacoes-estudo/.env` com `DB_PASSWORD` definido. Esse arquivo não deve ser versionado. O volume `avaliacoes-aws_dados_aws` guarda os dados; não use `down -v` para atualizar. Volume não substitui backup.

Configure os secrets de Actions `HOST_TEST`, `KEY_TEST`, `SSH_KNOWN_HOSTS` (chave de host verificada por canal confiável) e `DOCKERHUB_TOKEN`, e as variáveis `SERVER_USER` e `DOCKERHUB_USERNAME`.

Para este estudo, a API usa o perfil `local`, sem autenticação. O proxy atende na porta IPv4 8080 sem restrição por IP, e a API permite requisições de outras origens; o banco não é publicado. Qualquer pessoa com acesso à API pode consultar e cadastrar avaliações. A conexão usa HTTP sem criptografia. Um front-end publicado via HTTPS precisa de uma API com HTTPS para acesso direto pelo navegador.
