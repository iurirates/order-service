package com.ambev.order.exception;

public class DuplicateOrderException extends RuntimeException {
    public DuplicateOrderException(String externalOrderId) {
        super("Order already exists with externalOrderId: " + externalOrderId);
    }
}
