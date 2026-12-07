package com.campuspulse.service;

import java.util.List;

public interface GeminiGateway {

    GeminiResult generateContent(String systemInstruction, List<GeminiTurn> contents);

    record GeminiTurn(String role, String text) {
    }

    record GeminiResult(String text, String model) {
    }
}
