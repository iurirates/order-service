package com.ambev.order.web.domain.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(description = "Pedido recebido do Sistema Externo A")
public record CreateOrderRequest(

    @NotBlank(message = "externalOrderId é obrigatório")
    @Schema(description = "ID único do pedido no sistema externo — usado para idempotência", example = "EXT-ORDER-12345")
    String externalOrderId,

    @Valid
    @NotEmpty(message = "items não pode ser vazio")
    @Schema(description = "Produtos do pedido")
    List<OrderItemRequest> items

) {}
