package com.vibecheck.service;

// A rule was broken. The message is safe to show to the user.
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
