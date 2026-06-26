package com.ambev.order.domain.calculator;

import com.ambev.order.domain.Order;

public interface OrderCalculator {
    void calculate(Order order);
}
