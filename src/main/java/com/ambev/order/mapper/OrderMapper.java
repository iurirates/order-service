package com.ambev.order.mapper;

import com.ambev.order.domain.Order;
import com.ambev.order.domain.OrderItem;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.request.OrderItemRequest;
import com.ambev.order.web.domain.response.OrderItemResponse;
import com.ambev.order.web.domain.response.OrderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface OrderMapper {

    @Mapping(target = "items", ignore = true)
    Order toEntity(CreateOrderRequest request);

    OrderItem toItemEntity(OrderItemRequest request);

    OrderResponse toResponse(Order order);

    OrderItemResponse toItemResponse(OrderItem item);
}
