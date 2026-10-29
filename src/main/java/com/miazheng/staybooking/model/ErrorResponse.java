package com.miazheng.staybooking.model;


public record ErrorResponse(
        String message,
        String error
) {
}
