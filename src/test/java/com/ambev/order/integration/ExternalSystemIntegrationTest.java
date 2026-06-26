package com.ambev.order.integration;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.request.OrderItemRequest;
import com.ambev.order.web.domain.response.OrderResponse;
import com.ambev.order.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExternalSystemIntegrationTest {

    private static final String BASE = "/api/orders";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    OrderRepository orderRepository;

    @BeforeEach
    void cleanDb() {
        orderRepository.deleteAll();
    }

    @Nested
    @DisplayName("Sistema Externo A — envia pedidos para processamento")
    class ExternalSystemA {

        @Test
        @DisplayName("deve aceitar pedido valido e retornar status CALCULATED")
        void shouldAcceptOrderAndReturnCalculated() throws Exception {
            var request = new CreateOrderRequest("EXT-A-001", List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 2, new BigDecimal("10.00")),
                new OrderItemRequest("PROD-002", "Skol 600ml",   3, new BigDecimal("5.00"))
            ));

            mvc.perform(post(BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CALCULATED"))
                .andExpect(jsonPath("$.totalValue").value(35.0))
                .andExpect(jsonPath("$.id").isNotEmpty());
        }

        @Test
        @DisplayName("deve calcular o subtotal de cada item corretamente")
        void shouldCalculateItemSubtotals() throws Exception {
            var request = new CreateOrderRequest("EXT-A-002", List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 2, new BigDecimal("10.00")),
                new OrderItemRequest("PROD-002", "Skol 600ml",   3, new BigDecimal("5.00"))
            ));

            var result = mvc.perform(post(BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isCreated())
                .andReturn();

            var response = mapper.readValue(result.getResponse().getContentAsString(), OrderResponse.class);
            assertThat(response.items().get(0).subtotal()).isEqualByComparingTo("20.00");
            assertThat(response.items().get(1).subtotal()).isEqualByComparingTo("15.00");
        }

        @Test
        @DisplayName("deve rejeitar pedido duplicado com 409")
        void shouldRejectDuplicateOrder() throws Exception {
            var request = new CreateOrderRequest("EXT-A-DUP", List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 1, new BigDecimal("10.00"))
            ));

            mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isCreated());

            mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate Order"));
        }

        @Test
        @DisplayName("deve rejeitar pedido com campos invalidos com 400")
        void shouldRejectInvalidPayload() throws Exception {
            mvc.perform(post(BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").exists());
        }

        @Test
        @DisplayName("deve rejeitar item com preco negativo")
        void shouldRejectNegativePrice() throws Exception {
            var request = new CreateOrderRequest("EXT-A-NEG", List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 1, new BigDecimal("-1.00"))
            ));

            mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("deve rejeitar item com quantidade zero")
        void shouldRejectZeroQuantity() throws Exception {
            var request = new CreateOrderRequest("EXT-A-ZERO", List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 0, new BigDecimal("10.00"))
            ));

            mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Sistema Externo B — consulta pedidos calculados")
    class ExternalSystemB {

        @Test
        @DisplayName("deve listar somente pedidos com status CALCULATED")
        void shouldListOnlyCalculatedOrders() throws Exception {
            sendOrder("EXT-B-001");
            sendOrder("EXT-B-002");

            mvc.perform(get(BASE + "?status=CALCULATED&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].status").value("CALCULATED"));
        }

        @Test
        @DisplayName("deve retornar pedido especifico por ID com todos os dados")
        void shouldGetOrderByIdWithFullData() throws Exception {
            var created = sendOrder("EXT-B-GET");
            var response = mapper.readValue(created.getResponse().getContentAsString(), OrderResponse.class);

            mvc.perform(get(BASE + "/" + response.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(response.id().toString()))
                .andExpect(jsonPath("$.externalOrderId").value("EXT-B-GET"))
                .andExpect(jsonPath("$.status").value("CALCULATED"))
                .andExpect(jsonPath("$.totalValue").isNotEmpty())
                .andExpect(jsonPath("$.items").isArray());
        }

        @Test
        @DisplayName("deve retornar 404 para ID inexistente")
        void shouldReturn404ForUnknownOrder() throws Exception {
            mvc.perform(get(BASE + "/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Order Not Found"));
        }

        @Test
        @DisplayName("deve suportar paginacao corretamente")
        void shouldSupportPagination() throws Exception {
            for (int i = 1; i <= 5; i++) {
                sendOrder("EXT-B-PAGE-" + i);
            }

            mvc.perform(get(BASE + "?page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        }

        @Test
        @DisplayName("deve persistir pedido no banco com dados corretos para consulta posterior")
        void shouldPersistOrderForLaterQuery() throws Exception {
            sendOrder("EXT-B-DB");

            var saved = orderRepository.findByExternalOrderId("EXT-B-DB");
            assertThat(saved).isPresent();
            assertThat(saved.get().getStatus()).isEqualTo(OrderStatus.CALCULATED);
            assertThat(saved.get().getTotalValue()).isEqualByComparingTo("35.00");
            assertThat(saved.get().getItems()).hasSize(2);
        }

        private MvcResult sendOrder(String externalId) throws Exception {
            var request = new CreateOrderRequest(externalId, List.of(
                new OrderItemRequest("PROD-001", "Brahma 350ml", 2, new BigDecimal("10.00")),
                new OrderItemRequest("PROD-002", "Skol 600ml",   3, new BigDecimal("5.00"))
            ));
            return mvc.perform(post(BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isCreated())
                .andReturn();
        }
    }

    private String json(Object obj) throws Exception {
        return mapper.writeValueAsString(obj);
    }
}
