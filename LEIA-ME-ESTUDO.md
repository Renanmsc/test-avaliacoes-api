# API de avaliações: estudo local

Esta pasta contém uma cópia do backend encontrado em Downloads. O ambiente de estudo usa um banco PostgreSQL separado, sem modificar os contêineres anteriores.

O perfil local desativa o Auth0 e permite testar GET e POST sem token. Use somente no computador local; não é configuração de produção.

## Front-end de teste

Com o Docker Desktop aberto, inicie a API e o banco no PowerShell, nesta pasta:

```powershell
docker compose -f compose.estudo.yaml up -d
```

Em outro PowerShell, ainda nesta pasta, inicie o front-end:

```powershell
cd frontend
npm run dev:local
```

Abra http://127.0.0.1:5173/ e mantenha o terminal do front-end aberto. Para encerrá-lo, pressione Ctrl+C nesse terminal. A interface usa o modo local sem login e encaminha `/api` para a API Docker na porta 8085. A instalação inicial das dependências já foi feita; se necessário, execute `npm ci` dentro de `frontend` antes de iniciar.

## API e banco no Docker

Abra o Docker Desktop e, no PowerShell, nesta pasta, execute:

```powershell
docker compose -f compose.estudo.yaml up -d --build
```

Consulte http://localhost:8085/api/avaliacoes. O banco está disponível apenas neste computador na porta 5544. Para parar os dois contêineres, sem apagar o volume:

```powershell
docker compose -f compose.estudo.yaml down
```

## API no Windows com banco no Docker

Inicie o Docker Desktop e o banco:

```powershell
docker compose -f compose.estudo.yaml up -d banco
```

Na mesma pasta, execute o script e mantenha o PowerShell aberto:

```powershell
powershell -ExecutionPolicy Bypass -File .\iniciar-api-local.ps1
```

Consulte http://localhost:8086/api/avaliacoes. Para parar a API local, pressione Ctrl+C no terminal que a executa. Ela requer Java e Maven instalados.

As duas versões compartilham o mesmo banco de estudo: os registros criados em uma aparecem na outra. Os dados persistem em um volume Docker.

## Criar uma avaliação

No Postman, faça POST em `http://localhost:8085/api/avaliacoes` (Docker) ou `http://localhost:8086/api/avaliacoes` (Java local), com `Content-Type: application/json` e o corpo:

```json
{
  "professor": "Ana",
  "materia": "Software",
  "data": "2026-12-02",
  "nota": 8.5,
  "aluno": "Teste local"
}
```

Depois faça GET no mesmo endereço para listar os dados. A senha do banco é exclusiva deste exercício local.
