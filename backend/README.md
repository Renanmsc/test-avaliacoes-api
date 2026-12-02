# Backend de avaliações

Versão simplificada no estilo do repositório [projeto-software-2026-2-partida](https://github.com/ezambomsantana/projeto-software-2026-2-partida), consultado no commit `e2e05c918a8f9c4c0726fbf956611de733c2303a`.

Java 21, Spring Boot 3.5.16, Lombok, PostgreSQL e Auth0. O front continua usando as mesmas duas rotas.

## Organização

O pacote base é `br.edu.insper.avaliacao`. As quatro classes do domínio ficam juntas no pacote `avaliacao`, como acontece com `partida` no exemplo.

| Arquivo | Função |
| --- | --- |
| `avaliacao/Avaliacao.java` | Entidade com `@Entity`, `@Getter` e `@Setter`; contém os cinco campos e o ID. |
| `avaliacao/AvaliacaoController.java` | Recebe GET/POST e chama o service com `@Autowired`. |
| `avaliacao/AvaliacaoService.java` | Métodos `listarTodas()` e `criar()`, normalização dos nomes, transações e permissões. |
| `avaliacao/AvaliacaoRepository.java` | `JpaRepository<Avaliacao, Long>`. |
| `config/WebSecurityConfig.java` | Configuração HTTP, CORS, papéis e verificação JWT do Auth0. |
| `config/ApiExceptionHandler.java` | Mensagens de validação dos campos e JSON inválido. |
| `AvaliacaoApplication.java` | Inicia o Spring Boot. |

Não há DTOs para essas duas operações: o controller recebe/devolve `Avaliacao`, no estilo do exemplo. O ID recebido no cadastro é descartado pelo service para que POST sempre crie uma avaliação, sem sobrescrever outra.

`data` é `LocalDate` porque não inclui horário. `nota` é `BigDecimal` para aceitar decimais. O ID permanece `Long`, mantendo o contrato anterior e a compatibilidade com a coluna BIGINT.

## PostgreSQL e configuração

As configurações estão em `src/main/resources/application.properties`:

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://${DB_HOST:localhost}:5432/avaliacoes}
spring.datasource.username=${DB_USER:avaliacoes}
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
```

O Hibernate cria/atualiza a tabela usando a entidade, como no repositório de referência. Esta versão não usa Flyway nem scripts de migração. `ddl-auto=update` é a opção simples escolhida para este projeto de aula; mudanças de estrutura em um banco já existente devem ser revisadas antes de atualizar a aplicação.

A entidade define obrigatoriedade, limites de texto, precisão decimal e um CHECK SQL que limita a nota de 0 a 10. As anotações Bean Validation validam os dados recebidos. No Docker Compose, a senha e o endereço do banco continuam vindo do `.env` da raiz. Ao rodar Maven, forneça as variáveis no terminal: o Maven não lê `.env` automaticamente.

## Auth0

A classe `WebSecurityConfig` segue o formato do exemplo: `@Configuration`, `@EnableWebSecurity`, `WebMvcConfigurer`, `addCorsMappings()` e `SecurityFilterChain`.

| Operação | Papel |
| --- | --- |
| GET `/api/avaliacoes` | ADMIN ou USER |
| POST `/api/avaliacoes` | ADMIN |

A configuração mantém as rotas protegidas e verifica RS256, emissor, audience, validade e claims obrigatórios. O conversor de papéis e o decoder estão na mesma `WebSecurityConfig`; não há classes separadas para eles. No modo protegido, o service também verifica as permissões.

```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=https://${AUTH0_DOMAIN}/
spring.security.oauth2.resourceserver.jwt.audiences=${AUTH0_AUDIENCE}
auth0.roles-claim=${AUTH0_ROLES_CLAIM:https://social-insper.com/roles}
```

Use o Identifier da API de avaliações (`https://avaliacoes-api`), com o mesmo valor no front. A configuração é `audiences`, no plural. Domain/Client ID públicos do ZIP só podem ser utilizados se você administrar esse tenant. O backend verifica chaves públicas e não precisa de Client Secret.

Publique a Action de `../auth0/add-roles.js` no Post Login e atribua ADMIN/USER às contas. Veja [../docs/AUTH0.md](../docs/AUTH0.md).

## Testar somente a API local sem Auth0

Ative o perfil `local` na configuração de execução da IDE e mantenha o banco em Docker. Para o container local publicado na porta 5433, configure:

```dotenv
SPRING_PROFILES_ACTIVE=local
DB_URL=jdbc:postgresql://localhost:5433/avaliacoes
DB_USER=avaliacoes
DB_PASSWORD=senha-local-teste
```

Essa senha é o exemplo usado para criar o container de teste; utilize a mesma senha que o seu PostgreSQL realmente usa. Não é necessário definir AUTH0_DOMAIN nem AUTH0_AUDIENCE nesse perfil. Não apague as configurações do arquivo principal.

O perfil local usa `LocalSecurityConfig` e `application-local.properties`. Ele permite GET/POST de avaliações sem token, mantém as validações e escuta somente em 127.0.0.1. É um modo de teste da API via Postman/PowerShell; não use no deploy. A method security do service é habilitada somente pela configuração protegida.

Após iniciar, teste no Postman, sem cabeçalho Authorization:

```http
POST http://localhost:8080/api/avaliacoes
Content-Type: application/json

{
  "professor": "Ana",
  "materia": "Software",
  "data": "2026-11-11",
  "nota": 8.5,
  "aluno": "Teste local"
}
```

O resultado esperado é 201 com o ID do registro. Depois, GET http://localhost:8080/api/avaliacoes deve listar a avaliação. Para conferir no banco local pelo PowerShell:

```powershell
docker exec postgres-local psql -U avaliacoes -d avaliacoes -c "SELECT * FROM avaliacoes;"
```

Para voltar ao Auth0, remova SPRING_PROFILES_ACTIVE=local da execução e configure Domain/audience normalmente. O modo padrão permanece protegido.

## Executar e testar

Com JDK 21, da pasta backend:

```powershell
$env:DB_PASSWORD="senha-do-banco"
$env:AUTH0_DOMAIN="seu-tenant.us.auth0.com"
$env:AUTH0_AUDIENCE="https://avaliacoes-api"
.\mvnw.cmd spring-boot:run
```

No Linux/macOS, use `export` para as variáveis e `./mvnw spring-boot:run`. O Maven Wrapper baixa o Maven se necessário. O banco precisa estar rodando; para subir os dois aplicativos com Docker, siga o README da raiz.

```powershell
.\mvnw.cmd verify
```

Os testes usam H2 por padrão. Para PostgreSQL real, forneça um banco exclusivo de teste:

```powershell
$env:TEST_DB_URL="jdbc:postgresql://localhost:5432/avaliacoes_test"
$env:TEST_DB_USER="usuario_de_teste"
$env:TEST_DB_PASSWORD="senha_de_teste"
.\mvnw.cmd verify
```

A suíte apaga avaliações entre casos: não use o banco de produção. Ela verifica as duas rotas, service, persistência, esquema criado pelo Hibernate, limites dos campos e autenticação. O decoder real consulta um servidor JWKS local de teste, incluindo rotação de chaves. Login Auth0 real e deploy continuam dependendo da configuração externa.
