import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate, Trend } from 'k6/metrics';

// ─── Métricas customizadas ────────────────────────────────────────────────────
const orderCreated    = new Counter('orders_created_total');
const orderDuplicate  = new Counter('orders_duplicate_total');
const errorRate       = new Rate('order_error_rate');
const createDuration  = new Trend('order_create_duration', true);

// ─── Configuração do teste ────────────────────────────────────────────────────
// Endpoint alvo: POST /api/orders
// Cenário: rampa de carga simulando horário de pico (~2-3 req/s média, picos maiores)
export const options = {
  stages: [
    { duration: '30s', target: 10 }, // warm-up
    { duration: '1m',  target: 50 }, // carga sustentada — dentro da capacidade do pool (20 conns)
    { duration: '30s', target: 50 }, // mantém pico realista
    { duration: '30s', target: 0  }, // cool-down
  ],
  thresholds: {
    http_req_duration:                           ['p(95)<500'],
    'http_req_duration{expected_response:true}': ['p(99)<1000'],
    order_error_rate:                            ['rate<0.01'],
    order_create_duration:                       ['p(90)<300'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

// ─── Dados de produto para variação do payload ────────────────────────────────
const PRODUCTS = [
  { productId: 'PROD-001', productName: 'Brahma 350ml',    unitPrice: 4.99  },
  { productId: 'PROD-002', productName: 'Skol 600ml',      unitPrice: 6.49  },
  { productId: 'PROD-003', productName: 'Antarctica 1L',   unitPrice: 8.99  },
  { productId: 'PROD-004', productName: 'Budweiser 350ml', unitPrice: 5.99  },
  { productId: 'PROD-005', productName: 'Corona 355ml',    unitPrice: 9.49  },
];

function randomProduct() {
  return PRODUCTS[Math.floor(Math.random() * PRODUCTS.length)];
}

function buildPayload(vu, iter) {
  // Gera externalOrderId único por VU + iteração para evitar 409 indesejado
  const externalOrderId = `EXT-K6-VU${vu}-ITER${iter}-${Date.now()}`;

  const itemCount = Math.floor(Math.random() * 3) + 1; // 1 a 3 itens
  const items = Array.from({ length: itemCount }, () => ({
    ...randomProduct(),
    quantity: Math.floor(Math.random() * 5) + 1,
  }));

  return JSON.stringify({ externalOrderId, items });
}

// ─── Função principal executada por cada VU ───────────────────────────────────
export default function () {
  const payload = buildPayload(__VU, __ITER);
  const headers = { 'Content-Type': 'application/json' };

  const start = Date.now();
  const res = http.post(`${BASE_URL}/api/orders`, payload, {
    headers,
    timeout: '5s', // falha rápido em vez de travar; evita i/o timeout no pico
    tags: { endpoint: 'POST /api/orders' },
  });
  const elapsed = Date.now() - start;

  // ─── Verificações ─────────────────────────────────────────────────────────
  const isCreated   = res.status === 201;
  const isDuplicate = res.status === 409;
  const isError     = !isCreated && !isDuplicate;

  check(res, {
    'status é 201 Created':         (r) => r.status === 201,
    'resposta contém id':           (r) => r.status === 201 && JSON.parse(r.body).id !== undefined,
    'totalValue calculado':         (r) => r.status === 201 && JSON.parse(r.body).totalValue > 0,
    'status do pedido = CALCULATED':(r) => r.status === 201 && JSON.parse(r.body).status === 'CALCULATED',
  });

  // ─── Registro de métricas ─────────────────────────────────────────────────
  if (isCreated)   { orderCreated.add(1);   createDuration.add(elapsed); }
  if (isDuplicate) { orderDuplicate.add(1); }
  errorRate.add(isError ? 1 : 0);

  sleep(0.1); // 100ms de think time entre requisições por VU
}

// ─── Relatório de teardown ────────────────────────────────────────────────────
// SUMMARY_PATH pode ser sobrescrito via -e SUMMARY_PATH=<caminho>
// Docker:  -e SUMMARY_PATH=/scripts/results/summary.json
// Local:   -e SUMMARY_PATH=performance/k6/results/summary.json  (crie a pasta antes)
export function handleSummary(data) {
  const output = { 'stdout': textSummary(data, { indent: '  ', enableColors: true }) };
  const path = __ENV.SUMMARY_PATH;
  if (path) output[path] = JSON.stringify(data, null, 2);
  return output;
}

// Fallback caso k6/x/summary não esteja disponível na versão instalada
function textSummary(data, opts) {
  const dur = data.metrics['http_req_duration'];
  if (!dur) return JSON.stringify(data, null, 2);

  const lines = [
    '',
    '=== Resultado do Teste de Performance — POST /api/orders ===',
    '',
    `  Requisições totais : ${data.metrics['http_reqs']?.values?.count ?? 'n/a'}`,
    `  Taxa (req/s)       : ${(data.metrics['http_reqs']?.values?.rate ?? 0).toFixed(2)}`,
    `  Duração — p50      : ${(dur.values?.['p(50)'] ?? 0).toFixed(2)} ms`,
    `  Duração — p90      : ${(dur.values?.['p(90)'] ?? 0).toFixed(2)} ms`,
    `  Duração — p95      : ${(dur.values?.['p(95)'] ?? 0).toFixed(2)} ms`,
    `  Duração — p99      : ${(dur.values?.['p(99)'] ?? 0).toFixed(2)} ms`,
    `  Duração — máx      : ${(dur.values?.max ?? 0).toFixed(2)} ms`,
    `  Pedidos criados    : ${data.metrics['orders_created_total']?.values?.count ?? 0}`,
    `  Duplicatas (409)   : ${data.metrics['orders_duplicate_total']?.values?.count ?? 0}`,
    `  Taxa de erro       : ${((data.metrics['order_error_rate']?.values?.rate ?? 0) * 100).toFixed(2)}%`,
    '',
  ];
  return lines.join('\n');
}
