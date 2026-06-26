package com.ambev.order.web;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.response.OrderResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RequestMapping("/api/orders")
@Tag(name = "Orders", description = "Gerenciamento de pedidos")
public interface OrderApi {

    @PostMapping
    @Operation(
        summary = "Criar pedido (Sistema Externo A)",
        description = "Recebe um pedido, calcula o valor total e retorna o pedido calculado. " +
                      "Idempotente via externalOrderId.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Pedido criado e calculado"),
            @ApiResponse(responseCode = "409", description = "externalOrderId já existe (duplicata)"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos")
        }
    )
    ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request);

    @GetMapping
    @Operation(
        summary = "Listar pedidos (Sistema Externo B)",
        description = "Retorna pedidos paginados. Use status=CALCULATED para buscar pedidos processados.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista paginada de pedidos")
        }
    )
    ResponseEntity<Page<OrderResponse>> list(
        @RequestParam(required = false) OrderStatus status,
        @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    );

    @GetMapping("/{id}")
    @Operation(
        summary = "Buscar pedido por ID",
        responses = {
            @ApiResponse(responseCode = "200", description = "Pedido encontrado"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado")
        }
    )
    ResponseEntity<OrderResponse> getById(@PathVariable UUID id);
}
