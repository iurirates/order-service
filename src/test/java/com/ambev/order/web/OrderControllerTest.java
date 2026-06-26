package com.ambev.order.web;

import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.request.OrderItemRequest;
import com.ambev.order.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    OrderRepository orderRepository;

    @BeforeEach
    void cleanDb() {
        orderRepository.deleteAll();
    }

    @Test
    void shouldReturn201OnValidOrder() throws Exception {
        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(buildRequest("HTTP-001"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("CALCULATED"))
            .andExpect(jsonPath("$.totalValue").value(35.0));
    }

    @Test
    void shouldReturn409OnDuplicate() throws Exception {
        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(buildRequest("HTTP-DUP-001"))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(buildRequest("HTTP-DUP-001"))))
            .andExpect(status().isConflict());
    }

    @Test
    void shouldReturn400OnMissingFields() throws Exception {
        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn200OnListOrders() throws Exception {
        mockMvc.perform(get("/api/orders"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldReturn404ForUnknownOrderId() throws Exception {
        mockMvc.perform(get("/api/orders/00000000-0000-0000-0000-000000000000"))
            .andExpect(status().isNotFound());
    }

    private CreateOrderRequest buildRequest(String externalId) {
        return new CreateOrderRequest(externalId, List.of(
            new OrderItemRequest("PROD-001", "Brahma 350ml", 2, new BigDecimal("10.00")),
            new OrderItemRequest("PROD-002", "Skol 600ml",   3, new BigDecimal("5.00"))
        ));
    }

    private String json(Object obj) throws Exception {
        return objectMapper.writeValueAsString(obj);
    }
}
