# File Storage Service

![Java 25](https://img.shields.io/badge/Java-25%20LTS-orange)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)

Microserviço REST para **upload, listagem, download e remoção de arquivos**, feito com Spring Boot.

> [!NOTE]
> **Projeto de aprendizagem / desafio.** Foi feito para praticar Spring Boot e já não está em
> desenvolvimento ativo. Esteve hospedado no Render, mas **já não há deploy público**: para testar, rode localmente
> (ver [Como executar](#como-executar)). Em dezembro de 2026 foi atualizado para Java 25 e Spring Boot 4.2 e
> reorganizado como microserviço, seguindo boas práticas atuais.

---

## Funcionalidades

- Upload de qualquer tipo de arquivo (multipart), até 25 MB por padrão.
- Metadados (nome original, tamanho, tipo, extensão, data) guardados em PostgreSQL.
- Listagem paginada e ordenável.
- Download com o nome original (incluindo acentos) e suporte a `Range`, então downloads interrompidos podem ser retomados.
- Remoção do arquivo (banco e disco).
- Erros no formato padrão [RFC 9457 — Problem Details](https://www.rfc-editor.org/rfc/rfc9457).
- Documentação interativa com Swagger UI / OpenAPI.
- Versionamento de API nativo do Spring Framework 7 (`/api/v1/...`).
- Health checks (liveness/readiness) para Docker e Kubernetes.

## Stack

| Área            | Tecnologia                                              |
|-----------------|---------------------------------------------------------|
| Linguagem       | Java 25 (LTS), virtual threads                                   |
| Framework       | Spring Boot 4.2 / Spring Framework 7 (MVC, Data JPA, Actuator)   |
| Banco de dados  | PostgreSQL 18 + Flyway (migrações), Hibernate 7, UUID v7         |
| Null-safety     | JSpecify (`@NullMarked`) verificado no build com NullAway        |
| Documentação    | springdoc-openapi (Swagger UI)                                   |
| Testes          | JUnit 6, Mockito, AssertJ, MockMvcTester, Testcontainers         |
| Build / runtime | Maven Wrapper, Docker (multi-stage, usuário não-root)            |

## Arquitetura

```mermaid
flowchart LR
    C[Cliente] -->|HTTP /api/v1/files| FC[FileController<br/>entidade → FileResponse]
    FC --> FS[FileService]
    FS -->|metadados| R[(PostgreSQL)]
    FS -->|bytes| D[/Disco: FILE_UPLOAD_DIR/]
    FC -.erros.-> EH[GlobalExceptionHandler<br/>Problem Details]
```

- Os **bytes** ficam no disco, com um nome aleatório (`<uuid>.<extensão>`); o nome enviado pelo cliente nunca entra
  no caminho do arquivo (evita *path traversal*). Os **metadados** ficam no PostgreSQL.
- Se gravar os metadados falhar, o arquivo já escrito é apagado, para não ficarem arquivos órfãos.
- O download é sempre `application/octet-stream` com `Content-Disposition: attachment`: o tipo enviado pelo cliente
  não é confiável, então o navegador nunca renderiza um upload (ex.: HTML) diretamente.

```
src/main/java/tech/pedronhamirre/fileapi
├── FileApiApplication.java
├── config/        # FileStorageProperties (file.*), ApiVersioningConfig, OpenApiConfig
├── controller/    # FileController (REST, versionado)
├── dto/           # FileResponse (+ mapeamento), FileDownload
├── exceptions/    # GlobalExceptionHandler + exceções de domínio
├── model/         # FileEntity (JPA)
├── repository/    # FileRepository (Spring Data)
└── service/       # FileService (regras de upload/download)
    (cada pacote tem um package-info.java com @NullMarked)
src/main/resources
├── application.properties
└── db/migration/  # migrações Flyway
```

## Como executar

Pré-requisitos: **Docker**. Para rodar fora do Docker, também **JDK 25** (o Maven vem pelo wrapper `./mvnw`).

### Opção 1 — tudo em Docker

```bash
git clone https://github.com/PedroNhamirre/spring-file-storage.git
cd spring-file-storage
docker compose up --build
```

### Opção 2 — app local, banco em Docker

```bash
docker compose up -d db
./mvnw spring-boot:run
```

### Opção 3 — sem docker-compose (Testcontainers)

```bash
./mvnw spring-boot:test-run
```

Sobe um PostgreSQL temporário automaticamente (precisa do Docker a correr).

Com o serviço no ar:

- API: <http://localhost:8080/api/v1/files>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health: <http://localhost:8080/actuator/health>

## API

Base: `/api/v1/files`

| Método   | Caminho              | Descrição                                   | Sucesso          |
|----------|----------------------|---------------------------------------------|------------------|
| `POST`   | `/`                  | Upload (multipart, campo `file`)            | `201` + `Location` |
| `GET`    | `/`                  | Lista paginada (`page`, `size`, `sort`)     | `200`            |
| `GET`    | `/{id}`              | Metadados de um arquivo                     | `200`            |
| `GET`    | `/{id}/download`     | Download (aceita `Range`)                   | `200` / `206`    |
| `DELETE` | `/{id}`              | Remove o arquivo                            | `204`            |

### Versionamento

Usa o **versionamento nativo do Spring Framework 7**, em vez de colocar `/v1` fixo no caminho:

- `ApiVersioningConfig` diz que a versão vem do 2º segmento do caminho (`/api/v1/...`), apenas para `/api/**`,
  para não afetar Swagger e Actuator.
- O controller declara `@RequestMapping(path = "/api/v{version}/files", version = "1+")`. O `1+` é uma versão
  *baseline*: os endpoints servem a v1 e todas as versões seguintes, até um método declarar uma versão mais nova.
- Uma futura v2 só precisa de métodos novos para o que muda, por exemplo
  `@GetMapping(path = "/{id}", version = "2")`; o resto continua disponível em `/api/v2/...` sem duplicar código.
- Versões que nenhum controller declara (ex.: `/api/v2/...` hoje) são rejeitadas pelo próprio Spring com `400`.

### Exemplos

```bash
# Upload
curl -F "file=@relatorio.pdf" http://localhost:8080/api/v1/files
```

```json
{
  "id": "01a26f65-8924-7786-b65c-656171e7ac6d",
  "originalName": "relatorio.pdf",
  "size": 18234,
  "readableSize": "17.8 KB",
  "contentType": "application/pdf",
  "extension": ".pdf",
  "downloadUrl": "http://localhost:8080/api/v1/files/01a26f65-8924-7786-b65c-656171e7ac6d/download",
  "uploadTime": "2026-12-13T12:19:45.691914Z"
}
```

```bash
# Listar (página 0, 10 por página, mais recentes primeiro — é o padrão)
curl "http://localhost:8080/api/v1/files?page=0&size=10&sort=uploadTime,desc"

# Download com o nome original
curl -OJ http://localhost:8080/api/v1/files/{id}/download

# Retomar um download interrompido
curl -C - -OJ http://localhost:8080/api/v1/files/{id}/download

# Remover
curl -X DELETE http://localhost:8080/api/v1/files/{id}
```

### Erros

Todos os erros usam `application/problem+json`:

```json
{ "status": 404, "title": "Not Found", "detail": "Arquivo não encontrado: 01a26f65-..." }
```

| Situação                                        | Status |
|-------------------------------------------------|--------|
| Arquivo vazio, sem nome ou sem extensão válida  | `400`  |
| Nome ou tipo de conteúdo com mais de 255 caracteres | `400` |
| Campo `file` ausente, id inválido, `sort` inválido | `400` |
| Versão da API não suportada (ex.: `/api/v2`)    | `400`  |
| Arquivo não encontrado                          | `404`  |
| Arquivo maior que o limite                      | `413`  |
| Falha inesperada no servidor                    | `500`  |

## Configuração

Tudo tem um valor padrão para desenvolvimento local (igual ao `docker-compose.yml`). Em outros ambientes, use variáveis
de ambiente:

| Variável                     | Padrão                                     | Descrição                          |
|------------------------------|--------------------------------------------|------------------------------------|
| `PORT`                       | `8080`                                     | Porta HTTP                         |
| `SPRING_DATASOURCE_URL`      | `jdbc:postgresql://localhost:5432/filedb`  | URL JDBC do PostgreSQL             |
| `SPRING_DATASOURCE_USERNAME` | `postgres`                                 | Usuário do banco                   |
| `SPRING_DATASOURCE_PASSWORD` | `postgres`                                 | Senha do banco                     |
| `FILE_UPLOAD_DIR`            | `uploads` (no Docker: `/data/uploads`)     | Diretório onde os arquivos ficam   |
| `MAX_FILE_SIZE`              | `25MB`                                     | Tamanho máximo por arquivo         |
| `MAX_REQUEST_SIZE`           | `26MB`                                     | Tamanho máximo do pedido multipart (um pouco acima do arquivo) |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` | — (no `docker-compose`: `ecs`)      | Logs em JSON (`ecs`, `logstash`, `gelf`) |

O schema do banco é criado e versionado pelo **Flyway** (`src/main/resources/db/migration`); o Hibernate só o valida
(`ddl-auto=validate`).

## Testes

```bash
./mvnw verify
```

- `FileServiceTest` — testes unitários do serviço (disco real em diretório temporário, repositório *mockado*).
- `FileResponseTest` — formatação do tamanho legível.
- `FileStoragePropertiesTest` — valor padrão do diretório de upload.
- `FileApiIntegrationTests` — testes ponta a ponta pela camada HTTP com **PostgreSQL real via Testcontainers**
  (precisa do Docker).
- `UploadLimitsIntegrationTests` — limites de upload (tamanho máximo, nomes longos) contra o **servidor Tomcat real**,
  com `RestTestClient` (Spring 7). O MockMvc não passa pelo Tomcat, por isso não apanharia estes limites.

### Null-safety

Como o próprio Spring Framework 7, o código usa as anotações [JSpecify](https://jspecify.dev): cada pacote é
`@NullMarked` (nada é `null`, salvo o que estiver marcado com `@Nullable`). O [NullAway](https://github.com/uber/NullAway)
verifica isso durante a compilação e **falha o build** se algum valor possivelmente `null` for usado sem verificação.
A configuração está no `maven-compiler-plugin` do `pom.xml` e em `.mvn/jvm.config`.

## O que este projeto pratica

- API REST com versionamento nativo do Spring 7, `201 Created` + `Location`, `204 No Content` e paginação.
- Null-safety com JSpecify + NullAway (erros de `null` apanhados na compilação, não em produção).
- Virtual threads (Java 21+) para atender pedidos com I/O bloqueante sem esgotar threads.
- Chaves primárias UUID v7 (ordenadas por tempo, melhores para índices que UUID v4).
- Separação de camadas: o service devolve entidades; o controller monta os DTOs e as URLs.
- Logs estruturados em JSON (Spring Boot), prontos para ferramentas de observabilidade.
- Streaming de arquivos com `Resource` (sem carregar o arquivo inteiro em memória) e requisições `Range`.
- Tratamento de erros centralizado com `@RestControllerAdvice` + `ProblemDetail`.
- Configuração tipada com `@ConfigurationProperties` (records).
- Migrações de banco com Flyway em vez de `ddl-auto=update`.
- Testes de integração com Testcontainers e `@ServiceConnection`.
- Imagem Docker multi-stage, com *layered jar* e usuário não-root.

## Limitações conhecidas

Por ser um projeto de estudo, ficou de fora de propósito:

- **Sem autenticação/autorização** — qualquer cliente pode enviar, ler e apagar arquivos.
- **Armazenamento em disco local** — com mais de uma instância seria preciso um storage partilhado
  (ex.: S3/MinIO).
- Sem verificação de conteúdo (antivírus, *magic bytes*): o tipo do arquivo é o que o cliente informa.
- Sem quotas nem limpeza automática de arquivos antigos.

## Histórico

- **2025** — versão inicial (Java 21, Spring Boot 3.5), com páginas Thymeleaf e deploy no Render
  (com uma tarefa agendada para manter o container acordado).
- **Dezembro de 2026** — atualizado para Java 25 e Spring Boot 4.2; transformado em microserviço REST puro
  (UI e código específico do Render removidos); adicionados versionamento nativo de API, JSpecify + NullAway,
  virtual threads, UUID v7, Flyway, Problem Details, paginação, remoção, Actuator, OpenAPI, logs estruturados,
  testes com Testcontainers e Docker multi-stage. Lombok removido (records e código explícito).
