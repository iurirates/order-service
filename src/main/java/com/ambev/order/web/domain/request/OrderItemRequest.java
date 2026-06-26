package com.ambev.order.web.domain.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Produto dentro do pedido")
public record OrderItemRequest(

    @NotBlank(message = "productId é obrigatório")
    @Schema(example = "PROD-001")
    String productId,

    @NotBlank(message = "productName é obrigatório")
    @Schema(example = "Brahma 350ml")
    String productName,

    @NotNull(message = "quantity é obrigatório")
    @Min(value = 1, message = "quantity deve ser no mínimo 1")
    @Schema(example = "12")
    Integer quantity,

    @NotNull(message = "unitPrice é obrigatório")
    @DecimalMin(value = "0.01", message = "unitPrice deve ser maior que zero")
    @Schema(example = "4.50")
    BigDecimal unitPrice

) {}
