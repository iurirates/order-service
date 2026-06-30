# Order Service

Serviço de gerenciamento de pedidos responsável por receber pedidos do Sistema Externo A, calcular o valor total e disponibilizar os pedidos calculados para consulta pelo Sistema Externo B.

---

## Arquitetura

```
┌─────────────────────┐         POST /api/orders          ┌──────────────────────────────────────────┐
│   Sistema Externo A │ ────────────────────────────────► │                                          │
│  (envia pedidos)    │                                   │           order-service                  │
└─────────────────────┘                                   │         [Java 21 + Spring Boot]          │
                                                          │                                          │
┌─────────────────────┐   GET /api/orders?status=         │  ┌────────────┐   ┌──────────────────┐   │
│   Sistema Externo B │ ◄──────────────────────────────── │  │ OrderApi   │   │  OrderService    │   │
│  (consulta pedidos) │      CALCULATED                   │  │ (contrato) │──►│  (casos de uso)  │   │
└─────────────────────┘                                   │  └────────────┘   └────────┬─────────┘   │
                                                          │                            │             │
                                                          │                   ┌────────▼─────────┐   │
                                                          │                   │ OrderCalculator  │   │
                                                          │                   │  (regra domínio) │   │
                                                          │                   └────────┬─────────┘   │
                                                          └─────────────────────────────┼────────────┘
                                                                                       │
                                                                          ┌────────────▼─────────────┐
                                                                          │        PostgreSQL        │
                                                                          │  orders + order_items    │
                                                                          │  indexes: status,        │
                                                                          │  external_order_id,      │
                                                                          │  created_at              │
                                                                          └──────────────────────────┘
```

### Fluxo de processamento

```
Sistema A                 order-service                        PostgreSQL
    │                          │                                    │
    │── POST /api/orders ─────►│                                    │
    │                          │── existsByExternalOrderId? ───────►│
    │                          │◄─ false ───────────────────────────│
    │                          │── toEntity() (MapStruct)           │
    │                          │── calculate() subtotal + total     │
    │                          │── save() ─────────────────────────►│
    │                          │◄─ Order{status=CALCULATED} ────────│
    │◄─ 201 OrderResponse ─────│                                    │
    │                          │                                    │
Sistema B                      │                                    │
    │── GET /api/orders ──────►│                                    │
    │   ?status=CALCULATED     │── findByStatus(CALCULATED) ───────►│
    │                          │◄─ Page<Order> ─────────────────────│
    │◄─ 200 Page<OrderResponse>│                                    │
```

---

## Decisões técnicas

### Banco de dados — PostgreSQL

Escolhido por ser robusto para o volume de **150k–200k pedidos/dia** (~2–3 pedidos/segundo de média, com picos maiores). As decisões de schema que suportam esse volume:

- **Índice único** em `external_order_id` — garante idempotência e previne duplicatas com lock no banco
- **Índice em `status`** — consulta do Sistema B filtra por `CALCULATED`; sem índice seria full scan
- **Índice em `created_at`** — ordenação padrão das listagens
- **HikariCP** com pool de 20 conexões e 5 mínimas idle — evita overhead de criação de conexão sob carga
- **Batch inserts** (`hibernate.jdbc.batch_size=50`, `order_inserts=true`) — agrupa INSERTs em lote

### Idempotência e concorrência

A verificação de duplicata usa dois níveis de proteção:

1. `existsByExternalOrderId()` antes de persistir — retorna 409 rapidamente
2. Constraint `UNIQUE` no banco — garante consistência mesmo sob concorrência (duas requisições simultâneas com mesmo `externalOrderId` — uma persiste, a outra recebe erro de constraint e é convertida em 409)

### SOLID aplicado

| Princípio | Aplicação |
|-----------|-----------|
| **SRP** | `OrderService` orquestra; `DefaultOrderCalculator` só calcula; `OrderMapper` só converte |
| **OCP** | `OrderCalculator` é interface — nova estratégia de cálculo sem alterar `OrderService` |
| **LSP** | `DefaultOrderCalculator` substitui `OrderCalculator` sem quebrar contratos |
| **ISP** | `CreateOrderUseCase` e `QueryOrderUseCase` separados — controller depende só do que usa |
| **DIP** | `OrderController` depende de interfaces (`CreateOrderUseCase`, `QueryOrderUseCase`), não da implementação |

### Estrutura de pacotes

```
com.ambev.order/
├── config/          configurações Spring (JPA Auditing)
├── domain/          entidades JPA + regras de negócio (calculadora)
├── exception/       exceções de domínio + handler global
├── mapper/          conversão entre camadas via MapStruct
├── repository/      acesso a dados via Spring Data JPA
├── service/         implementação dos casos de uso
├── usecase/         interfaces dos casos de uso (contratos)
└── web/
    ├── OrderApi         interface com contrato HTTP e documentação Swagger
    ├── OrderController  implementação sem anotações HTTP
    └── domain/          records de request e response
```

---

## Como executar

### Requisitos

- Docker e Docker Compose
- Java 21 (só para desenvolvimento local)
- Maven 3.9+ (só para desenvolvimento local)

### Stack completa via Docker

```bash
docker compose up --build
```

Serviços disponíveis:
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

### Desenvolvimento local (apenas infraestrutura no Docker)

```bash
cd order-service

# Sobe só o PostgreSQL
docker compose -f docker-compose.dev.yml up -d

# Roda a aplicação
./mvnw spring-boot:run
```

---

## API

### Sistema Externo A — envio de pedidos

```
POST /api/orders
Content-Type: application/json

{
  "externalOrderId": "EXT-ORDER-001",
  "items": [
    { "productId": "PROD-001", "productName": "Brahma 350ml", "quantity": 2, "unitPrice": 10.00 },
    { "productId": "PROD-002", "productName": "Skol 600ml",   "quantity": 3, "unitPrice": 5.00  }
  ]
}
```

Resposta `201 Created`:
```json
{
  "id": "uuid",
  "externalOrderId": "EXT-ORDER-001",
  "status": "CALCULATED",
  "totalValue": 35.00,
  "items": [
    { "productId": "PROD-001", "quantity": 2, "unitPrice": 10.00, "subtotal": 20.00 },
    { "productId": "PROD-002", "quantity": 3, "unitPrice":  5.00, "subtotal": 15.00 }
  ],
  "createdAt": "...",
  "updatedAt": "..."
}
```

| Código | Situação |
|--------|----------|
| 201 | Pedido criado e calculado |
| 400 | Payload inválido (campos obrigatórios ou valores negativos) |
| 409 | `externalOrderId` já existe (idempotência) |

### Sistema Externo B — consulta de pedidos calculados

```
GET /api/orders?status=CALCULATED&page=0&size=20
```

Resposta `200 OK` com paginação.

```
GET /api/orders/{id}
```

| Código | Situação |
|--------|----------|
| 200 | Pedido encontrado |
| 404 | ID inexistente |

---

## Métricas — Spring Boot Actuator

O Actuator expõe métricas no formato **Prometheus** via Micrometer. Com a aplicação rodando:

| Endpoint | URL | Descrição |
|----------|-----|-----------|
| Health | `http://localhost:8080/actuator/health` | Status da aplicação e banco |
| Métricas (JSON) | `http://localhost:8080/actuator/metrics` | Lista de todas as métricas disponíveis |
| **Prometheus** | **`http://localhost:8080/actuator/prometheus`** | Scrape endpoint com histogramas e contadores |

As métricas de requisições HTTP (`http_server_requests_seconds`) incluem:
- contagem por `method`, `status`, `uri` e `outcome`
- histograma com buckets em 50 ms, 100 ms, 200 ms, 500 ms e 1 s
- percentis pré-computados: p50, p90, p95, p99

**Screenshot do endpoint `/actuator/prometheus`** com a aplicação em execução:

![Actuator Prometheus metrics](docs/actuator-prometheus-metrics.png)

> Scrapar o endpoint com Prometheus + Grafana permite criar dashboards de latência,
> taxa de requisições e uso de conexões HikariCP em tempo real.

---

## Testes de performance — k6

Script em `performance/k6/orders-load-test.js` testa o endpoint **`POST /api/orders`** com rampa de carga.

### Pré-requisitos

```bash
# macOS
brew install k6

# Linux
sudo gpg -k
sudo gpg --no-default-keyring --keyring /usr/share/keyrings/k6-archive-keyring.gpg \
     --keyserver hkp://keyserver.ubuntu.com:80 --recv-keys C5AD17C747E3415A3642D57D77C6C491D6AC1D69
echo "deb [signed-by=/usr/share/keyrings/k6-archive-keyring.gpg] https://dl.k6.io/deb stable main" \
     | sudo tee /etc/apt/sources.list.d/k6.list
sudo apt-get update && sudo apt-get install k6

# Docker
docker run --rm -i grafana/k6 version
```

### Executar

```bash
# k6 instalado localmente
k6 run performance/k6/orders-load-test.js

# k6 local apontando para outro host
k6 run -e BASE_URL=http://meu-host:8080 performance/k6/orders-load-test.js

# Via Docker — Windows (Git Bash + Docker Desktop)
mkdir -p performance/k6/results
docker run --rm -i \
  -v "$PWD/performance/k6://scripts" \
  grafana/k6 run \
  -e BASE_URL=http://host.docker.internal:8080 \
  -e SUMMARY_PATH=//scripts/results/summary.json \
  //scripts/orders-load-test.js

# Via Docker — Linux/macOS
mkdir -p performance/k6/results
docker run --rm -i --network host \
  -v "$PWD/performance/k6:/scripts" \
  grafana/k6 run \
  -e SUMMARY_PATH=/scripts/results/summary.json \
  /scripts/orders-load-test.js
```

### Cenário de carga

| Fase | Duração | VUs | Objetivo |
|------|---------|-----|----------|
| Warm-up | 30s | 0 → 10 | Aquece JVM e pool de conexões |
| Carga sustentada | 1min | 50 | Carga realista dentro da capacidade do HikariCP (20 conns) |
| Pico sustentado | 30s | 50 | Mantém carga máxima |
| Cool-down | 30s | 50 → 0 | Encerra gradualmente |

> **Por que 50 VUs e não 100?** O pool HikariCP está configurado com 20 conexões máximas.
> Acima de ~50 VUs concorrentes escrevendo no banco, as requisições ficam na fila do pool
> e estouram o timeout de 5s. Para suportar 100 VUs, aumente `maximum-pool-size` no `application.yml`.

### Resultado de referência (2026-06-30)

| Métrica | Valor |
|---------|-------|
| Requisições totais | 38.216 |
| Taxa | 254,66 req/s |
| Duração p90 | 9,56 ms |
| Duração p95 | 10,42 ms |
| Duração máx | 122,80 ms |
| Pedidos criados (201) | 38.209 |
| Taxa de erro | 0,02% |
| VUs | 50 |
| Duração total | 2m30s |

### Thresholds (critérios de aprovação)

| Métrica | Limiar |
|---------|--------|
| `http_req_duration` p95 | < 500 ms |
| `http_req_duration` p99 | < 1000 ms |
| `order_create_duration` p90 | < 300 ms |
| `order_error_rate` | < 1% |

---

## Testes

```bash
./mvnw test
```

| Classe | Tipo | Banco |
|--------|------|-------|
| `DefaultOrderCalculatorTest` | Unitário puro | nenhum |
| `OrderServiceTest` | Integração Spring | H2 in-memory |
| `OrderControllerTest` | Integração Web + Spring | H2 in-memory |
| `ExternalSystemIntegrationTest` | Integração completa | PostgreSQL real (Testcontainers) |

O `ExternalSystemIntegrationTest` valida os contratos dos dois sistemas externos dentro de classes `@Nested` dedicadas:

- **Sistema Externo A** — pedido válido, cálculo de subtotais, duplicata (409), payload inválido, preço negativo, quantidade zero
- **Sistema Externo B** — listagem por status `CALCULATED`, busca por ID, 404, paginação, persistência no banco

---

## Pontos extras

**Verificação de duplicação de pedidos**
Implementada com `existsByExternalOrderId()` + constraint `UNIQUE` no banco. Retorna `409 Conflict` com detalhe no corpo.

**Disponibilidade sob alta volumetria**
HikariCP com pool configurado, health check no `/actuator/health`, Dockerfile multi-stage para imagem enxuta, Docker Compose com `depends_on: condition: service_healthy`.

**Consistência dos dados e concorrência**
`@Transactional` em todas as operações de escrita, constraint de unicidade no banco previne duplicatas em cenários concorrentes, JPA Auditing garante `createdAt`/`updatedAt` automáticos.

**Volumetria e banco de dados**
PostgreSQL com índices em `status`, `external_order_id` e `created_at` cobre os padrões de acesso dos sistemas A e B sem full scan. Batch inserts minimizam round-trips ao banco em picos de carga.
